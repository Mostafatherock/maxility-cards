package com.maxility.cards.sync

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.maxility.cards.MaxilityApp
import com.maxility.cards.data.CardEntity
import com.maxility.cards.util.Csv
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * One-way live backup to Google Drive (phone → cloud): a "Maxility Cards" folder with one sub-folder per
 * project, holding card photos, voice notes and a spreadsheet (CSV, opens in Google Sheets) of the cards in
 * the user's column order. Uploads run in the background (WorkManager) on the network the user chose and
 * wait while offline. Drive access is limited to the files this app creates (drive.file scope).
 */
class CloudSync(private val context: Context) {
    private val prefs = context.getSharedPreferences("cloudsync", Context.MODE_PRIVATE)

    var enabled by mutableStateOf(prefs.getBoolean("enabled", false)); private set
    var wifiOnly by mutableStateOf(prefs.getBoolean("wifiOnly", false)); private set
    var lastSync by mutableLongStateOf(prefs.getLong("lastSync", 0L)); private set
    var waiting by mutableIntStateOf(prefs.getInt("waiting", 0)); private set
    var lastError by mutableStateOf(prefs.getString("lastError", null)); private set
    var needsConsent = false; private set

    // Reminder while sync is off: after 10 cards, then about monthly, unless "Don't ask again".
    fun shouldRemind(cardCount: Int, now: Long = System.currentTimeMillis()): Boolean {
        if (enabled || prefs.getBoolean("neverRemind", false) || cardCount < 10) return false
        val last = prefs.getLong("lastReminder", 0L)
        return last == 0L || now - last > 30L * 86_400_000
    }
    fun reminded(never: Boolean) { prefs.edit().putLong("lastReminder", System.currentTimeMillis()).putBoolean("neverRemind", never).apply() }

    fun updateWifiOnly(on: Boolean) {
        wifiOnly = on; prefs.edit().putBoolean("wifiOnly", on).apply()
        if (enabled) schedule()
    }

    fun disable() {
        enabled = false; prefs.edit().putBoolean("enabled", false).apply()
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
    }

    /** Asks Google for Drive access (drive.file). Returns a consent screen to show, or null when already allowed. */
    suspend fun authorize(): PendingIntent? {
        val result = Identity.getAuthorizationClient(context).authorize(request()).await()
        if (result.hasResolution()) return result.pendingIntent
        enableAfterConsent()
        return null
    }

    fun enableAfterConsent() {
        enabled = true; lastError = null
        prefs.edit().putBoolean("enabled", true).remove("lastError").apply()
        schedule(); syncNow()
    }

    fun syncNow() {
        if (!enabled) return
        WorkManager.getInstance(context).enqueueUniqueWork(
            ONCE, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(constraints()).build(),
        )
    }

    private fun schedule() {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.HOURS).setConstraints(constraints()).build(),
        )
    }

    private fun constraints() = Constraints.Builder()
        .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .build()

    /** Cards changed since their last upload (shown as "waiting"). */
    fun countWaiting(cards: List<CardEntity>): Int {
        val state = state()
        return cards.count { state.optJSONObject(it.id.toString())?.optInt("hash") != fingerprint(it) }
    }

    fun refreshWaiting(cards: List<CardEntity>) {
        waiting = countWaiting(cards); prefs.edit().putInt("waiting", waiting).apply()
    }

    // ---------- the upload itself (runs in SyncWorker) ----------

    suspend fun run(): Boolean {
        val app = context.applicationContext as MaxilityApp
        val auth = runCatching { Identity.getAuthorizationClient(context).authorize(request()).await() }.getOrNull()
        val token = auth?.takeUnless { it.hasResolution() }?.accessToken
        if (token == null) { needsConsent = true; fail("Google Drive access needs to be allowed again in Settings."); return false }
        needsConsent = false
        val drive = DriveClient(token)
        val repo = app.repository
        val cards = repo.getAll()
        val projects = repo.allProjects().associate { it.id to it.name }
        val fields = repo.allCustomFields()
        val columns = app.columns.ordered(fields)
        val state = state()
        val folders = prefs.getString("folders", null)?.let { JSONObject(it) } ?: JSONObject()
        try {
            val root = folders.optString("_root").ifEmpty { drive.folder(ROOT, null).also { folders.put("_root", it) } }
            fun folderFor(c: CardEntity): String {
                val name = c.projectId?.let { projects[it] } ?: NO_PROJECT
                return folders.optString(name).ifEmpty { drive.folder(safe(name), root).also { folders.put(name, it) } }
            }
            for (c in cards) {
                val prev = state.optJSONObject(c.id.toString()) ?: JSONObject()
                val hash = fingerprint(c)
                if (prev.optInt("hash") == hash && prev.has("folder")) continue
                val folder = folderFor(c)
                val base = safe(c.name.ifEmpty { c.company }.ifEmpty { "card" }) + "_" + c.id
                val next = JSONObject().put("hash", hash).put("folder", folder)
                fun upload(key: String, path: String, suffix: String, mime: String) {
                    val f = File(path)
                    if (path.isEmpty() || !f.exists()) return
                    // Same file already uploaded to the same folder: keep it.
                    if (prev.optString(key + "Path") == path && prev.optString("folder") == folder && prev.has(key)) {
                        next.put(key, prev.getString(key)).put(key + "Path", path); return
                    }
                    val existing = prev.optString(key).takeIf { it.isNotEmpty() && prev.optString("folder") == folder }
                    next.put(key, drive.putFile("$base$suffix.${f.extension.ifEmpty { "jpg" }}", mime, f, folder, existing)).put(key + "Path", path)
                }
                upload("front", c.imagePath, "", "image/jpeg")
                upload("back", c.backImagePath, "_back", "image/jpeg")
                upload("audio", c.audioPath, "_voice", "audio/mp4")
                state.put(c.id.toString(), next)
                saveState(state, folders) // progress survives an interruption
            }
            // One spreadsheet per project, rewritten when anything in it changed.
            val sheets = prefs.getString("sheets", null)?.let { JSONObject(it) } ?: JSONObject()
            for ((name, group) in cards.groupBy { c -> c.projectId?.let { projects[it] } ?: NO_PROJECT }) {
                val csv = buildString {
                    append('﻿')
                    append(Csv.line(columns.map { it.label(context) })).append("\r\n")
                    group.forEach { c -> append(Csv.line(columns.map { it.get(c) })).append("\r\n") }
                }
                val sum = csv.hashCode()
                val entry = sheets.optJSONObject(name)
                if (entry?.optInt("hash") == sum) continue
                val folder = folders.optString(name).ifEmpty { drive.folder(safe(name), root).also { folders.put(name, it) } }
                val id = drive.put("${safe(name)} - Maxility Cards.csv", "text/csv", csv.toByteArray(), folder, entry?.optString("id"))
                sheets.put(name, JSONObject().put("id", id).put("hash", sum))
            }
            prefs.edit().putString("sheets", sheets.toString()).apply()
            saveState(state, folders)
            lastSync = System.currentTimeMillis(); lastError = null
            prefs.edit().putLong("lastSync", lastSync).remove("lastError").apply()
            refreshWaiting(cards)
            return true
        } catch (e: DriveException) {
            if (e.code == 404) prefs.edit().remove("folders").apply() // a folder was deleted in Drive: find / create again
            fail("Google Drive: ${e.code}")
            saveState(state, folders)
            return false
        } catch (e: Exception) {
            fail(e.message ?: "Sync failed")
            saveState(state, folders)
            return false
        }
    }

    private fun fail(msg: String) { lastError = msg; prefs.edit().putString("lastError", msg).apply() }
    private fun state() = prefs.getString("cards", null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()
    private fun saveState(state: JSONObject, folders: JSONObject) {
        prefs.edit().putString("cards", state.toString()).putString("folders", folders.toString()).apply()
    }

    companion object {
        const val ROOT = "Maxility Cards"
        const val NO_PROJECT = "No project"
        private const val PERIODIC = "cloudsync-periodic"
        private const val ONCE = "cloudsync-now"
        private const val DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"

        fun request(): AuthorizationRequest = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(DRIVE_FILE))).build()

        /** Anything that should trigger a new upload of this card. */
        fun fingerprint(c: CardEntity): Int = c.copy(createdAt = 0).hashCode()

        fun safe(s: String) = s.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().take(80).ifEmpty { "Maxility" }

        /** The consent screen result → enable sync. */
        fun handleConsent(activity: Activity, data: android.content.Intent?): AuthorizationResult? =
            runCatching { Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data) }.getOrNull()
    }
}

class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val sync = (applicationContext as MaxilityApp).cloudSync
        if (!sync.enabled) return Result.success()
        if (sync.run()) return Result.success()
        // Access withdrawn: wait for the user to allow it again in Settings instead of retrying.
        return if (sync.needsConsent) Result.success() else Result.retry()
    }
}
