package com.maxility.cards.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.FileProvider
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.SheetField
import com.maxility.cards.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object Exporters {

    fun fileUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, context.packageName + ".files", file)

    /**
     * Exports [cards] using the given columns (in the user's order) and opens the share sheet.
     * With [withFiles] it makes a ZIP holding the CSV plus each card's photo and voice memo.
     */
    fun share(
        context: Context,
        cards: List<CardEntity>,
        columns: List<SheetField>,
        withFiles: Boolean,
        projectNames: Map<Long, String> = emptyMap(),
        projectName: String? = null,
        customNames: Map<Long, String> = emptyMap(),
    ) {
        val dir = File(context.cacheDir, "exports").apply { deleteRecursively(); mkdirs() }
        val stamp = (projectName?.let { safeName(it) + "_" }.orEmpty()) +
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val fileNames = cards.associate { c -> c.id to fileBase(c) }

        val csvText = buildString {
            append('\uFEFF') // BOM so Excel reads UTF-8 (incl. Arabic) correctly
            val header = listOf(context.getString(R.string.col_project)) + columns.map { it.label(context) } + if (withFiles) listOf(context.getString(R.string.card_photo), context.getString(R.string.card_photo_back), context.getString(R.string.voice_memo)) else emptyList()
            append(header.joinToString(",") { csv(it) }).append("\r\n")
            for (c in cards) {
                val files = if (!withFiles) emptyList() else listOf(
                    if (c.imagePath.isNotEmpty()) "photos/${fileNames[c.id]}.jpg" else "",
                    if (c.backImagePath.isNotEmpty()) "photos/${fileNames[c.id]}_back.jpg" else "",
                    if (c.audioPath.isNotEmpty()) "voice/${fileNames[c.id]}.m4a" else "",
                )
                val project = c.projectId?.let { projectNames[it] }.orEmpty()
                append((listOf(project) + columns.map { it.get(c) } + files).joinToString(",") { csv(it) }).append("\r\n")
            }
        }

        val out: File
        val mime: String
        if (!withFiles) {
            out = File(dir, "business_cards_$stamp.csv").apply { writeText(csvText) }
            mime = "text/csv"
        } else {
            out = File(dir, "business_cards_$stamp.zip")
            ZipOutputStream(out.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("business_cards.csv")); zip.write(csvText.toByteArray()); zip.closeEntry()
                fun rel(path: String, name: String) = if (path.isNotEmpty() && File(path).exists()) name else ""
                val items = cards.map { c ->
                    val base = fileNames[c.id]
                    BackupFormat.Item(
                        c, c.projectId?.let { projectNames[it] },
                        c.customValues.mapNotNull { (id, v) -> customNames[id]?.let { it to v } }.toMap(),
                        BackupFormat.Files(
                            rel(c.imagePath, "photos/$base.jpg"), rel(c.backImagePath, "photos/${base}_back.jpg"),
                            rel(c.audioPath, "voice/$base.m4a"), rel(c.photoPath, "photos/${base}_contact.jpg"),
                        ),
                    )
                }
                // Exact data for "Import backup" (any app language, any column order).
                zip.putNextEntry(ZipEntry(BackupFormat.FILE_NAME)); zip.write(BackupFormat.write(items).toByteArray()); zip.closeEntry()
                for (c in cards) {
                    addFile(zip, c.imagePath, "photos/${fileNames[c.id]}.jpg")
                    addFile(zip, c.backImagePath, "photos/${fileNames[c.id]}_back.jpg")
                    addFile(zip, c.audioPath, "voice/${fileNames[c.id]}.m4a")
                    addFile(zip, c.photoPath, "photos/${fileNames[c.id]}_contact.jpg")
                }
            }
            mime = "application/zip"
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, fileUri(context, out))
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.export_subject, cards.size))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(send, context.getString(R.string.export_n_cards, cards.size)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** One .vcf file with all [cards] (one contact each when imported). */
    fun shareVcf(context: Context, cards: List<CardEntity>, groupName: String?) {
        val dir = File(context.cacheDir, "exports").apply { deleteRecursively(); mkdirs() }
        val out = File(dir, "contacts_${groupName?.let { safeName(it) + "_" }.orEmpty()}${cards.size}.vcf")
        out.writeText(ExportFormats.vcf(cards, groupName))
        sendFile(context, out, "text/x-vcard", cards.size)
    }

    /** A CSV in [crm]'s import format. */
    fun shareCrm(context: Context, crm: ExportFormats.Crm, cards: List<CardEntity>, projectNames: Map<Long, String>) {
        val dir = File(context.cacheDir, "exports").apply { deleteRecursively(); mkdirs() }
        val out = File(dir, "${safeName(crm.label).lowercase()}_import_${cards.size}.csv")
        out.writeText(ExportFormats.crmCsv(crm, cards) { c -> c.projectId?.let { projectNames[it] }.orEmpty() })
        sendFile(context, out, "text/csv", cards.size)
    }

    /** Follow-ups for [cards] as one .ics file, from tomorrow 10:00, 15 minutes apart. */
    fun shareIcs(context: Context, cards: List<CardEntity>, projectNames: Map<Long, String>) {
        val dir = File(context.cacheDir, "exports").apply { deleteRecursively(); mkdirs() }
        val start = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, 1); set(java.util.Calendar.HOUR_OF_DAY, 10)
            set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val out = File(dir, "follow_ups_${cards.size}.ics")
        out.writeText(ExportFormats.ics(cards, start, { who -> context.getString(R.string.follow_up_title, who) }) { c -> c.projectId?.let { projectNames[it] }.orEmpty() })
        sendFile(context, out, "text/calendar", cards.size)
    }

    private fun sendFile(context: Context, out: File, mime: String, count: Int) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, fileUri(context, out))
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.export_subject, count))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.export_n_cards, count)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun addFile(zip: ZipOutputStream, path: String, name: String) {
        val f = File(path)
        if (path.isEmpty() || !f.exists()) return
        zip.putNextEntry(ZipEntry(name)); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
    }

    private fun safeName(s: String) = s.replace(Regex("""[^\p{L}\p{N}]+"""), "_").trim('_').take(40)

    private fun fileBase(c: CardEntity): String = "${safeName(c.name.ifEmpty { c.company }.ifEmpty { "card" })}_${c.id}"

    private fun csv(s: String) = "\"" + s.replace("\"", "\"\"") + "\""

    /** Opens the phone's "new contact" screen pre-filled with this card. */
    fun addToContacts(context: Context, c: CardEntity) {
        val data = ArrayList<ContentValues>()
        c.phones.filter { it.number.isNotBlank() }.forEach { p ->
            data += ContentValues().apply {
                put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                put(ContactsContract.CommonDataKinds.Phone.NUMBER, p.number)
                val type = when (p.label) {
                    "Mobile", "WhatsApp" -> ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                    "Fax" -> ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK
                    "Home" -> ContactsContract.CommonDataKinds.Phone.TYPE_HOME
                    else -> ContactsContract.CommonDataKinds.Phone.TYPE_WORK
                }
                put(ContactsContract.CommonDataKinds.Phone.TYPE, type)
            }
        }
        c.emails.forEach { e ->
            data += ContentValues().apply {
                put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
                put(ContactsContract.CommonDataKinds.Email.ADDRESS, e)
                put(ContactsContract.CommonDataKinds.Email.TYPE, ContactsContract.CommonDataKinds.Email.TYPE_WORK)
            }
        }
        (c.websites + c.qrCodes.filter { it.startsWith("http", ignoreCase = true) }).distinct().forEach { url ->
            data += ContentValues().apply {
                put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE)
                put(ContactsContract.CommonDataKinds.Website.URL, url)
            }
        }
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.NAME, c.name)
            putExtra(ContactsContract.Intents.Insert.JOB_TITLE, c.title)
            putExtra(ContactsContract.Intents.Insert.COMPANY, c.company)
            putExtra(ContactsContract.Intents.Insert.POSTAL, c.address)
            putExtra(ContactsContract.Intents.Insert.NOTES, listOf(c.memoText, c.services).filter { it.isNotEmpty() }.joinToString("\n"))
            putParcelableArrayListExtra(ContactsContract.Intents.Insert.DATA, data)
        }
        context.startActivity(intent)
    }

    fun open(context: Context, uri: Uri, action: String = Intent.ACTION_VIEW) {
        runCatching { context.startActivity(Intent(action, uri)) }
    }

    fun webUri(s: String): Uri = Uri.parse(if (s.startsWith("http", true)) s else "https://$s")
}
