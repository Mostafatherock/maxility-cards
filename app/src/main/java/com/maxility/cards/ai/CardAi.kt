package com.maxility.cards.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.functions.FirebaseFunctions
import com.maxility.cards.BuildConfig
import com.maxility.cards.billing.Cloud
import com.maxility.cards.data.Phone
import com.maxility.cards.scan.ParsedCard
import com.maxility.cards.util.RemoteSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/**
 * Reads a card photo with AI through the Maxility server (function `readCard`, Claude Haiku; no AI key in the
 * app). Returns null whenever AI can't be used (no internet, limit or budget reached, switched off, an error),
 * and the card is then read on the phone as before, without any message. Every scan is logged on the server
 * with the reader used (roadmap app-server-49); scans read on the phone while offline are sent later.
 */
class CardAi(private val context: Context, private val remote: RemoteSettings) {
    private val prefs = context.getSharedPreferences("card_ai", Context.MODE_PRIVATE)
    private val firebase: Boolean = runCatching { FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null }.getOrDefault(false)
    private val functions: FirebaseFunctions? = if (firebase) FirebaseFunctions.getInstance(AiService.REGION) else null

    init {
        if (firebase) installAppCheck()
    }

    /** The card's fields read by AI, or null to read it on the phone. */
    suspend fun read(bitmap: Bitmap): ParsedCard? {
        val f = functions ?: return null
        if (!remote.aiScanEnabled) { queue("disabled", 0); return null }
        // Installed from a file (not Google Play): App Check refuses it, so don't wait for the server at all
        // (7 Dec: reading took ~3 s instead of ~1 s while the app waited for an answer that could never come).
        if (!fromPlay) { queue("not_play", 0); return null }
        if (!online()) { queue("offline", 0); return null }
        val started = System.currentTimeMillis()
        val result = withTimeoutOrNull(TIMEOUT_MS) {
            runCatching {
                Cloud.uid() // anonymous account when nobody is signed in
                val jpeg = withContext(Dispatchers.Default) { encode(bitmap) }
                f.getHttpsCallable("readCard").withTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    .call(mapOf("imageBase64" to jpeg, "mediaType" to "image/jpeg", "app" to BuildConfig.VERSION_NAME))
                    .await().getData() as? Map<*, *>
            }.getOrNull()
        }
        if (result == null) { queue("error", System.currentTimeMillis() - started); return null }
        flush()
        if (result["reader"] != "ai") return null // the server logged why (limit, daily cap, budget, ...)
        return (result["fields"] as? Map<*, *>)?.let(::toCard)
    }

    /** Sends the scans read on the phone without the server (kept on the phone until there is internet). */
    suspend fun flush() {
        val f = functions ?: return
        val pending = prefs.getStringSet(KEY, emptySet()).orEmpty()
        if (pending.isEmpty() || !online()) return
        val left = pending.toMutableSet()
        for (entry in pending) {
            val parts = entry.split('|')
            val ok = runCatching {
                Cloud.uid()
                f.getHttpsCallable("logScan").call(mapOf("reason" to parts[0], "ms" to (parts.getOrNull(1)?.toLongOrNull() ?: 0L), "app" to BuildConfig.VERSION_NAME)).await()
            }.isSuccess
            if (ok) left.remove(entry) else break
        }
        prefs.edit().putStringSet(KEY, left).apply()
    }

    private fun queue(reason: String, ms: Long) {
        if (functions == null) return
        val set = prefs.getStringSet(KEY, emptySet()).orEmpty().toMutableSet()
        if (set.size < 500) set += "$reason|$ms|${System.nanoTime()}"
        prefs.edit().putStringSet(KEY, set).apply()
    }

    private val fromPlay: Boolean by lazy {
        runCatching {
            val installer = if (android.os.Build.VERSION.SDK_INT >= 30) context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
            else @Suppress("DEPRECATION") context.packageManager.getInstallerPackageName(context.packageName)
            installer == "com.android.vending"
        }.getOrDefault(false)
    }

    private fun online(): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }.getOrDefault(false)

    private fun encode(bitmap: Bitmap): String {
        val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(bitmap.width, bitmap.height))
        val b = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true) else bitmap
        val out = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun installAppCheck() {
        if (appCheckInstalled) return
        runCatching {
            val factory = if (BuildConfig.DEBUG) debugAppCheck() ?: PlayIntegrityAppCheckProviderFactory.getInstance()
            else PlayIntegrityAppCheckProviderFactory.getInstance()
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)
            appCheckInstalled = true
        }
    }

    private fun debugAppCheck(): AppCheckProviderFactory? = runCatching {
        Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory").getMethod("getInstance").invoke(null) as AppCheckProviderFactory
    }.getOrNull()

    companion object {
        private const val KEY = "pending"
        private const val TIMEOUT_MS = 12_000L
        /** Long side of the photo sent (Claude reads up to ~1,568 px without shrinking it again). */
        private const val MAX_SIDE = 1568
        @Volatile private var appCheckInstalled = false

        /** The server's fields (functions/src/cardread.ts CardFields) as the app's card. */
        fun toCard(m: Map<*, *>): ParsedCard {
            fun s(k: String) = (m[k] as? String)?.trim().orEmpty()
            fun list(k: String) = (m[k] as? List<*>)?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }.orEmpty()
            val phones = (m["phones"] as? List<*>)?.mapNotNull { p ->
                val pm = p as? Map<*, *> ?: return@mapNotNull null
                val number = (pm["number"] as? String)?.trim().orEmpty()
                if (number.isEmpty()) null else Phone((pm["label"] as? String)?.takeIf(String::isNotBlank) ?: "Phone", number)
            }.orEmpty()
            return ParsedCard(
                name = s("name"), title = s("title"), company = s("company"), phones = phones,
                emails = list("emails"), websites = list("websites"), address = s("address"),
                services = s("services"), social = list("social"), otherInfo = s("otherInfo"),
            )
        }
    }
}
