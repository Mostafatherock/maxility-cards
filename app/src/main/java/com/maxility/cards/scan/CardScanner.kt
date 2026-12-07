package com.maxility.cards.scan

import android.graphics.Bitmap
import android.graphics.Matrix
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.Phone
import com.maxility.cards.data.ranked
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * What was read from one side of a card. [languages]: languages found (language codes, e.g. "zh", "de");
 * [unreadable]: a good part of the text came out as characters the app's readers can't read (e.g. Korean
 * or Hindi when those readers aren't downloaded, or Arabic).
 */
class SideScan(
    val lines: List<OcrLine>, val barcodes: List<Barcode>, val text: String, val millis: Long,
    val languages: Set<String> = emptySet(), val unreadable: Boolean = false,
    /** The fields read by AI (server), null when this side was read on the phone only. */
    val ai: ParsedCard? = null,
    /** Gemini Nano's sorting of this side (on the phone), null on phones without it. */
    val nano: ParsedCard? = null,
)

data class ScanResult(
    val card: ParsedCard,
    val qrCodes: List<String>,
    val rawText: String,
    val millis: Long,
    /** Languages found on the card other than English (language codes). */
    val languages: Set<String> = emptySet(),
    /** Part of the card couldn't be read: suggest downloading its language in Settings. */
    val unreadable: Boolean = false,
    /** Very little was read (blurry, sideways, too far): suggest retaking. */
    val littleRead: Boolean = false,
    /** The front side's lines with their place on the photo, so the review step can zoom to a field. */
    val frontLines: List<OcrLine> = emptyList(),
    /** Who read the fields: "ai" (Claude key or server), "nano" (Gemini Nano) or "phone" (for Analytics). */
    val reader: String = "phone",
)

/**
 * On-device OCR + QR reading. The models ship inside the APK, so there is no network
 * round-trip: a typical card is read in well under a second.
 */
class CardScanner(
    /** Optional logo / phone-icon reader (bundled model); null reads cards exactly as before. */
    private val icons: IconDetector? = null,
    /** Default country (Settings), used to check that phone numbers are real. */
    private val region: () -> String? = { null },
    /** AI card reading (ai/CardAi.kt); returns null to keep the phone's reading. Runs alongside it. */
    private val ai: (suspend (Bitmap) -> ParsedCard?)? = null,
    /** Gemini Nano on the phone (NanoReader), used only on phones that have it. */
    private val nano: NanoReader? = null,
) {
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val barcodeScanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_QR_CODE, Barcode.FORMAT_DATA_MATRIX, Barcode.FORMAT_AZTEC, Barcode.FORMAT_PDF417,
            )
            .build()
    )

    /** Runs both models once on a tiny image so the first real scan doesn't pay the start-up cost. */
    suspend fun warmUp() {
        runCatching {
            val img = InputImage.fromBitmap(Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888), 0)
            textRecognizer.process(img).await()
            barcodeScanner.process(img).await()
        }
    }

    /** Chinese reader: created only when a card has Chinese writing on it (see [chineseLines]). */
    private val chineseRecognizer: TextRecognizer by lazy {
        TextRecognition.getClient(com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions.Builder().build())
    }

    /**
     * Reads one side of a card (text + QR codes in parallel). [extra]: more photos of the same side taken right
     * after [bitmap] (same orientation); what all the photos agree on is kept (see FrameVote).
     */
    suspend fun read(bitmap: Bitmap, rotationDegrees: Int, extra: List<Bitmap> = emptyList()): SideScan = coroutineScope {
        val start = System.currentTimeMillis()
        val image = InputImage.fromBitmap(bitmap, rotationDegrees)
        val aiJob = ai?.let { reader ->
            async {
                val upright = if (rotationDegrees == 0) bitmap else rotate(bitmap, rotationDegrees)
                runCatching { reader(upright) }.getOrNull()
            }
        }
        val barcodeJob = async { runCatching { barcodeScanner.process(image).await() }.getOrDefault(emptyList()) }
        // The Latin-letter reader (English, French, German, Spanish, Turkish, Malay ...) reads every card. The
        // Chinese reader only joins when the card really has Chinese writing (owner 7 Dec); on 5 Dec it ran on
        // every card and turned icons into made-up characters ("团").
        val latinText = textRecognizer.process(image).await()
        var lines = linesOf(latinText)
        var angle = 0f
        // A tilted card (more than 4°): straighten the photo by the text's angle and read again; keep it if
        // more is read. Line positions are mapped back to the photo as taken.
        val tilt = tiltOf(latinText)
        if (kotlin.math.abs(tilt) in 4f..30f) {
            val upright = if (rotationDegrees == 0) bitmap else rotate(bitmap, rotationDegrees)
            val straight = runCatching { rotateBy(upright, -tilt) }.getOrNull()
            if (straight != null) {
                val again = runCatching { linesOf(textRecognizer.process(InputImage.fromBitmap(straight.first, 0)).await()) }.getOrNull()
                if (again != null && sureChars(again) > sureChars(lines) * 1.05) { lines = again.map { mapBack(it, straight.second) }; angle = -tilt }
            }
        }
        // Little text read (pale, pressed or glossy card, or held sideways): try a contrast-boosted copy, then
        // the photo turned 90° / 270°, and keep whichever reads the most.
        if (lines.count { it.text.count(Char::isLetterOrDigit) >= 3 } < 4) {
            for (candidate in listOf(enhance(bitmap) to rotationDegrees, bitmap to (rotationDegrees + 90) % 360, bitmap to (rotationDegrees + 270) % 360)) {
                val alt = runCatching { linesOf(textRecognizer.process(InputImage.fromBitmap(candidate.first, candidate.second)).await()) }.getOrDefault(emptyList())
                if (alt.sumOf { it.text.length } > lines.sumOf { it.text.length } * 1.3) lines = alt
            }
        }
        // More photos of the same side: read them too and keep what they agree on.
        if (extra.isNotEmpty()) {
            val others = extra.map { b ->
                async {
                    runCatching {
                        val src = if (angle != 0f) rotateBy(b, angle) else null
                        val read = linesOf(textRecognizer.process(InputImage.fromBitmap(src?.first ?: b, rotationDegrees.takeIf { src == null } ?: 0)).await())
                        if (src != null) read.map { mapBack(it, src.second) } else read
                    }.getOrDefault(emptyList())
                }
            }.map { it.await() }
            lines = FrameVote.merge(lines, others)
        }
        // Chinese writing: the Latin reader leaves it as unsure lines. Read it with the Chinese reader and put
        // its lines (two or more characters) in place of those unsure lines.
        var chinese = false
        // Also when the Latin reader found only numbers, emails and websites: a card all in Chinese (the Latin
        // reader returns nothing for the Chinese lines). Arabic-only cards give no Chinese lines, so nothing changes.
        val onlyContacts = lines.isNotEmpty() && lines.none { l ->
            l.text.count(Char::isLetter) >= 4 && '@' !in l.text && !Regex("""[a-z0-9]\.[a-z]{2,}""").containsMatchIn(l.text.lowercase())
        }
        if (lines.count { it.unsure && it.text.count(Char::isLetter) >= 2 } >= 2 || HAN.containsMatchIn(latinText.text) || onlyContacts) {
            val cn = runCatching { chineseLines(image, lines) }.getOrDefault(emptyList())
            if (cn.isNotEmpty()) {
                chinese = true
                lines = (lines.filterNot { l -> l.unsure && cn.any { overlaps(it, l) } } + cn).sortedBy { if (it.top >= 0) it.top else Int.MAX_VALUE }
            }
        }
        // Logos next to handles / numbers (Instagram + "@name", WhatsApp + number) become labels the parser understands.
        icons?.let { d ->
            val upright = if (rotationDegrees == 0) bitmap else rotate(bitmap, rotationDegrees)
            lines = runCatching { d.label(lines, upright) }.getOrDefault(lines)
        }
        val unsure = lines.count { it.unsure && it.text.count(Char::isLetter) >= 2 }
        val languages = buildSet { if (chinese) add("zh") }
        // Order (owner 7 Dec): AI that read the photo (Claude key or server) → Gemini Nano → the phone's own reading.
        // Nano only runs when the AI gave nothing; at most 6 s.
        val aiFields = aiJob?.await()
        val sorted = if (aiFields != null) null else nano?.let { n ->
            val upright = if (rotationDegrees == 0) bitmap else rotate(bitmap, rotationDegrees)
            runCatching { n.read(upright, lines, timeoutMs = 6_000) }.getOrNull()
        }
        SideScan(
            lines, barcodeJob.await(), lines.joinToString("\n") { it.text }, System.currentTimeMillis() - start, languages,
            // Part of the card is writing the phone can't read offline (e.g. Arabic): at least 3 such lines and
            // a quarter of the card, so a logo or a script-font slogan alone doesn't count.
            unreadable = unsure >= 3 && unsure * 4 >= lines.size,
            ai = aiFields,
            nano = sorted,
        )
    }

    /**
     * Chinese lines on the card: only lines with two or more Chinese characters (a single character is an icon
     * read as one, e.g. "团" for LinkedIn), only where the Latin reader was unsure or read nothing, and only
     * when the card has at least four Chinese characters in all.
     */
    private suspend fun chineseLines(image: InputImage, latin: List<OcrLine>): List<OcrLine> {
        val text = chineseRecognizer.process(image).await()
        val found = text.textBlocks.flatMap { it.lines }.mapNotNull { l ->
            val han = HAN.findAll(l.text).count()
            if (han < 2) return@mapNotNull null
            val line = OcrLine(l.text.trim(), l.boundingBox?.height() ?: 0, l.boundingBox?.left ?: -1, l.boundingBox?.top ?: -1,
                conf = 1f, width = l.boundingBox?.width() ?: 0)
            if (latin.any { !it.unsure && overlaps(it, line) && it.text.count(Char::isLetterOrDigit) >= 3 }) null else line
        }
        return if (found.sumOf { l -> HAN.findAll(l.text).count() } >= 4) found else emptyList()
    }

    /** The text's tilt in degrees (median of the longer lines), 0 when too little was read. */
    private fun tiltOf(t: Text): Float {
        val angles = t.textBlocks.flatMap { it.lines }.filter { it.text.length >= 6 }
            .mapNotNull { runCatching { it.angle }.getOrNull() }.map { if (it > 180f) it - 360f else it }
        if (angles.size < 3) return 0f
        return angles.sorted()[angles.size / 2]
    }

    private fun sureChars(lines: List<OcrLine>) = lines.filter { !it.unsure }.sumOf { l -> l.text.count(Char::isLetterOrDigit) }

    /** [b] turned by [degrees] (any angle), with the matrix that maps the turned photo back to [b]. */
    private fun rotateBy(b: Bitmap, degrees: Float): Pair<Bitmap, Matrix> {
        val m = Matrix().apply { postRotate(degrees) }
        val out = Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
        // createBitmap moves the turned picture so it starts at (0, 0); undo that, then the turn.
        val corners = floatArrayOf(0f, 0f, b.width.toFloat(), 0f, 0f, b.height.toFloat(), b.width.toFloat(), b.height.toFloat())
        m.mapPoints(corners)
        val dx = minOf(corners[0], corners[2], corners[4], corners[6]); val dy = minOf(corners[1], corners[3], corners[5], corners[7])
        val back = Matrix().apply { postTranslate(dx, dy); postRotate(-degrees) }
        return out to back
    }

    /** A line read on a straightened photo, placed where it is on the photo as taken. */
    private fun mapBack(l: OcrLine, back: Matrix): OcrLine {
        if (l.left < 0 || l.top < 0) return l
        val p = floatArrayOf(l.left.toFloat(), l.top.toFloat())
        back.mapPoints(p)
        return l.copy(left = p[0].toInt().coerceAtLeast(0), top = p[1].toInt().coerceAtLeast(0))
    }

    suspend fun scan(bitmap: Bitmap, rotationDegrees: Int, customFields: List<String> = emptyList()): ScanResult =
        combine(listOf(read(bitmap, rotationDegrees)), customFields)

    /** Treats the front and back as one card: all text is parsed together, QR codes from both sides kept. */
    fun combine(sides: List<SideScan>, customFields: List<String> = emptyList()): ScanResult {
        var parsed = CardParser.parse(sides.flatMap { it.lines }, customFields, region())
        // Gemini Nano's sorting (front first, then anything only on the back).
        sides.mapNotNull { it.nano }.takeIf { it.isNotEmpty() }?.let { n ->
            val joined = n.drop(1).fold(n.first()) { a, b ->
                a.copy(name = a.name.ifBlank { b.name }, title = a.title.ifBlank { b.title }, company = a.company.ifBlank { b.company },
                    address = a.address.ifBlank { b.address }, phones = a.phones + b.phones, emails = a.emails + b.emails, websites = a.websites + b.websites)
            }
            parsed = NanoReader.merge(parsed, joined)
        }
        // AI read the front: its fields replace the phone's guesses (custom fields still come from the phone).
        sides.firstOrNull()?.ai?.let { front -> parsed = withAi(front, sides.drop(1).mapNotNull { it.ai }, parsed) }
        val qr = mutableListOf<String>()
        for (b in sides.flatMap { it.barcodes }) {
            when (b.valueType) {
                Barcode.TYPE_URL -> (b.url?.url ?: b.rawValue)?.let { qr += it }
                Barcode.TYPE_CONTACT_INFO -> {
                    // A digital business card: keep its link(s), and use its exact data to fill gaps.
                    val urls = b.contactInfo?.urls.orEmpty().filter { it.isNotBlank() }
                    if (urls.isNotEmpty()) qr += urls
                    else qr += "vCard: " + (b.contactInfo?.name?.formattedName ?: b.displayValue.orEmpty())
                    parsed = mergeContact(parsed, b.contactInfo)
                }
                else -> b.rawValue?.let { raw ->
                    // Plain-text QR codes often still contain a link.
                    qr += URL_IN_TEXT.find(raw)?.value ?: raw
                }
            }
        }
        val rawText = sides.map { it.text }.filter { it.isNotBlank() }.joinToString("\n\n--- Back ---\n\n")
        return ScanResult(
            parsed, qr.distinct(), rawText, sides.sumOf { it.millis },
            languages = sides.flatMap { it.languages }.toSet(), unreadable = sides.any { it.unreadable },
            littleRead = sides.isNotEmpty() && sides.none { it.ai != null } && sides.any { it.lines.isNotEmpty() || it.barcodes.isEmpty() } &&
                sides.sumOf { s -> s.lines.count { it.text.count(Char::isLetterOrDigit) >= 3 } } < 3 && sides.all { it.barcodes.isEmpty() },
            frontLines = sides.firstOrNull()?.lines.orEmpty(),
            reader = when { sides.firstOrNull()?.ai != null -> "ai"; sides.any { it.nano != null } -> "nano"; else -> "phone" },
        )
    }

    /** The AI's front-side fields, with anything only on the back added, keeping the phone's custom fields. */
    private fun withAi(front: ParsedCard, backs: List<ParsedCard>, phone: ParsedCard): ParsedCard {
        var c = front
        for (b in backs) {
            fun pick(a: String, x: String) = a.ifBlank { x }
            c = c.copy(
                name = pick(c.name, b.name), title = pick(c.title, b.title), company = pick(c.company, b.company),
                phones = (c.phones + b.phones).distinctBy { it.number.filter(Char::isDigit) },
                emails = (c.emails + b.emails).distinctBy { it.lowercase() },
                websites = (c.websites + b.websites).distinctBy { it.lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/') },
                social = (c.social + b.social).distinct(),
                address = pick(c.address, b.address), services = pick(c.services, b.services),
                otherInfo = listOf(c.otherInfo, b.otherInfo).filter { it.isNotBlank() }.joinToString("\n"),
            )
        }
        return c.copy(custom = phone.custom)
    }

    /** A vCard/MeCard QR code is exact data, so use it to fill anything the OCR missed. */
    private fun mergeContact(card: ParsedCard, info: Barcode.ContactInfo?): ParsedCard {
        if (info == null) return card
        val qrPhones = info.phones.mapNotNull { p ->
            p.number?.let {
                val label = when (p.type) {
                    Barcode.Phone.TYPE_MOBILE -> "Mobile"
                    Barcode.Phone.TYPE_WORK -> "Office"
                    Barcode.Phone.TYPE_FAX -> "Fax"
                    Barcode.Phone.TYPE_HOME -> "Home"
                    else -> "Phone"
                }
                Phone(label, it)
            }
        }
        val digits = { s: String -> s.filter(Char::isDigit).takeLast(9) }
        val phones = (card.phones + qrPhones.filter { q -> card.phones.none { digits(it.number) == digits(q.number) } })
            .ranked()
        return card.copy(
            name = card.name.ifEmpty { info.name?.formattedName.orEmpty() },
            title = card.title.ifEmpty { info.title.orEmpty() },
            company = card.company.ifEmpty { info.organization.orEmpty() },
            phones = phones,
            emails = (card.emails + info.emails.mapNotNull { it.address?.lowercase() }).distinct(),
            websites = (card.websites + info.urls.orEmpty()).distinct(),
            address = card.address.ifEmpty { info.addresses.firstOrNull()?.addressLines?.joinToString(", ").orEmpty() },
        )
    }

    /**
     * The lines read, without the noise logos and pictures turn into: a line the reader is very unsure about with
     * no digit, "@" or "." in it (a side full of brand logos gives only such lines, so it adds nothing).
     */
    private fun linesOf(t: Text): List<OcrLine> = t.textBlocks.flatMap { b ->
        b.lines.filterNot { l ->
            val conf = runCatching { l.confidence }.getOrDefault(1f)
            conf in 0.01f..0.3f && l.text.none { it.isDigit() || it == '@' || it == '.' }
        }.map {
            OcrLine(it.text, it.boundingBox?.height() ?: 0, it.boundingBox?.left ?: -1, it.boundingBox?.top ?: -1,
                conf = runCatching { it.confidence }.getOrDefault(1f).let { c -> if (c <= 0f) 1f else c }, width = it.boundingBox?.width() ?: 0)
        }
    }.distinctBy { it.text }

    /** Grey-scale with stronger contrast, for pale or pressed print. */
    private fun enhance(b: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        val c = 1.8f; val t = (-0.4f * 255f)
        val gray = android.graphics.ColorMatrix().apply { setSaturation(0f) }
        val contrast = android.graphics.ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f))
        gray.postConcat(contrast)
        android.graphics.Canvas(out).drawBitmap(b, 0f, 0f, android.graphics.Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(gray) })
        return out
    }

    private fun rotate(b: Bitmap, deg: Int): Bitmap = Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(deg.toFloat()) }, true)

    /** Two lines are the same spot on the card when their boxes overlap vertically and horizontally. */
    private fun overlaps(a: OcrLine, b: OcrLine): Boolean {
        if (a.left < 0 || b.left < 0 || a.top < 0 || b.top < 0) return false
        val vertical = minOf(a.top + a.height, b.top + b.height) - maxOf(a.top, b.top)
        return vertical > minOf(a.height, b.height) / 2 && kotlin.math.abs(a.left - b.left) < maxOf(a.height, b.height) * 12
    }

    companion object {
        private val HAN = Regex("[\\u4E00-\\u9FFF\\u3400-\\u4DBF]")
        private val URL_IN_TEXT = Regex("""(?i)\b(https?://\S+|www\.\S+)""")

        /**
         * The upright part of the photo inside the on-screen card frame (plus a small margin), at full
         * resolution. The preview fills the screen and crops the photo's sides; the frame is 88% of the
         * visible width and card-shaped (1.75:1), centred. [screenAspect] is the screen's width / height.
         * Only this crop is read and saved, so text around the card is ignored and the photo is sharp.
         */
        fun cropToFrame(bitmap: Bitmap, rotationDegrees: Int, screenAspect: Float): Bitmap {
            val upright = if (rotationDegrees == 0) bitmap else Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(rotationDegrees.toFloat()) }, true,
            )
            val w = upright.width; val h = upright.height
            val visibleW = minOf(w.toFloat(), h * screenAspect)
            val cropW = (visibleW * 0.96f).toInt().coerceIn(1, w)
            // A little taller than the frame, for cards held slightly off-centre.
            val cropH = (visibleW * 0.88f / 1.75f * 1.18f).toInt().coerceIn(1, h)
            return Bitmap.createBitmap(upright, (w - cropW) / 2, (h - cropH) / 2, cropW, cropH)
        }

        /** A small copy for showing the photo that was just taken. */
        fun thumbnail(bitmap: Bitmap, maxSide: Int = 900): Bitmap {
            val scale = maxSide.toFloat() / maxOf(bitmap.width, bitmap.height)
            if (scale >= 1f) return bitmap
            return Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true)
        }

        /** Rotates upright and writes a JPEG copy of the card; returns the file path. */
        suspend fun saveImage(dir: File, bitmap: Bitmap, rotationDegrees: Int, suffix: String = ""): String = withContext(Dispatchers.IO) {
            dir.mkdirs()
            val upright = if (rotationDegrees == 0) bitmap else Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(rotationDegrees.toFloat()) }, true,
            )
            val file = File(dir, "card_${System.currentTimeMillis()}$suffix.jpg")
            FileOutputStream(file).use { upright.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            file.absolutePath
        }
    }
}
