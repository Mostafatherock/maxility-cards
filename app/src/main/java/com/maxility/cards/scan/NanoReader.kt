package com.maxility.cards.scan

import android.graphics.Bitmap
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.maxility.cards.data.Phone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * Gemini Nano, the small AI built into some newer phones (ML Kit GenAI Prompt API, through Android AICore). It
 * runs on the phone itself: offline, free, nothing leaves the phone, no server and no App Check (owner 7 Dec).
 *
 * Used without asking the user when the phone has it; phones without it skip it silently. It only *sorts* what
 * the card says into fields: every value it gives must be found in the text the phone's reader saw, or it is
 * dropped (see [verified]), so it can't invent a name or a number.
 */
class NanoReader {

    enum class Status { Checking, Ready, Downloading, Downloadable, NotOnPhone }

    private val _status = MutableStateFlow(Status.Checking)
    /** For Settings → Information ("On-device AI: …"). */
    val status: StateFlow<Status> = _status

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val model: GenerativeModel? by lazy { runCatching { Generation.getClient() }.getOrNull() }
    /** Image input failed once on this phone (an older Gemini Nano reads text only): send the text from then on. */
    @Volatile private var textOnly = false

    /** Checks the phone and, when the model can be downloaded, starts the download (no question to the user). */
    fun start() {
        scope.launch {
            val m = model ?: run { _status.value = Status.NotOnPhone; return@launch }
            when (runCatching { m.checkStatus() }.getOrDefault(FeatureStatus.UNAVAILABLE)) {
                FeatureStatus.AVAILABLE -> { _status.value = Status.Ready; runCatching { m.warmup() } }
                FeatureStatus.DOWNLOADING -> { _status.value = Status.Downloading; download(m) }
                FeatureStatus.DOWNLOADABLE -> { _status.value = Status.Downloadable; download(m) }
                else -> _status.value = Status.NotOnPhone
            }
        }
    }

    private suspend fun download(m: GenerativeModel) {
        runCatching {
            m.download().collect { s ->
                when (s) {
                    is DownloadStatus.DownloadStarted, is DownloadStatus.DownloadProgress -> _status.value = Status.Downloading
                    is DownloadStatus.DownloadCompleted -> _status.value = Status.Ready
                    is DownloadStatus.DownloadFailed -> _status.value = Status.Downloadable
                    else -> {}
                }
            }
        }
    }

    /**
     * The card's fields from the photo and the text the phone's reader saw, or null when Gemini Nano isn't ready,
     * is busy (it allows only so many requests) or takes longer than [timeoutMs].
     */
    suspend fun read(photo: Bitmap, lines: List<OcrLine>, timeoutMs: Long = 8_000): ParsedCard? {
        if (_status.value != Status.Ready) return null
        val m = model ?: return null
        val text = lines.filter { !it.unsure }.joinToString("\n") { it.text }
        if (text.isBlank()) return null
        val prompt = PROMPT + "\n\nText read from the card:\n" + text
        val answer = withTimeoutOrNull(timeoutMs) {
            runCatching {
                val request = if (textOnly) generateContentRequest(TextPart(prompt)) { temperature = 0f; maxOutputTokens = 600 }
                else generateContentRequest(ImagePart(small(photo)), TextPart(prompt)) { temperature = 0f; maxOutputTokens = 600 }
                m.generateContent(request).candidates.firstOrNull()?.text
            }.getOrElse {
                if (!textOnly) {
                    textOnly = true
                    runCatching { m.generateContent(generateContentRequest(TextPart(prompt)) { temperature = 0f; maxOutputTokens = 600 }).candidates.firstOrNull()?.text }.getOrNull()
                } else null
            }
        } ?: return null
        return parse(answer)?.let { verified(it, lines) }
    }

    private fun small(b: Bitmap): Bitmap {
        val scale = 1024f / maxOf(b.width, b.height)
        return if (scale >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * scale).toInt().coerceAtLeast(1), (b.height * scale).toInt().coerceAtLeast(1), true)
    }

    companion object {
        internal const val PROMPT = """You sort the text of a business card into fields. Answer with one JSON object only, no other text:
{"name":"","title":"","company":"","phones":[{"label":"Mobile|Office|Fax|WhatsApp|Phone","number":""}],"emails":[],"websites":[],"address":""}
Rules: copy values exactly as they appear in the text; never invent or complete anything; use "" or [] when a field is not there.
name is the person (not the company or a slogan); title is their job title; company is the company name; address is the postal address on one line."""

        /** The JSON object in the model's answer (it sometimes adds text or ``` around it). */
        internal fun parse(answer: String): ParsedCard? = runCatching {
            val start = answer.indexOf('{'); val end = answer.lastIndexOf('}')
            if (start < 0 || end <= start) return null
            val o = JSONObject(answer.substring(start, end + 1))
            fun s(k: String) = o.optString(k, "").trim().takeUnless { it.equals("null", true) }.orEmpty()
            fun list(k: String) = (o.optJSONArray(k) ?: JSONArray()).let { a -> (0 until a.length()).mapNotNull { a.optString(it)?.trim()?.takeIf(String::isNotEmpty) } }
            val phones = (o.optJSONArray("phones") ?: JSONArray()).let { a ->
                (0 until a.length()).mapNotNull { i ->
                    val p = a.optJSONObject(i)
                    val number = (p?.optString("number") ?: a.optString(i)).orEmpty().trim()
                    if (number.count(Char::isDigit) < 6) null
                    else Phone(p?.optString("label").orEmpty().trim().takeIf { it in LABELS } ?: "Phone", number)
                }
            }
            ParsedCard(name = s("name"), title = s("title"), company = s("company"), phones = phones,
                emails = list("emails"), websites = list("websites"), address = s("address"))
        }.getOrNull()

        private val LABELS = setOf("Mobile", "Office", "Fax", "WhatsApp", "Phone", "Direct", "Home")

        /**
         * Keeps only what the phone's reader also saw: a text value must appear in the card's text (letters and
         * digits compared, case ignored), a number's digits must appear in it. Anything else is dropped.
         */
        internal fun verified(c: ParsedCard, lines: List<OcrLine>): ParsedCard {
            val seen = lines.joinToString(" ") { it.text }
            val letters = seen.lowercase().filter { it.isLetterOrDigit() }
            val digits = seen.filter { it.isDigit() }
            fun ok(v: String): Boolean { val k = v.lowercase().filter { it.isLetterOrDigit() }; return k.length >= 2 && letters.contains(k) }
            fun text(v: String) = v.takeIf { ok(it) }.orEmpty()
            return ParsedCard(
                name = text(c.name), title = text(c.title), company = text(c.company),
                phones = c.phones.filter { p -> p.number.filter(Char::isDigit).takeLast(7).let { it.length >= 6 && digits.contains(it) } },
                emails = c.emails.filter(::ok), websites = c.websites.filter(::ok),
                // An address is often several lines joined: every part must be on the card.
                address = c.address.takeIf { a -> a.split(',').map { it.trim() }.filter { it.isNotEmpty() }.let { parts -> parts.isNotEmpty() && parts.all(::ok) } }.orEmpty(),
            )
        }

        /**
         * The phone's reading with Gemini Nano's sorting: Nano decides name, title, company and address when it
         * found them (it understands the layout better than the rules); numbers, emails and websites from both are
         * kept (the phone's checked ones first). The phone's other findings (social, services, custom fields,
         * sites, Other info) stay as they are.
         */
        fun merge(phone: ParsedCard, nano: ParsedCard): ParsedCard {
            fun pick(n: String, p: String) = n.ifBlank { p }
            val key = { s: String -> s.lowercase().filter { it.isLetterOrDigit() } }
            val moved = setOf(nano.name, nano.title, nano.company).map(key).filter { it.isNotEmpty() }
            // What the phone had put in name / title / company but Nano didn't use anywhere: kept in Other info,
            // so nothing on the card is lost.
            val replaced = listOf(phone.name, phone.title, phone.company).filter { it.isNotBlank() && key(it) !in moved && key(it) != key(nano.address) }
            return phone.copy(
                name = pick(nano.name, phone.name), title = pick(nano.title, phone.title),
                company = pick(nano.company, phone.company), address = pick(nano.address, phone.address),
                phones = (phone.phones + nano.phones).distinctBy { it.number.filter(Char::isDigit).takeLast(9) },
                emails = (phone.emails + nano.emails.map { it.lowercase() }).distinct(),
                websites = (phone.websites + nano.websites.map { it.lowercase() }).distinctBy { it.removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/') },
                // A line Nano used as name / title / company no longer shows up in Other info.
                otherInfo = (phone.otherInfo.lines().filter { l -> key(l).let { k -> k.isNotEmpty() && k !in moved } } + replaced)
                    .distinct().joinToString("\n"),
            )
        }
    }
}
