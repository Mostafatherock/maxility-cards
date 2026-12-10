package com.maxility.cards.ownkey

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.maxility.cards.BuildConfig
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.Phone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * An AI key pasted on the phone: the phone sends the card photos straight to the AI with that key. Nothing goes
 * through the Maxility server.
 * - Personal edition (the owner's own build): Gemini, ChatGPT or Claude, any model; "Read with AI" on a card and,
 *   if turned on, automatically when a scan looks poor (30 Nov).
 * - Google Play edition (Gitex test build, owner 7 Dec, roadmap owner-ai-key-07): Claude only, model fixed to
 *   Claude Haiku; once a key is added, Claude reads every scan (then Gemini Nano, then the phone's own reader if
 *   Claude can't answer). The owner gives testers the key; the server AI can't work on an APK from outside Play.
 */
enum class OwnAiProvider(val label: String, val defaultModel: String) {
    Gemini("Google Gemini", "gemini-2.5-flash"),
    OpenAI("ChatGPT (OpenAI)", "gpt-4.1-mini"),
    Claude("Claude (Anthropic)", "claude-opus-5-5"),
}

/**
 * [auto]: read a scan automatically when it looks poor. [always]: personal edition only, read every scan
 * with the AI (the scan window then hides the "Read with AI" button). Both default to off.
 */
data class OwnAiConfig(val provider: OwnAiProvider, val key: String, val model: String, val auto: Boolean, val always: Boolean = false)

/** Fields read by the AI; empty = not on the card. */
data class AiCardFields(
    val name: String = "", val title: String = "", val company: String = "", val group: String = "",
    val phones: List<Phone> = emptyList(), val emails: List<String> = emptyList(), val websites: List<String> = emptyList(),
    val address: String = "", val social: List<String> = emptyList(), val other: String = "",
)

object OwnAi {
    /** Both editions (the Google Play edition only with Claude, see [claudeOnly]). */
    val available: Boolean get() = true

    /** Google Play edition: Claude only, model fixed, no model field. */
    val claudeOnly: Boolean get() = BuildConfig.STORE_EDITION
    const val GITEX_MODEL = "claude-haiku-5-5"

    /** The default country for local phone numbers (Settings → Country). */
    fun region(context: Context): String =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("phoneRegion", null)
            ?: java.util.Locale.getDefault().country.ifBlank { "US" }

    // ---------- key storage: encrypted with a Keystore key, in a file that is never backed up ----------

    private const val ALIAS = "maxility_own_ai_key"
    private fun file(context: Context) = File(context.noBackupFilesDir, "own_ai.bin")

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return gen.generateKey()
    }

    fun save(context: Context, config: OwnAiConfig) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secretKey()) }
        val sealed = cipher.doFinal(config.key.toByteArray())
        val json = JSONObject()
            .put("provider", config.provider.name).put("model", config.model).put("auto", config.auto).put("always", config.always)
            .put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(sealed, Base64.NO_WRAP))
        file(context).writeText(json.toString())
    }

    fun load(context: Context): OwnAiConfig? {
        if (!available) return null
        return runCatching {
            val json = JSONObject(file(context).readText())
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, Base64.decode(json.getString("iv"), Base64.NO_WRAP)))
            val key = String(cipher.doFinal(Base64.decode(json.getString("data"), Base64.NO_WRAP)))
            if (claudeOnly) return@runCatching OwnAiConfig(OwnAiProvider.Claude, key, GITEX_MODEL, json.optBoolean("auto", true))
            val provider = OwnAiProvider.valueOf(json.getString("provider"))
            OwnAiConfig(provider, key, json.optString("model").ifBlank { provider.defaultModel }, json.optBoolean("auto", false), json.optBoolean("always", false))
        }.getOrNull()
    }

    /** Turns "read every card with AI" on or off, keeping the saved key. Personal edition only. */
    fun setAlways(context: Context, on: Boolean) {
        if (claudeOnly) return
        val config = load(context) ?: return
        save(context, config.copy(always = on))
    }

    fun remove(context: Context) {
        file(context).delete()
        runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS) }
    }

    // ---------- requests ----------

    private fun prompt(region: String) = """
        Read this business card (the first image is the front; a second image, if any, is the back).
        Return ONLY a JSON object, no other text, with these keys:
        {"name":"","title":"","company":"","group":"","phones":[{"label":"","number":""}],"emails":[],"websites":[],"address":"","social":[],"other":""}
        Rules: copy text exactly as printed, fixing only obvious reading errors. "group" is a parent company
        or group the company belongs to ("Division of …", "Member of …"). Phone labels: Mobile, Office, Direct,
        Fax, WhatsApp, Phone, Toll-free or Home. Write phone numbers with the + country code when it is printed
        or certain; otherwise as printed (the user's default country is $region). Drop a "(0)" after the
        country code. When a field is printed in two languages, use the Latin-script version and put the
        other version in "other". Leave a field empty if it is not on the card; never invent anything.
    """.trimIndent()

    /** A photo, shrunk to at most 1600 px and re-encoded, as base64 JPEG. */
    private fun photo(path: String): String? {
        if (path.isBlank() || !File(path).exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1600) sample *= 2
        val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val scale = 1600f / maxOf(bmp.width, bmp.height)
        val sized = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
        val out = ByteArrayOutputStream()
        sized.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun post(url: String, headers: Map<String, String>, body: JSONObject): JSONObject {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 20_000
            conn.readTimeout = 90_000
            conn.doOutput = true
            conn.setRequestProperty("content-type", "application/json")
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(text).getJSONObject("error").optString("message") }.getOrNull()
                throw OwnAiException(code, msg?.takeIf { it.isNotBlank() } ?: "HTTP $code")
            }
            return JSONObject(text)
        } finally { conn.disconnect() }
    }

    /** Sends the request and returns the model's text answer. */
    private fun ask(config: OwnAiConfig, text: String, images: List<String>, maxTokens: Int): String = when (config.provider) {
        OwnAiProvider.Gemini -> {
            val parts = JSONArray()
            images.forEach { parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", it))) }
            parts.put(JSONObject().put("text", text))
            val body = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
                .put("generationConfig", JSONObject().put("maxOutputTokens", maxTokens).put("responseMimeType", "application/json"))
            val r = post("https://generativelanguage.googleapis.com/v1beta/models/${config.model}:generateContent", mapOf("x-goog-api-key" to config.key), body)
            val p = r.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
            (0 until p.length()).joinToString("") { p.getJSONObject(it).optString("text") }
        }
        OwnAiProvider.OpenAI -> {
            val content = JSONArray().put(JSONObject().put("type", "text").put("text", text))
            images.forEach { content.put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$it"))) }
            val body = JSONObject().put("model", config.model).put("max_tokens", maxTokens)
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
            if (images.isNotEmpty()) body.put("response_format", JSONObject().put("type", "json_object"))
            val r = post("https://api.openai.com/v1/chat/completions", mapOf("authorization" to "Bearer ${config.key}"), body)
            r.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content")
        }
        OwnAiProvider.Claude -> {
            val content = JSONArray()
            images.forEach {
                content.put(JSONObject().put("type", "image").put("source", JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", it)))
            }
            content.put(JSONObject().put("type", "text").put("text", text))
            val body = JSONObject().put("model", config.model).put("max_tokens", maxTokens)
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
            if (config.model.startsWith("claude-haiku-5")) body.put("thinking", JSONObject().put("type", "disabled"))
            if (config.model.startsWith("claude-opus-5") || config.model.startsWith("claude-sonnet-5") || config.model.startsWith("claude-haiku-5")) {
                // Reading a card is simple: low effort keeps it quick and cheap.
                body.put("output_config", JSONObject().put("effort", "low"))
            }
            val r = post(
                "https://api.anthropic.com/v1/messages",
                mapOf("x-api-key" to config.key, "anthropic-version" to "2023-06-01"),
                body,
            )
            if (r.optString("stop_reason") == "refusal") throw OwnAiException(200, "The model declined to read this card.")
            val blocks = r.getJSONArray("content")
            (0 until blocks.length()).map { blocks.getJSONObject(it) }.filter { it.optString("type") == "text" }.joinToString("") { it.optString("text") }
        }
    }

    /** "Test key": a tiny request; throws [OwnAiException] with the provider's message if the key doesn't work. */
    suspend fun test(config: OwnAiConfig) = withContext(Dispatchers.IO) { ask(config, "Reply with the word OK.", emptyList(), 2000) }

    /** Reads the card's front (and back) photo. */
    suspend fun readCard(config: OwnAiConfig, card: CardEntity, region: String): AiCardFields = withContext(Dispatchers.IO) {
        val images = listOfNotNull(photo(card.imagePath), photo(card.backImagePath))
        if (images.isEmpty()) throw OwnAiException(0, "This card has no photo.")
        parse(ask(config, prompt(region), images, 4000))
    }

    /**
     * The Gitex build's automatic reading: one photo (the side being scanned), the same instructions as the
     * server's readCard (server/functions/src/cardread.ts CARD_PROMPT), fields in the scanner's format.
     */
    suspend fun readPhoto(config: OwnAiConfig, bitmap: Bitmap): com.maxility.cards.scan.ParsedCard = withContext(Dispatchers.IO) {
        val scale = minOf(1f, 1568f / maxOf(bitmap.width, bitmap.height))
        val b = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true) else bitmap
        val out = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.JPEG, 85, out)
        val answer = ask(config, CARD_PROMPT + JSON_SHAPE, listOf(Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)), 2048)
        val f = parse(answer)
        com.maxility.cards.scan.ParsedCard(
            name = f.name, title = f.title, company = f.company, phones = f.phones, emails = f.emails, websites = f.websites,
            address = f.address, social = f.social, otherInfo = f.other, group = f.group,
        )
    }

    /** Copy of the server's CARD_PROMPT (cardread.ts): keep the two the same. */
    private const val CARD_PROMPT = """This is a photo of a business card. Read it and fill in the fields exactly as printed.
- name: the person's full name (not the company, not a slogan). title: their job title.
- company: the company name; if it only appears in a logo, use the spelling from the email domain or website.
- phones: every phone number with its country code if printed; label from its printed label or icon (Mobile, WhatsApp, Office, Direct, Fax, Home, Toll-free; Phone when unknown).
- emails, websites: every one, without "mailto:" or labels. social: profile links or @handles, with the platform if known (e.g. "instagram.com/name").
- address: the full postal address on one line. services: what the company does, if listed.
- otherInfo: any remaining text that doesn't fit a field (not the fields above repeated).
Use an empty string or empty list when a field isn't on the card. Don't guess or invent anything."""

    /** The server gets this shape from structured output; here it is asked for in words. */
    private const val JSON_SHAPE = """
Answer with ONLY this JSON object, no other text:
{"name":"","title":"","company":"","phones":[{"label":"","number":""}],"emails":[],"websites":[],"address":"","social":[],"services":"","otherInfo":""}"""

    internal fun parse(answer: String): AiCardFields {
        val start = answer.indexOf('{'); val end = answer.lastIndexOf('}')
        if (start < 0 || end <= start) throw OwnAiException(0, "The AI answer could not be read.")
        val j = JSONObject(answer.substring(start, end + 1))
        fun s(k: String) = j.optString(k).trim().takeUnless { it == "null" }.orEmpty()
        fun list(k: String) = j.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it).trim() }.filter { it.isNotEmpty() && it != "null" } }.orEmpty()
        val phones = j.optJSONArray("phones")?.let { a ->
            (0 until a.length()).mapNotNull { i ->
                when (val p = a.opt(i)) {
                    is JSONObject -> p.optString("number").trim().takeIf { it.isNotEmpty() }?.let { Phone(p.optString("label").trim().ifEmpty { "Phone" }, it) }
                    is String -> p.trim().takeIf { it.isNotEmpty() }?.let { Phone("Phone", it) }
                    else -> null
                }
            }
        }.orEmpty()
        return AiCardFields(s("name"), s("title"), s("company"), s("group"), phones, list("emails"), list("websites"), s("address"), list("social"),
            s("other").ifEmpty { s("otherInfo") })
    }

    /** The card with the AI's fields; anything the AI left empty keeps what the card had. */
    fun apply(card: CardEntity, f: AiCardFields): CardEntity = card.copy(
        name = f.name.ifEmpty { card.name },
        title = f.title.ifEmpty { card.title },
        company = f.company.ifEmpty { card.company },
        companyGroup = f.group.ifEmpty { card.companyGroup },
        phones = f.phones.ifEmpty { card.phones },
        emails = f.emails.ifEmpty { card.emails },
        websites = f.websites.ifEmpty { card.websites },
        address = f.address.ifEmpty { card.address },
        social = (card.social + f.social).distinct(),
        otherInfo = if (f.other.isEmpty() || card.otherInfo.contains(f.other)) card.otherInfo else listOf(card.otherInfo, f.other).filter { it.isNotBlank() }.joinToString("\n"),
    )

    /** A scan "looks poor" when few fields came out: then the AI can read it automatically, if turned on. */
    fun looksPoor(card: CardEntity, doubtful: Set<String>): Boolean {
        val filled = listOf(card.name, card.title, card.company).count { it.isNotBlank() } +
            (if (card.phones.isNotEmpty()) 1 else 0) + (if (card.emails.isNotEmpty()) 1 else 0) + (if (card.websites.isNotEmpty()) 1 else 0)
        return filled < 4 || doubtful.isNotEmpty() || (card.emails.isEmpty() && card.websites.isEmpty())
    }
}

class OwnAiException(val code: Int, message: String) : Exception(message)
