package com.maxility.cards.scan

import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import com.maxility.cards.data.Phone
import com.maxility.cards.data.keepImportant

/** What an NFC tag / card / phone handed over. */
sealed interface NfcContent {
    data class Contact(val vcard: String) : NfcContent
    data class Link(val url: String) : NfcContent
    data class Text(val text: String) : NfcContent
}

/** Reads the NDEF message of a tapped NFC card, tag or phone. */
object NfcReader {
    fun read(tag: Tag): NfcContent? {
        val ndef = Ndef.get(tag) ?: return null
        val message = runCatching { ndef.cachedNdefMessage ?: run { ndef.connect(); ndef.ndefMessage.also { ndef.close() } } }
            .getOrNull() ?: return null
        val records = message.records
        // A contact (vCard) wins over a link; a link wins over plain text.
        records.firstOrNull { it.tnf == NdefRecord.TNF_MIME_MEDIA && String(it.type).lowercase().let { t -> "vcard" in t } }
            ?.let { return NfcContent.Contact(String(it.payload, Charsets.UTF_8)) }
        records.firstNotNullOfOrNull { it.toUri()?.toString() }?.let { uri ->
            return if (uri.startsWith("BEGIN:VCARD", true)) NfcContent.Contact(uri) else NfcContent.Link(uri)
        }
        records.firstOrNull { it.tnf == NdefRecord.TNF_WELL_KNOWN && it.type.contentEquals(NdefRecord.RTD_TEXT) }?.let { r ->
            val p = r.payload
            if (p.isEmpty()) return null
            val langLen = p[0].toInt() and 0x3F
            val utf16 = (p[0].toInt() and 0x80) != 0
            val text = String(p, 1 + langLen, p.size - 1 - langLen, if (utf16) Charsets.UTF_16 else Charsets.UTF_8)
            return if (text.trimStart().startsWith("BEGIN:VCARD", true)) NfcContent.Contact(text) else NfcContent.Text(text)
        }
        return null
    }
}

/** Minimal vCard (2.1 / 3.0 / 4.0) reader: name, title, company, phones, emails, websites, address. */
object VCard {
    fun parse(text: String): ParsedCard {
        // Unfold continuation lines (a line starting with a space continues the previous one).
        val lines = text.replace("\r\n", "\n").replace("\n ", "").replace("\n\t", "").lines()
        var fn = ""; var n = ""; var org = ""; var title = ""; var adr = ""
        val phones = mutableListOf<Phone>(); val emails = mutableListOf<String>(); val urls = mutableListOf<String>()
        for (line in lines) {
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val head = line.substring(0, colon)
            val value = line.substring(colon + 1).replace("\\,", ",").replace("\\;", ";").replace("\\n", "\n").trim()
            val parts = head.split(';')
            val key = parts[0].substringAfter('.').uppercase()
            val params = parts.drop(1).joinToString(";").uppercase()
            when (key) {
                "FN" -> fn = value
                "N" -> n = value.split(';').let { p -> listOfNotNull(p.getOrNull(3), p.getOrNull(1), p.getOrNull(2), p.getOrNull(0), p.getOrNull(4)) }
                    .filter { it.isNotBlank() }.joinToString(" ")
                "ORG" -> org = value.split(';').filter { it.isNotBlank() }.joinToString(", ")
                "TITLE" -> title = value
                "TEL" -> if (value.isNotBlank()) phones += Phone(phoneLabel(params), value.removePrefix("tel:"))
                "EMAIL" -> if (value.isNotBlank()) emails += value.removePrefix("mailto:")
                "URL" -> if (value.isNotBlank()) urls += value
                "ADR" -> adr = value.split(';').map { it.trim() }.filter { it.isNotBlank() }.joinToString(", ")
            }
        }
        return ParsedCard(
            name = fn.ifBlank { n }, title = title, company = org,
            phones = phones.distinctBy { it.number }.keepImportant(), emails = emails.distinct(), websites = urls.distinct(), address = adr,
        )
    }

    private fun phoneLabel(params: String) = when {
        "FAX" in params -> "Fax"
        "CELL" in params || "MOBILE" in params -> "Mobile"
        "WORK" in params -> "Office"
        "HOME" in params -> "Home"
        else -> "Phone"
    }
}
