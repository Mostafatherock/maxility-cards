package com.maxility.cards.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.FileProvider
import com.maxility.cards.data.CardEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Exporters {

    fun fileUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, context.packageName + ".files", file)

    /** Writes every card to a CSV (opens in Excel / Google Sheets) and opens the share sheet. */
    fun shareCsv(context: Context, cards: List<CardEntity>) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "business_cards.csv")
        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val header = listOf("Name", "Title", "Company") +
            (1..CardEntity.MAX_PHONES).map { "Phone $it" } +
            listOf("Emails", "Websites", "Address", "QR codes", "Memo", "Scanned at", "Has voice memo")
        file.bufferedWriter().use { w ->
            w.write("﻿") // BOM so Excel reads UTF-8 correctly
            w.write(header.joinToString(",") { csv(it) }); w.write("\r\n")
            for (c in cards) {
                val phones = (0 until CardEntity.MAX_PHONES).map { i ->
                    c.phones.getOrNull(i)?.let { "${it.label}: ${it.number}" }.orEmpty()
                }
                val row = listOf(c.name, c.title, c.company) + phones + listOf(
                    c.emails.joinToString("; "), c.websites.joinToString("; "), c.address,
                    c.qrCodes.joinToString("; "), c.memoText, date.format(Date(c.createdAt)),
                    if (c.audioPath.isNotEmpty()) "yes" else "",
                )
                w.write(row.joinToString(",") { csv(it) }); w.write("\r\n")
            }
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, fileUri(context, file))
            putExtra(Intent.EXTRA_SUBJECT, "Business cards")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Export cards"))
    }

    private fun csv(s: String) = "\"" + s.replace("\"", "\"\"") + "\""

    /** Opens the phone's "new contact" screen pre-filled with this card. */
    fun addToContacts(context: Context, c: CardEntity) {
        val data = ArrayList<ContentValues>()
        c.phones.forEach { p ->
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
            putExtra(ContactsContract.Intents.Insert.NOTES, c.memoText)
            putParcelableArrayListExtra(ContactsContract.Intents.Insert.DATA, data)
        }
        context.startActivity(intent)
    }

    fun open(context: Context, uri: Uri, action: String = Intent.ACTION_VIEW) {
        runCatching { context.startActivity(Intent(action, uri)) }
    }

    fun webUri(s: String): Uri = Uri.parse(if (s.startsWith("http", true)) s else "https://$s")
}
