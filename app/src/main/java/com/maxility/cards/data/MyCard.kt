package com.maxility.cards.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * Kinds of extra field on My card ("+ Add field"). Social kinds have a base link (so "@name" works) and a
 * brand colour (used when Settings → My card → Icon colours is set to the platforms' own colours).
 */
enum class MyFieldType(val base: String = "", val brand: Long = 0, val vcardType: String = "") {
    PHONE, EMAIL, ADDRESS, WEBSITE,
    LINKEDIN("https://linkedin.com/in/", 0xFF0A66C2, "LinkedIn"),
    INSTAGRAM("https://instagram.com/", 0xFFE4405F, "Instagram"),
    X("https://x.com/", 0xFF000000, "X"),
    FACEBOOK("https://facebook.com/", 0xFF1877F2, "Facebook"),
    YOUTUBE("https://youtube.com/@", 0xFFFF0000, "YouTube"),
    TIKTOK("https://tiktok.com/@", 0xFF000000, "TikTok"),
    WHATSAPP("https://wa.me/", 0xFF25D366, "WhatsApp"),
    TELEGRAM("https://t.me/", 0xFF26A5E4, "Telegram"),
    SNAPCHAT("https://snapchat.com/add/", 0xFFFFFC00, "Snapchat"),
    LINK;

    val isSocial get() = base.isNotEmpty()
}

/** A stable id, so the order of My card can refer to an extra field even after others are removed. */
fun newFieldId(): String = java.util.UUID.randomUUID().toString()

data class MyField(val type: MyFieldType, val value: String, val id: String = newFieldId())

/**
 * Where one item sits on the card's header when the user has moved things (My card → Edit layout).
 * [key] is "name", "title", "company" or "photo"; [x] and [y] are the top-left corner as a fraction of the
 * header (0–1); [size] is a text / photo scale (0.6–1.6).
 */
data class MyPlace(val key: String, val x: Float, val y: Float, val size: Float = 1f)

/** The main information the user can put in order (Edit info list and the card). */
val CORE_ORDER = listOf("name", "title", "company", "mobile", "email", "website", "services")

/** The user's own digital business card. */
data class MyCard(
    val name: String = "",
    val title: String = "",
    val company: String = "",
    /** The main phone (default field "Phone"); more phones are extra fields. */
    val mobile: String = "",
    val email: String = "",
    val website: String = "",
    /** Free text, one service per line or a sentence. */
    val services: String = "",
    /** Fields added with "+ Add field": more phones / emails, address, social profiles, other links. */
    val extra: List<MyField> = emptyList(),
    val photoPath: String = "",
    /** Photo size on the card, % of the normal size (60–100; the photo is never larger than the standard size). */
    val photoSize: Int = 100,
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
    /** Social icons in each platform's own colours (true) or in the card's colours (false). */
    val brandIcons: Boolean = false,
    /** Optional banner image (3:1) behind the name; empty = colour only. */
    val bannerPath: String = "",
    /** How strongly the banner image shows over the card colour, 0–100 %. */
    val bannerOpacity: Int = 100,
    /** Custom positions for the header items; empty = the standard layout. */
    val layout: List<MyPlace> = emptyList(),
    /** Order of the main information (see [CORE_ORDER]). */
    val order: List<String> = CORE_ORDER,
) {
    val isEmpty get() = name.isBlank() && company.isBlank() && mobile.isBlank() && email.isBlank()

    /** The main fields in the user's order; any missing key is added at the end. */
    fun orderedCore(): List<String> = fullOrder().filter { it in CORE_ORDER }

    /**
     * Every item on My card in the user's order: main fields by key ("name", "mobile", …) and extra fields by
     * [MyField.id]. Items that are not in the saved order yet (new ones) go at the end.
     */
    fun fullOrder(): List<String> {
        val ids = extra.map { it.id }
        val kept = order.filter { it in CORE_ORDER || it in ids }.distinct()
        return kept + CORE_ORDER.filter { it !in kept } + ids.filter { it !in kept }
    }

    fun extraById(id: String): MyField? = extra.firstOrNull { it.id == id }

    fun coreValue(key: String): String = when (key) {
        "name" -> name; "title" -> title; "company" -> company; "mobile" -> mobile
        "email" -> email; "website" -> website; "services" -> services; else -> ""
    }

    fun withCore(key: String, v: String): MyCard = when (key) {
        "name" -> copy(name = v); "title" -> copy(title = v); "company" -> copy(company = v); "mobile" -> copy(mobile = v)
        "email" -> copy(email = v); "website" -> copy(website = v); "services" -> copy(services = v); else -> this
    }

    /** Moves one main field up (-1) or down (+1) in the order. */
    fun moved(key: String, delta: Int): MyCard {
        val o = fullOrder().toMutableList(); val i = o.indexOf(key); val j = i + delta
        if (i >= 0 && j in o.indices) { o.removeAt(i); o.add(j, key) }
        return copy(order = o)
    }

    fun fields(type: MyFieldType) = extra.filter { it.type == type && it.value.isNotBlank() }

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
        fields(MyFieldType.PHONE).forEach { append("TEL;TYPE=WORK,VOICE:${it.value.trim()}\r\n") }
        if (email.isNotBlank()) append("EMAIL;TYPE=INTERNET,WORK:${email.trim()}\r\n")
        fields(MyFieldType.EMAIL).forEach { append("EMAIL;TYPE=INTERNET:${it.value.trim()}\r\n") }
        if (website.isNotBlank()) append("URL:${website.trim()}\r\n")
        fields(MyFieldType.WEBSITE).forEach { append("URL:${it.value.trim()}\r\n") }
        fields(MyFieldType.LINK).forEach { append("URL:${it.value.trim()}\r\n") }
        // Address as one street line: phones split it into the right parts when saving.
        fields(MyFieldType.ADDRESS).forEach { append("ADR;TYPE=WORK:;;${esc(it.value.replace("\n", ", "))};;;;\r\n") }
        extra.filter { it.type.isSocial && it.value.isNotBlank() }.forEach {
            append("URL;TYPE=${it.type.vcardType}:${socialUrl(it.value, it.type)}\r\n")
        }
        if (services.isNotBlank()) append("NOTE:${esc("Services: " + services)}\r\n")
        append("END:VCARD")
    }

    companion object {
        /** "@name", "name", a number (WhatsApp) or a full link → full link. */
        fun socialUrl(v: String, type: MyFieldType): String {
            val t = v.trim()
            if (t.startsWith("http", true) || Regex("""\.[a-z]{2,}/""", RegexOption.IGNORE_CASE).containsMatchIn(t)) return t
            if (type == MyFieldType.WHATSAPP) return type.base + t.filter { it.isDigit() }
            return type.base + t.removePrefix("@")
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
        prefs.edit().putString("card", toJson(c).toString()).apply()
    }

    private fun load(): MyCard =
        prefs.getString("card", null)?.let { runCatching { fromJson(JSONObject(it)) }.getOrNull() } ?: MyCard()

    companion object {
        fun toJson(c: MyCard): JSONObject = JSONObject()
            .put("v", 2)
            .put("name", c.name).put("title", c.title).put("company", c.company)
            .put("mobile", c.mobile).put("email", c.email).put("website", c.website).put("services", c.services)
            .put("extra", JSONArray(c.extra.map { JSONObject().put("type", it.type.name).put("value", it.value).put("id", it.id) }))
            .put("photoPath", c.photoPath).put("photoSize", c.photoSize)
            .put("qrSize", c.qrSize).put("qrVisible", c.qrVisible).put("theme", c.theme)
            .put("color", c.color).put("accent", c.accent).put("recentColors", JSONArray(c.recentColors))
            .put("brandIcons", c.brandIcons)
            .put("bannerPath", c.bannerPath).put("bannerOpacity", c.bannerOpacity)
            .put("order", JSONArray(c.fullOrder()))
            .put("layout", JSONArray(c.layout.map {
                JSONObject().put("key", it.key).put("x", it.x.toDouble()).put("y", it.y.toDouble()).put("size", it.size.toDouble())
            }))

        /** Reads both the current format and the first one (fixed social fields, services kept in "address"). */
        fun fromJson(o: JSONObject): MyCard {
            val extra = mutableListOf<MyField>()
            val services: String
            if (o.optInt("v", 1) >= 2) {
                val a = o.optJSONArray("extra")
                if (a != null) for (i in 0 until a.length()) {
                    val f = a.optJSONObject(i) ?: continue
                    val type = MyFieldType.entries.firstOrNull { it.name == f.optString("type") } ?: continue
                    extra += MyField(type, f.optString("value"), f.optString("id").ifEmpty { "x$i" })
                }
                services = o.optString("services")
            } else {
                o.optString("phone").takeIf { it.isNotBlank() }?.let { extra += MyField(MyFieldType.PHONE, it) }
                listOf(
                    "linkedin" to MyFieldType.LINKEDIN, "instagram" to MyFieldType.INSTAGRAM, "x" to MyFieldType.X,
                    "facebook" to MyFieldType.FACEBOOK, "tiktok" to MyFieldType.TIKTOK, "youtube" to MyFieldType.YOUTUBE,
                ).forEach { (key, type) -> o.optString(key).takeIf { it.isNotBlank() }?.let { extra += MyField(type, it) } }
                services = o.optString("address") // the first version showed this field as Services
            }
            return MyCard(
                name = o.optString("name"), title = o.optString("title"), company = o.optString("company"),
                mobile = o.optString("mobile"), email = o.optString("email"), website = o.optString("website"),
                services = services, extra = extra,
                photoPath = o.optString("photoPath"), photoSize = o.optInt("photoSize", 100).coerceIn(60, 100),
                qrSize = o.optInt("qrSize", 70), qrVisible = o.optBoolean("qrVisible", true), theme = o.optInt("theme"),
                color = o.optLong("color"), accent = o.optLong("accent"),
                recentColors = o.optJSONArray("recentColors")?.let { a -> (0 until a.length()).map { a.optLong(it) } }.orEmpty(),
                brandIcons = o.optBoolean("brandIcons", false),
                bannerPath = o.optString("bannerPath"), bannerOpacity = o.optInt("bannerOpacity", 100),
                order = o.optJSONArray("order")?.let { a -> (0 until a.length()).map { a.optString(it) } }?.takeIf { it.isNotEmpty() } ?: CORE_ORDER,
                layout = o.optJSONArray("layout")?.let { a ->
                    (0 until a.length()).mapNotNull { i ->
                        a.optJSONObject(i)?.let { p -> MyPlace(p.optString("key"), p.optDouble("x", 0.0).toFloat(), p.optDouble("y", 0.0).toFloat(), p.optDouble("size", 1.0).toFloat()) }
                    }
                }.orEmpty(),
            )
        }
    }
}
