package com.maxility.cards.util

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.CardRepository
import com.maxility.cards.data.Column
import com.maxility.cards.data.Duplicates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Imports a Maxility backup ZIP (exact restore from maxility_backup.json), an older export ZIP / CSV,
 * or a CSV made in Excel. CSV columns are matched by their names in any of the app's languages.
 */
object Importer {
    enum class DupMode { Skip, Merge, KeepBoth }
    data class Result(val added: Int, val merged: Int, val skipped: Int)

    private const val PROJECT = "#project"
    private const val FRONT = "#front"
    private const val BACK = "#back"
    private const val AUDIO = "#audio"

    suspend fun run(context: Context, uri: Uri, repo: CardRepository, mode: DupMode): Result = withContext(Dispatchers.IO) {
        val work = File(context.cacheDir, "import").apply { deleteRecursively(); mkdirs() }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext Result(0, 0, 0)
        val items: List<BackupFormat.Item>
        if (bytes.size > 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            unzip(bytes, work)
            val json = File(work, BackupFormat.FILE_NAME)
            items = if (json.exists()) BackupFormat.read(json.readText())
            else work.walkTopDown().firstOrNull { it.isFile && it.extension.equals("csv", true) }?.let { fromCsv(context, it.readText()) }.orEmpty()
        } else {
            items = fromCsv(context, String(bytes, Charsets.UTF_8))
        }
        val r = save(context, items, work, repo, mode)
        work.deleteRecursively()
        r
    }

    private fun unzip(bytes: ByteArray, dir: File) {
        val root = dir.canonicalPath + File.separator
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                val out = File(dir, e.name)
                // Never write outside the import folder ("../" in a ZIP entry name).
                if (!out.canonicalPath.startsWith(root)) continue
                if (e.isDirectory) { out.mkdirs(); continue }
                out.parentFile?.mkdirs()
                out.outputStream().use { zip.copyTo(it) }
            }
        }
    }

    /** CSV rows → cards, matching each header against every language's column names. */
    fun fromCsv(context: Context, text: String): List<BackupFormat.Item> {
        val rows = Csv.parse(text)
        if (rows.size < 2) return emptyList()
        val labels = headerLabels(context)
        val keys = rows[0].map { labels[norm(it)] ?: "custom:" + it.trim() }
        return rows.drop(1).map { cells -> rowToItem(keys, cells) }.filter { it.card.name.isNotBlank() || it.card.company.isNotBlank() || it.card.emails.isNotEmpty() }
    }

    /** Pure part, testable: keys are Column names, #project / #front / #back / #audio, or "custom:Name". */
    fun rowToItem(keys: List<String>, cells: List<String>): BackupFormat.Item {
        var card = CardEntity()
        var project: String? = null
        val custom = mutableMapOf<String, String>()
        var files = BackupFormat.Files()
        keys.forEachIndexed { i, key ->
            val v = cells.getOrNull(i)?.trim().orEmpty()
            if (v.isEmpty()) return@forEachIndexed
            when {
                key == PROJECT -> project = v
                key == FRONT -> files = files.copy(front = v)
                key == BACK -> files = files.copy(back = v)
                key == AUDIO -> files = files.copy(audio = v)
                key.startsWith("custom:") -> custom[key.removePrefix("custom:")] = v
                else -> Column.entries.firstOrNull { it.name == key }?.let { col -> card = if (col == Column.SCANNED) card else col.set(card, v) }
            }
        }
        return BackupFormat.Item(card, project, custom, files)
    }

    private fun headerLabels(context: Context): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val locales = listOf("en", "de", "es", "fr", "it", "pt-PT", "pt-BR", "nl", "da", "sv", "nb", "fi", "pl", "cs", "sk", "hu", "ro", "sl", "hr", "el", "ru", "uk", "tr", "ja", "ko", "zh-Hans", "zh-Hant", "ms")
        for (tag in locales) {
            val conf = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            val res = context.createConfigurationContext(conf).resources
            Column.entries.forEach { map[norm(res.getString(it.labelRes))] = it.name }
            map[norm(res.getString(R.string.col_project))] = PROJECT
            map[norm(res.getString(R.string.card_photo))] = FRONT
            map[norm(res.getString(R.string.card_photo_back))] = BACK
            map[norm(res.getString(R.string.voice_memo))] = AUDIO
        }
        // Common English names from other apps / Excel sheets.
        mapOf("full name" to Column.NAME, "job title" to Column.TITLE, "organization" to Column.COMPANY, "organisation" to Column.COMPANY,
            "email" to Column.EMAIL1, "e-mail" to Column.EMAIL1, "phone" to Column.PHONE1, "mobile" to Column.PHONE1, "website" to Column.WEBSITES,
            "notes" to Column.MEMO, "note" to Column.MEMO).forEach { (k, v) -> map.putIfAbsent(norm(k), v.name) }
        return map
    }

    private fun norm(s: String) = s.trim().lowercase().replace(Regex("""\s+"""), " ")

    private suspend fun save(context: Context, items: List<BackupFormat.Item>, work: File, repo: CardRepository, mode: DupMode): Result {
        var added = 0; var merged = 0; var skipped = 0
        val saved = repo.getAll().toMutableList()
        val projects = repo.allProjects().associateBy { it.name.lowercase() }.toMutableMap()
        val fields = repo.allCustomFields().associateBy { it.name.lowercase() }.toMutableMap()
        val dir = File(context.filesDir, "cards").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        items.forEachIndexed { i, item ->
            fun copy(rel: String, suffix: String): String {
                if (rel.isBlank()) return ""
                val src = File(work, rel)
                if (!src.canonicalPath.startsWith(work.canonicalPath) || !src.exists()) return ""
                val dst = File(dir, "import_${stamp}_${i}_$suffix.${src.extension.ifBlank { "jpg" }}")
                src.copyTo(dst, overwrite = true)
                return dst.path
            }
            val projectId = item.projectName?.let { name ->
                projects[name.lowercase()]?.id ?: repo.createProject(name).also { id -> projects[name.lowercase()] = com.maxility.cards.data.Project(id, name) }
            }
            val customValues = item.custom.mapNotNull { (name, value) ->
                val id = fields[name.lowercase()]?.id ?: repo.createCustomField(name).also { id -> fields[name.lowercase()] = com.maxility.cards.data.CustomField(id, name) }
                id to value
            }.toMap()
            val card = item.card.copy(
                id = 0, projectId = projectId, customValues = customValues,
                imagePath = copy(item.files.front, "front"), backImagePath = copy(item.files.back, "back"),
                audioPath = copy(item.files.audio, "voice"), photoPath = copy(item.files.photo, "photo"),
            )
            val match = Duplicates.findMatch(card, saved)
            when {
                match == null || mode == DupMode.KeepBoth -> { val id = repo.insert(card); saved += card.copy(id = id); added++ }
                mode == DupMode.Merge -> { val m = Duplicates.merge(match, card); repo.update(m); saved[saved.indexOf(match)] = m; merged++ }
                else -> skipped++
            }
        }
        return Result(added, merged, skipped)
    }
}
