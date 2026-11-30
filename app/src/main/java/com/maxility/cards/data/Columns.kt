package com.maxility.cards.data

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.maxility.cards.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Anything that can be a column in the sheet and in exports: a built-in [Column] or a [CustomColumn]. */
sealed interface SheetField {
    /** Stable id used to remember order/visibility. */
    val key: String
    val widthDp: Int
    val multiline: Boolean
    val editable: Boolean
    fun label(context: Context): String
    fun get(c: CardEntity): String
    fun set(c: CardEntity, raw: String): CardEntity
}

/** A built-in column. */
enum class Column(
    @StringRes val labelRes: Int,
    override val widthDp: Int,
    override val multiline: Boolean = false,
    override val editable: Boolean = true,
) : SheetField {
    NAME(R.string.col_name, 150),
    TITLE(R.string.col_title, 160),
    COMPANY(R.string.col_company, 170),
    GROUP(R.string.col_group, 170),
    PHONE1(R.string.col_phone1, 150),
    PHONE2(R.string.col_phone2, 150),
    PHONE3(R.string.col_phone3, 150),
    PHONE4(R.string.col_phone4, 150),
    PHONE5(R.string.col_phone5, 150),
    /** Numbers after the fifth, separated by "; ". */
    PHONE_MORE(R.string.col_phone_more, 200),
    EMAIL1(R.string.col_email1, 210),
    EMAIL2(R.string.col_email2, 210),
    ADDRESS(R.string.col_address, 230, multiline = true),
    /** Every site after the first (the first one's address is in Address). Edited on the card page. */
    LOCATIONS(R.string.col_other_locations, 260, multiline = true, editable = false),
    WEBSITES(R.string.col_websites, 190),
    SOCIAL(R.string.col_social, 230),
    SERVICES(R.string.col_services, 230, multiline = true),
    QR_LINK(R.string.col_qr_link, 220),
    OTHER_INFO(R.string.col_other_info, 260, multiline = true),
    MEMO(R.string.col_memo, 260, multiline = true),
    TAGS(R.string.col_tags, 200),
    STAGE(R.string.col_stage, 120),
    FAVORITE(R.string.col_favorite, 90),
    SCANNED(R.string.col_scanned, 140, editable = false);

    override val key: String get() = name
    override fun label(context: Context): String = context.getString(labelRes)

    val isPhone get() = this in setOf(PHONE1, PHONE2, PHONE3, PHONE4, PHONE5, PHONE_MORE)

    override fun get(c: CardEntity): String = when (this) {
        NAME -> c.name
        TITLE -> c.title
        COMPANY -> c.company
        GROUP -> c.companyGroup
        PHONE1, PHONE2, PHONE3, PHONE4, PHONE5 -> c.phones.getOrNull(phoneIndex)?.number.orEmpty()
        PHONE_MORE -> c.phones.drop(5).map { it.number }.filter { it.isNotBlank() }.joinToString("; ")
        EMAIL1 -> c.emails.getOrNull(0).orEmpty()
        // "Email 2" also carries any further emails so nothing is lost.
        EMAIL2 -> c.emails.drop(1).joinToString("; ")
        ADDRESS -> c.address
        // The first site's address is already in Address, so it shows only its name and numbers here.
        LOCATIONS -> c.locations.mapIndexed { i, l -> if (i == 0 && l.address == c.address) l.copy(address = "") else l }
            .filter { it.address.isNotBlank() || it.phones.any { p -> p.number.isNotBlank() } }
            .joinToString(" | ") { it.summary() }
        WEBSITES -> c.websites.joinToString("; ")
        SOCIAL -> c.social.joinToString("; ")
        SERVICES -> c.services
        QR_LINK -> c.qrLink
        OTHER_INFO -> c.otherInfo
        MEMO -> c.memoText
        TAGS -> c.tags.joinToString("; ")
        STAGE -> c.stage
        FAVORITE -> if (c.favorite) "★" else ""
        SCANNED -> DATE.format(Date(c.createdAt))
    }

    override fun set(c: CardEntity, raw: String): CardEntity {
        val v = raw.trim()
        return when (this) {
            NAME -> c.copy(name = v)
            TITLE -> c.copy(title = v)
            COMPANY -> c.copy(company = v)
            GROUP -> c.copy(companyGroup = v)
            PHONE1, PHONE2, PHONE3, PHONE4, PHONE5 -> {
                val list = c.phones.toMutableList()
                while (list.size <= phoneIndex) list += Phone("Phone", "")
                list[phoneIndex] = list[phoneIndex].copy(number = v)
                c.copy(phones = list.trimTrailingBlanks())
            }
            PHONE_MORE -> {
                val first = c.phones.take(5).toMutableList()
                while (first.size < 5 && split(v).isNotEmpty()) first += Phone("Phone", "")
                val old = c.phones.drop(5)
                val more = split(v).mapIndexed { i, n -> Phone(old.getOrNull(i)?.label ?: "Phone", n) }
                c.copy(phones = (first + more).take(CardEntity.MAX_PHONES).trimTrailingBlanks())
            }
            EMAIL1 -> c.copy(emails = (listOf(v) + c.emails.drop(1)).filter { it.isNotEmpty() })
            EMAIL2 -> c.copy(emails = (c.emails.take(1) + split(v)).filter { it.isNotEmpty() })
            ADDRESS -> c.copy(address = v)
            LOCATIONS -> c
            WEBSITES -> c.copy(websites = split(v))
            SOCIAL -> c.copy(social = split(v))
            SERVICES -> c.copy(services = v)
            QR_LINK -> {
                val old = c.qrLink
                val rest = c.qrCodes.filter { it != old }
                c.copy(qrCodes = if (v.isEmpty()) rest else listOf(v) + rest)
            }
            OTHER_INFO -> c.copy(otherInfo = v)
            MEMO -> c.copy(memoText = v)
            TAGS -> c.copy(tags = split(v))
            STAGE -> c.copy(stage = LeadStage.entries.firstOrNull { it.name.equals(v, true) }?.name ?: v)
            FAVORITE -> c.copy(favorite = v.isNotEmpty() && v != "0" && !v.equals("no", true))
            SCANNED -> c
        }
    }

    private val phoneIndex get() = ordinal - PHONE1.ordinal

    companion object {
        private val DATE = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        fun split(s: String) = s.split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }

        val DEFAULT_ORDER = listOf(
            NAME, TITLE, COMPANY, GROUP, PHONE1, PHONE2, PHONE3, EMAIL1, EMAIL2, ADDRESS, LOCATIONS, WEBSITES, SOCIAL, SERVICES,
            QR_LINK, MEMO, TAGS, STAGE, FAVORITE, PHONE4, PHONE5, PHONE_MORE, SCANNED,
        )
        val DEFAULT_HIDDEN = setOf(PHONE4, PHONE5, PHONE_MORE, SCANNED, FAVORITE, GROUP)
    }
}

/** A column for one of the user's own fields. */
data class CustomColumn(val def: CustomField) : SheetField {
    override val key: String get() = keyFor(def.id)
    override val widthDp: Int get() = 190
    override val multiline: Boolean get() = def.fieldType == FieldType.LongText || def.fieldType == FieldType.Text
    override val editable: Boolean get() = true
    override fun label(context: Context): String = def.name
    override fun get(c: CardEntity): String = c.customValues[def.id].orEmpty()
    override fun set(c: CardEntity, raw: String): CardEntity {
        val v = raw.trim()
        return c.copy(customValues = if (v.isEmpty()) c.customValues - def.id else c.customValues + (def.id to v))
    }

    companion object {
        fun keyFor(id: Long) = "custom:$id"
    }
}

/** Remembers the column order and which columns are hidden (built-in and custom). */
class ColumnPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("columns", Context.MODE_PRIVATE)

    /** Saved order of column keys; custom fields not in it yet are added at the end. */
    var orderKeys by mutableStateOf(loadOrder())
        private set
    var hiddenKeys by mutableStateOf(loadHidden())
        private set

    /** All columns (built-in + custom) in the user's order. */
    fun ordered(custom: List<CustomField>): List<SheetField> {
        val byKey: Map<String, SheetField> =
            // "Other info" is no longer shown or exported (raw card text stays hidden, for search only).
            (Column.entries.filter { it != Column.OTHER_INFO } + custom.map { CustomColumn(it) }).associateBy { it.key }
        val known = orderKeys.mapNotNull { byKey[it] }
        return known + byKey.values.filter { f -> f.key !in orderKeys }
    }

    fun visible(custom: List<CustomField>): List<SheetField> = ordered(custom).filter { it.key !in hiddenKeys }

    fun move(all: List<SheetField>, field: SheetField, delta: Int) {
        val list = all.map { it.key }.toMutableList()
        val from = list.indexOf(field.key)
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (from < 0 || from == to) return
        list.removeAt(from); list.add(to, field.key)
        orderKeys = list; save()
    }

    fun setVisible(field: SheetField, show: Boolean) {
        hiddenKeys = if (show) hiddenKeys - field.key else hiddenKeys + field.key
        save()
    }

    fun forget(field: SheetField) {
        orderKeys = orderKeys - field.key; hiddenKeys = hiddenKeys - field.key; save()
    }

    fun reset() {
        orderKeys = Column.DEFAULT_ORDER.map { it.key }; hiddenKeys = Column.DEFAULT_HIDDEN.map { it.key }.toSet(); save()
    }

    private fun save() {
        prefs.edit()
            .putString("order", orderKeys.joinToString(","))
            .putString("hidden", hiddenKeys.joinToString(","))
            .apply()
    }

    private fun parse(s: String?) = s.orEmpty().split(',').filter { it.isNotBlank() }

    private fun loadOrder(): List<String> {
        val saved = parse(prefs.getString("order", null)).distinct()
        // New built-in columns appear in their default place relative to the saved ones.
        val missing = Column.DEFAULT_ORDER.map { it.key }.filter { it !in saved }
        if (missing.isEmpty()) return saved
        val result = saved.toMutableList()
        for (key in missing) {
            val defaultIndex = Column.DEFAULT_ORDER.indexOfFirst { it.key == key }
            val before = Column.DEFAULT_ORDER.take(defaultIndex).lastOrNull { it.key in result }?.key
            val at = if (before == null) 0 else result.indexOf(before) + 1
            result.add(at, key)
        }
        return result
    }

    private fun loadHidden(): Set<String> =
        if (prefs.contains("hidden")) parse(prefs.getString("hidden", null)).toSet()
        else Column.DEFAULT_HIDDEN.map { it.key }.toSet()
}
