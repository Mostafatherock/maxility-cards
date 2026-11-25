package com.maxility.cards.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A column in the spreadsheet view and in CSV exports. */
enum class Column(
    val label: String,
    val widthDp: Int,
    val multiline: Boolean = false,
    val editable: Boolean = true,
) {
    NAME("Name", 150),
    TITLE("Title", 160),
    COMPANY("Company", 170),
    PHONE1("Phone 1", 150),
    PHONE2("Phone 2", 150),
    PHONE3("Phone 3", 150),
    PHONE4("Phone 4", 150),
    PHONE5("Phone 5", 150),
    EMAIL1("Email", 210),
    EMAIL2("Email 2", 210),
    ADDRESS("Address", 230, multiline = true),
    WEBSITES("Websites", 190),
    SERVICES("Services provided", 230, multiline = true),
    QR_LINK("QR link", 220),
    MEMO("Memo", 260, multiline = true),
    SCANNED("Scanned", 140, editable = false);

    fun get(c: CardEntity): String = when (this) {
        NAME -> c.name
        TITLE -> c.title
        COMPANY -> c.company
        PHONE1, PHONE2, PHONE3, PHONE4, PHONE5 -> c.phones.getOrNull(phoneIndex)?.number.orEmpty()
        EMAIL1 -> c.emails.getOrNull(0).orEmpty()
        // "Email 2" also carries any further emails so nothing is lost.
        EMAIL2 -> c.emails.drop(1).joinToString("; ")
        ADDRESS -> c.address
        WEBSITES -> c.websites.joinToString("; ")
        SERVICES -> c.services
        QR_LINK -> c.qrLink
        MEMO -> c.memoText
        SCANNED -> DATE.format(Date(c.createdAt))
    }

    fun set(c: CardEntity, raw: String): CardEntity {
        val v = raw.trim()
        return when (this) {
            NAME -> c.copy(name = v)
            TITLE -> c.copy(title = v)
            COMPANY -> c.copy(company = v)
            PHONE1, PHONE2, PHONE3, PHONE4, PHONE5 -> {
                val list = c.phones.toMutableList()
                while (list.size <= phoneIndex) list += Phone("Phone", "")
                list[phoneIndex] = list[phoneIndex].copy(number = v)
                c.copy(phones = list.trimTrailingBlanks())
            }
            EMAIL1 -> c.copy(emails = (listOf(v) + c.emails.drop(1)).filter { it.isNotEmpty() })
            EMAIL2 -> c.copy(emails = (c.emails.take(1) + split(v)).filter { it.isNotEmpty() })
            ADDRESS -> c.copy(address = v)
            WEBSITES -> c.copy(websites = split(v))
            SERVICES -> c.copy(services = v)
            QR_LINK -> {
                val old = c.qrLink
                val rest = c.qrCodes.filter { it != old }
                c.copy(qrCodes = if (v.isEmpty()) rest else listOf(v) + rest)
            }
            MEMO -> c.copy(memoText = v)
            SCANNED -> c
        }
    }

    private val phoneIndex get() = ordinal - PHONE1.ordinal

    companion object {
        private val DATE = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        private fun split(s: String) = s.split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }

        val DEFAULT_ORDER = listOf(
            NAME, TITLE, COMPANY, PHONE1, PHONE2, PHONE3, EMAIL1, EMAIL2, ADDRESS, WEBSITES, SERVICES,
            QR_LINK, MEMO, PHONE4, PHONE5, SCANNED,
        )
        val DEFAULT_HIDDEN = setOf(PHONE4, PHONE5, SCANNED)
    }
}

/** Remembers the column order and which columns are hidden. */
class ColumnPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("columns", Context.MODE_PRIVATE)

    var order by mutableStateOf(loadOrder())
        private set
    var hidden by mutableStateOf(loadHidden())
        private set

    val visible: List<Column> get() = order.filter { it !in hidden }

    fun move(column: Column, delta: Int) {
        val list = order.toMutableList()
        val from = list.indexOf(column)
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (from == to) return
        list.removeAt(from); list.add(to, column)
        order = list; save()
    }

    fun setVisible(column: Column, show: Boolean) {
        hidden = if (show) hidden - column else hidden + column
        save()
    }

    fun reset() {
        order = Column.DEFAULT_ORDER; hidden = Column.DEFAULT_HIDDEN; save()
    }

    private fun save() {
        prefs.edit()
            .putString("order", order.joinToString(",") { it.name })
            .putString("hidden", hidden.joinToString(",") { it.name })
            .apply()
    }

    private fun parse(s: String?) = s.orEmpty().split(',').mapNotNull { n -> Column.entries.firstOrNull { it.name == n } }

    private fun loadOrder(): List<Column> {
        val saved = parse(prefs.getString("order", null)).distinct()
        return saved + Column.DEFAULT_ORDER.filter { it !in saved } // new columns appear at the end
    }

    private fun loadHidden(): Set<Column> =
        if (prefs.contains("hidden")) parse(prefs.getString("hidden", null)).toSet() else Column.DEFAULT_HIDDEN
}
