package com.maxility.cards.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/** The user's own digital business card. */
data class MyCard(
    val name: String = "",
    val title: String = "",
    val company: String = "",
    val mobile: String = "",
    val phone: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val linkedin: String = "",
    val instagram: String = "",
    val x: String = "",
    val facebook: String = "",
    val tiktok: String = "",
    val youtube: String = "",
    val photoPath: String = "",
    /** QR size as % of the screen width (25–100), and whether it's shown at all. */
    val qrSize: Int = 70,
    val qrVisible: Boolean = true,
    val theme: Int = 0,
    /** Custom brand colour (ARGB); 0 = use the preset [theme]. */
    val color: Long = 0,
    /** Optional second colour for icons and shapes (ARGB); 0 = same as the main colour. */
    val accent: Long = 0,
    /** Colours picked recently (ARGB), newest first. */
    val recentColors: List<Long> = emptyList(),
) {
    val isEmpty get() = name.isBlank() && company.isBlank() && mobile.isBlank() && email.isBlank()

    /**
     * Standard vCard 3.0. Any phone camera that scans the QR offers "Save contact".
     * The photo isn't included: it would make the QR too dense to scan.
     */
    fun toVCard(): String = buildString {
        fun esc(s: String) = s.trim().replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", "\\n")
        val parts = name.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        val first = parts.dropLast(1).joinToString(" ").ifEmpty { parts.firstOrNull().orEmpty() }
        val last = if (parts.size > 1) parts.last() else ""
        append("BEGIN:VCARD\r\nVERSION:3.0\r\n")
        append("N:${esc(last)};${esc(first)};;;\r\n")
        append("FN:${esc(name)}\r\n")
        if (company.isNotBlank()) append("ORG:${esc(company)}\r\n")
        if (title.isNotBlank()) append("TITLE:${esc(title)}\r\n")
        if (mobile.isNotBlank()) append("TEL;TYPE=CELL:${mobile.trim()}\r\n")
        if (phone.isNotBlank()) append("TEL;TYPE=WORK,VOICE:${phone.trim()}\r\n")
        if (email.isNotBlank()) append("EMAIL;TYPE=INTERNET,WORK:${email.trim()}\r\n")
        if (website.isNotBlank()) append("URL:${website.trim()}\r\n")
        if (linkedin.isNotBlank()) append("URL;TYPE=LinkedIn:${socialUrl(linkedin, "https://linkedin.com/in/")}\r\n")
        if (instagram.isNotBlank()) append("URL;TYPE=Instagram:${socialUrl(instagram, "https://instagram.com/")}\r\n")
        if (x.isNotBlank()) append("URL;TYPE=X:${socialUrl(x, "https://x.com/")}\r\n")
        if (facebook.isNotBlank()) append("URL;TYPE=Facebook:${socialUrl(facebook, "https://facebook.com/")}\r\n")
        if (tiktok.isNotBlank()) append("URL;TYPE=TikTok:${socialUrl(tiktok, "https://tiktok.com/@")}\r\n")
        if (youtube.isNotBlank()) append("URL;TYPE=YouTube:${socialUrl(youtube, "https://youtube.com/@")}\r\n")
        if (address.isNotBlank()) append("NOTE:${esc("Services: " + address)}\r\n") // shown as Services on the card
        append("END:VCARD")
    }

    companion object {
        /** "@name", "name" or a full link → full link. */
        fun socialUrl(v: String, base: String): String {
            val t = v.trim()
            return if (t.startsWith("http", true) || t.contains(".com", true)) t else base + t.removePrefix("@")
        }
    }
}

/** Keeps "My card" on the phone. */
class MyCardStore(context: Context) {
    private val prefs = context.getSharedPreferences("my_card", Context.MODE_PRIVATE)

    var card by mutableStateOf(load())
        private set

    fun save(c: MyCard) {
        card = c
        val o = JSONObject()
            .put("name", c.name).put("title", c.title).put("company", c.company)
            .put("mobile", c.mobile).put("phone", c.phone).put("email", c.email)
            .put("website", c.website).put("address", c.address)
            .put("linkedin", c.linkedin).put("instagram", c.instagram)
            .put("x", c.x).put("facebook", c.facebook).put("tiktok", c.tiktok).put("youtube", c.youtube)
            .put("photoPath", c.photoPath).put("qrSize", c.qrSize).put("qrVisible", c.qrVisible).put("theme", c.theme)
            .put("color", c.color).put("accent", c.accent).put("recentColors", org.json.JSONArray(c.recentColors))
        prefs.edit().putString("card", o.toString()).apply()
    }

    private fun load(): MyCard {
        val o = prefs.getString("card", null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return MyCard()
        return MyCard(
            name = o.optString("name"), title = o.optString("title"), company = o.optString("company"),
            mobile = o.optString("mobile"), phone = o.optString("phone"), email = o.optString("email"),
            website = o.optString("website"), address = o.optString("address"),
            linkedin = o.optString("linkedin"), instagram = o.optString("instagram"),
            x = o.optString("x"), facebook = o.optString("facebook"), tiktok = o.optString("tiktok"), youtube = o.optString("youtube"),
            photoPath = o.optString("photoPath"),
            qrSize = o.optInt("qrSize", 70), qrVisible = o.optBoolean("qrVisible", true), theme = o.optInt("theme"),
            color = o.optLong("color"), accent = o.optLong("accent"),
            recentColors = o.optJSONArray("recentColors")?.let { a -> (0 until a.length()).map { a.optLong(it) } }.orEmpty(),
        )
    }
}
