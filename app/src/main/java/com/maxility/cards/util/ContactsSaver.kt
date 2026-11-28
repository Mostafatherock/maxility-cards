package com.maxility.cards.util

import android.content.ContentProviderOperation
import android.content.Context
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.Duplicates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Saves cards as real phone contacts (needs the Contacts permission), each in a label / group such as
 * "Maxility Cards" or the project's name so they're easy to find. Contacts with the same phone or email
 * are skipped unless [addDuplicates].
 */
object ContactsSaver {
    /** An account that holds contacts on this phone (e.g. a Google account); null name = the phone itself. */
    data class Account(val type: String?, val name: String?) {
        val label: String get() = name ?: "Phone"
    }

    data class Result(val added: Int, val skipped: Int)

    fun accounts(context: Context): List<Account> {
        val out = linkedSetOf<Account>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts.ACCOUNT_TYPE, ContactsContract.RawContacts.ACCOUNT_NAME),
                null, null, null,
            )?.use { c -> while (c.moveToNext()) out += Account(c.getString(0), c.getString(1)) }
        }
        // Prefer Google accounts (synced), then others; the phone itself last.
        return out.sortedBy { if (it.type == "com.google") 0 else if (it.name == null) 2 else 1 }.ifEmpty { listOf(Account(null, null)) }
    }

    suspend fun save(context: Context, cards: List<CardEntity>, account: Account, groupName: String, addDuplicates: Boolean): Result =
        withContext(Dispatchers.IO) {
            val cr = context.contentResolver
            val existing = if (addDuplicates) emptySet() else existingKeys(context)
            val groupId = groupFor(context, account, groupName)
            var added = 0; var skipped = 0
            for (c in cards) {
                val keys = c.phones.map { Duplicates.phoneKey(it.number) }.filter { it.length >= 6 } + c.emails.map { it.lowercase() }
                if (keys.any { it in existing }) { skipped++; continue }
                val ops = ArrayList<ContentProviderOperation>()
                ops += ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, account.type)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, account.name).build()
                fun data(mime: String, vararg values: Pair<String, Any?>) {
                    ops += ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, mime)
                        .apply { values.forEach { (k, v) -> withValue(k, v) } }.build()
                }
                data(CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE, CommonDataKinds.StructuredName.DISPLAY_NAME to c.name.ifBlank { c.company })
                if (c.company.isNotBlank() || c.title.isNotBlank()) {
                    data(CommonDataKinds.Organization.CONTENT_ITEM_TYPE, CommonDataKinds.Organization.COMPANY to c.company, CommonDataKinds.Organization.TITLE to c.title)
                }
                c.phones.filter { it.number.isNotBlank() }.forEach { p ->
                    val type = when (p.label) {
                        "Mobile", "WhatsApp" -> CommonDataKinds.Phone.TYPE_MOBILE
                        "Fax" -> CommonDataKinds.Phone.TYPE_FAX_WORK
                        "Home" -> CommonDataKinds.Phone.TYPE_HOME
                        else -> CommonDataKinds.Phone.TYPE_WORK
                    }
                    data(CommonDataKinds.Phone.CONTENT_ITEM_TYPE, CommonDataKinds.Phone.NUMBER to p.number, CommonDataKinds.Phone.TYPE to type)
                }
                c.emails.forEach { data(CommonDataKinds.Email.CONTENT_ITEM_TYPE, CommonDataKinds.Email.ADDRESS to it, CommonDataKinds.Email.TYPE to CommonDataKinds.Email.TYPE_WORK) }
                c.websites.forEach { data(CommonDataKinds.Website.CONTENT_ITEM_TYPE, CommonDataKinds.Website.URL to it) }
                if (c.locations.isEmpty()) {
                    if (c.address.isNotBlank()) data(CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE, CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS to c.address)
                } else c.locations.forEach { l ->
                    // Each site with its name as the label ("Brass Factory (Sharjah)").
                    val label = l.name.ifBlank { c.company }
                    if (l.address.isNotBlank()) data(
                        CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE, CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS to l.address,
                        CommonDataKinds.StructuredPostal.TYPE to CommonDataKinds.StructuredPostal.TYPE_CUSTOM, CommonDataKinds.StructuredPostal.LABEL to label,
                    )
                    l.phones.filter { it.number.isNotBlank() }.forEach { p ->
                        data(
                            CommonDataKinds.Phone.CONTENT_ITEM_TYPE, CommonDataKinds.Phone.NUMBER to p.number,
                            CommonDataKinds.Phone.TYPE to CommonDataKinds.Phone.TYPE_CUSTOM,
                            CommonDataKinds.Phone.LABEL to if (p.label == "Fax") "$label Fax" else label,
                        )
                    }
                }
                val note = listOf(c.memoText, c.services).filter { it.isNotBlank() }.joinToString("\n")
                if (note.isNotBlank()) data(CommonDataKinds.Note.CONTENT_ITEM_TYPE, CommonDataKinds.Note.NOTE to note)
                val picture = listOf(c.photoPath, c.imagePath).firstOrNull { it.isNotEmpty() && File(it).exists() }
                picture?.let { path -> runCatching { File(path).readBytes() }.getOrNull()?.takeIf { it.size < 900_000 } }
                    ?.let { bytes -> data(CommonDataKinds.Photo.CONTENT_ITEM_TYPE, CommonDataKinds.Photo.PHOTO to bytes) }
                if (groupId != null) data(CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE, CommonDataKinds.GroupMembership.GROUP_ROW_ID to groupId)
                runCatching { cr.applyBatch(ContactsContract.AUTHORITY, ops) }.onSuccess { added++ }.onFailure { skipped++ }
            }
            Result(added, skipped)
        }

    /** Phone numbers (last 9 digits) and emails already in the phone's contacts. */
    private fun existingKeys(context: Context): Set<String> {
        val keys = HashSet<String>()
        runCatching {
            context.contentResolver.query(CommonDataKinds.Phone.CONTENT_URI, arrayOf(CommonDataKinds.Phone.NUMBER), null, null, null)
                ?.use { c -> while (c.moveToNext()) c.getString(0)?.let { keys += Duplicates.phoneKey(it) } }
            context.contentResolver.query(CommonDataKinds.Email.CONTENT_URI, arrayOf(CommonDataKinds.Email.ADDRESS), null, null, null)
                ?.use { c -> while (c.moveToNext()) c.getString(0)?.let { keys += it.lowercase() } }
        }
        return keys.filter { it.length >= 6 || it.contains("@") }.toSet()
    }

    /** Finds or creates the contact label / group in that account. */
    private fun groupFor(context: Context, account: Account, title: String): Long? = runCatching {
        val cr = context.contentResolver
        val sel = "${ContactsContract.Groups.TITLE}=? AND ${ContactsContract.Groups.DELETED}=0 AND " +
            (if (account.name == null) "${ContactsContract.Groups.ACCOUNT_NAME} IS NULL" else "${ContactsContract.Groups.ACCOUNT_NAME}=?")
        val args = if (account.name == null) arrayOf(title) else arrayOf(title, account.name)
        cr.query(ContactsContract.Groups.CONTENT_URI, arrayOf(ContactsContract.Groups._ID), sel, args, null)?.use { c ->
            if (c.moveToFirst()) return@runCatching c.getLong(0)
        }
        val values = android.content.ContentValues().apply {
            put(ContactsContract.Groups.TITLE, title)
            put(ContactsContract.Groups.GROUP_VISIBLE, 1)
            put(ContactsContract.Groups.ACCOUNT_TYPE, account.type)
            put(ContactsContract.Groups.ACCOUNT_NAME, account.name)
        }
        cr.insert(ContactsContract.Groups.CONTENT_URI, values)?.lastPathSegment?.toLongOrNull()
    }.getOrNull()
}
