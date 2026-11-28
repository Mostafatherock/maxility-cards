package com.maxility.cards.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** A labelled phone number, e.g. ("Mobile", "+971 50 123 4567"). */
data class Phone(val label: String, val number: String)

/**
 * One site of the company when a card lists several (e.g. "Plastics Factory (Dubai)"), each with its own
 * address and numbers. The person's own phone / email stay on the card itself.
 */
data class Location(val name: String, val address: String = "", val phones: List<Phone> = emptyList()) {
    val isEmpty get() = name.isBlank() && address.isBlank() && phones.none { it.number.isNotBlank() }

    /** "Brass Factory: 12 Street, Sharjah · Tel +971 6 … · Fax +971 6 …" (for CSV and sharing). */
    fun summary(): String = listOfNotNull(
        address.replace("\n", ", ").takeIf { it.isNotBlank() },
        phones.filter { it.number.isNotBlank() }.joinToString(" · ") { "${it.label} ${it.number}".trim() }.takeIf { it.isNotBlank() },
    ).joinToString(" · ").let { if (name.isBlank()) it else "$name: $it" }
}

@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val title: String = "",
    val company: String = "",
    /** Up to [MAX_PHONES] numbers. */
    val phones: List<Phone> = emptyList(),
    val emails: List<String> = emptyList(),
    val websites: List<String> = emptyList(),
    val address: String = "",
    /** Products / services listed on the card. */
    @ColumnInfo(defaultValue = "") val services: String = "",
    /** Raw contents of every QR code / barcode found on the card (usually a link). */
    val qrCodes: List<String> = emptyList(),
    /** Everything the OCR read, kept so nothing is lost if a field was missed. */
    val rawText: String = "",
    val imagePath: String = "",
    /** Photo of the back of the card, empty if it has no back / it was skipped. */
    @ColumnInfo(defaultValue = "") val backImagePath: String = "",
    /** Typed or dictated note. */
    val memoText: String = "",
    /** Path of the recorded voice memo (m4a), empty if none. */
    val audioPath: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** The project (event / exhibition folder) this card belongs to; null = no project. */
    val projectId: Long? = null,
    /** Social profile links (Instagram, LinkedIn, …), stored as full URLs. */
    @ColumnInfo(defaultValue = "") val social: List<String> = emptyList(),
    /** Card text that didn't fit any field, so nothing is lost. */
    @ColumnInfo(defaultValue = "") val otherInfo: String = "",
    /** Values of the user's own custom fields, by [CustomField.id]. */
    @ColumnInfo(defaultValue = "") val customValues: Map<Long, String> = emptyMap(),
    /** Starred card. */
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
    /** Contact's own photo (picked by the user); empty = letter avatar. */
    @ColumnInfo(defaultValue = "") val photoPath: String = "",
    /** Free tags, e.g. "Client", "Gitex", "VIP". */
    @ColumnInfo(defaultValue = "") val tags: List<String> = emptyList(),
    /** Lead stage (see [LeadStage]); empty = not set. */
    @ColumnInfo(defaultValue = "") val stage: String = "",
    /** The company's sites when the card lists several; [address] then holds the first one's address. */
    @ColumnInfo(defaultValue = "") val locations: List<Location> = emptyList(),
) {
    /** The first web link found in a QR code on the card, or the raw QR text. */
    val qrLink: String
        get() = qrCodes.firstOrNull { it.startsWith("http", true) || it.startsWith("www.", true) }
            ?: qrCodes.firstOrNull().orEmpty()

    companion object {
        const val MAX_PHONES = 8
    }
}

/** Where a contact is in the sales pipeline. */
enum class LeadStage { Lead, Prospect, Customer, Partner, Inactive;
    companion object { fun of(s: String) = entries.firstOrNull { it.name == s } }
}

/**
 * When a card has more numbers than fit, drops the least important ones (fax first, then plain phone
 * numbers from the end), so the mobile and WhatsApp numbers are always kept. Order is kept.
 */
fun List<Phone>.keepImportant(max: Int = CardEntity.MAX_PHONES): List<Phone> {
    if (size <= max) return this
    fun rank(p: Phone) = when (p.label) { "Fax" -> 0; "Phone", "" -> 1; "Office", "Direct", "Home" -> 2; else -> 3 } // Mobile, WhatsApp
    val drop = withIndex().sortedWith(compareBy({ rank(it.value) }, { -it.index })).take(size - max).map { it.index }.toSet()
    return filterIndexed { i, _ -> i !in drop }
}

/** Drops empty entries at the end but keeps positions (so "Phone 3" stays Phone 3). */
fun List<Phone>.trimTrailingBlanks(): List<Phone> = dropLastWhile { it.number.isBlank() }
