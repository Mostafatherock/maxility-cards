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
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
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
 * Writing systems that need their own reader. Chinese is bundled and always read (with ML Kit);
 * Arabic (Tesseract, bundled model) is read when switched on in Settings → Card languages.
 */
enum class CardScript(val bundled: Boolean) {
    Chinese(true), Arabic(false);
}

/**
 * What was read from one side of a card. [languages]: languages found (language codes, e.g. "zh", "de");
 * [unreadable]: a good part of the text came out as characters the app's readers can't read (e.g. Korean
 * or Hindi when those readers aren't downloaded, or Arabic).
 */
class SideScan(
    val lines: List<OcrLine>, val barcodes: List<Barcode>, val text: String, val millis: Long,
    val languages: Set<String> = emptySet(), val unreadable: Boolean = false,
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
)

/**
 * On-device OCR + QR reading. The models ship inside the APK, so there is no network
 * round-trip: a typical card is read in well under a second.
 */
class CardScanner(
    /** Extra writing systems switched on in Settings (Arabic). */
    private val extraScripts: () -> Set<CardScript> = { emptySet() },
    /** Optional logo / phone-icon reader (bundled model); null reads cards exactly as before. */
    private val icons: IconDetector? = null,
    /** Arabic reader (Tesseract); null when it couldn't be set up. */
    private val arabic: () -> ArabicReader? = { null },
    /** Default country (Settings), used to check that phone numbers are real. */
    private val region: () -> String? = { null },
) {
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val chinese: TextRecognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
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

    /** Reads one side of a card (text + QR codes in parallel). */
    suspend fun read(bitmap: Bitmap, rotationDegrees: Int): SideScan = coroutineScope {
        val start = System.currentTimeMillis()
        val image = InputImage.fromBitmap(bitmap, rotationDegrees)
        val barcodeJob = async { runCatching { barcodeScanner.process(image).await() }.getOrDefault(emptyList()) }
        // Latin and Chinese readers run side by side; the Chinese result is kept when the card has Han characters.
        val latin = async { textRecognizer.process(image).await() }
        val zh = async { runCatching { chinese.process(image).await() }.getOrNull() }
        val arabicLines = async(kotlinx.coroutines.Dispatchers.Default) {
            if (CardScript.Arabic in extraScripts()) arabic()?.read(if (rotationDegrees == 0) bitmap else rotate(bitmap, rotationDegrees)).orEmpty() else emptyList()
        }
        val zhText = zh.await()
        val latinText = latin.await()
        // With Chinese on the card, the Chinese reader's lines are added to the Latin reader's (which is better at
        // Latin text), so a Chinese card never makes the English lines worse.
        val hasHan = zhText != null && HAN.containsMatchIn(zhText.text)
        val texts: List<Text> = listOfNotNull(latinText, zhText?.takeIf { hasHan })
        val ar = arabicLines.await()
        val (languages0, unreadable) = languagesOf(texts, CardScript.Arabic in extraScripts())
        val languages = if (ar.isNotEmpty()) languages0 + "ar" else languages0
        var lines = linesOf(latinText)
        if (hasHan) {
            val han = linesOf(zhText!!).filter { HAN.containsMatchIn(it.text) }
            lines = lines.filterNot { l -> han.any { h -> overlaps(h, l) } } + han
        }
        // Little text read (pale, pressed or glossy card, or held sideways): try a contrast-boosted copy, then
        // the photo turned 90° / 270°, and keep whichever reads the most.
        if (lines.count { it.text.count(Char::isLetterOrDigit) >= 3 } < 4) {
            for (candidate in listOf(enhance(bitmap) to rotationDegrees, bitmap to (rotationDegrees + 90) % 360, bitmap to (rotationDegrees + 270) % 360)) {
                val alt = runCatching { linesOf(textRecognizer.process(InputImage.fromBitmap(candidate.first, candidate.second)).await()) }.getOrDefault(emptyList())
                if (alt.sumOf { it.text.length } > lines.sumOf { it.text.length } * 1.3) lines = alt
            }
        }
        // Arabic lines replace whatever the Latin reader made of the same spot.
        if (ar.isNotEmpty()) lines = lines.filterNot { l -> ar.any { a -> overlaps(a, l) } } + ar
        // Logos next to handles / numbers (Instagram + "@name", WhatsApp + number) become labels the parser understands.
        icons?.let { d ->
            val upright = if (rotationDegrees == 0) bitmap else Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(rotationDegrees.toFloat()) }, true,
            )
            lines = runCatching { d.label(lines, upright) }.getOrDefault(lines)
        }
        SideScan(lines, barcodeJob.await(), (texts.map { it.text } + ar.map { it.text }).joinToString("\n"), System.currentTimeMillis() - start, languages, unreadable)
    }

    suspend fun scan(bitmap: Bitmap, rotationDegrees: Int, customFields: List<String> = emptyList()): ScanResult =
        combine(listOf(read(bitmap, rotationDegrees)), customFields)

    /** Treats the front and back as one card: all text is parsed together, QR codes from both sides kept. */
    fun combine(sides: List<SideScan>, customFields: List<String> = emptyList()): ScanResult {
        var parsed = CardParser.parse(sides.flatMap { it.lines }, customFields, region())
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
            littleRead = sides.isNotEmpty() && sides.any { it.lines.isNotEmpty() || it.barcodes.isEmpty() } &&
                sides.sumOf { s -> s.lines.count { it.text.count(Char::isLetterOrDigit) >= 3 } } < 3 && sides.all { it.barcodes.isEmpty() },
            frontLines = sides.firstOrNull()?.lines.orEmpty(),
        )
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
        }.map { OcrLine(it.text, it.boundingBox?.height() ?: 0, it.boundingBox?.left ?: -1, it.boundingBox?.top ?: -1) }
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
        private val HANGUL = Regex("[\\uAC00-\\uD7AF\\u1100-\\u11FF]")
        private val DEVANAGARI = Regex("[\\u0900-\\u097F]")
        private val KANA = Regex("[\\u3040-\\u30FF]")
        private val ARABIC = ArabicReader.ARABIC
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

    /**
     * Which languages the card is in, and whether part of it couldn't be read. Writing systems are seen in the
     * text itself; for Latin text ML Kit tags each line with its language. Lines the Latin reader is very unsure
     * about (low confidence, no language) are what Arabic (when it's off), Korean or Hindi writing turns into.
     */
    private fun languagesOf(texts: List<Text>, extraReaders: Boolean): Pair<Set<String>, Boolean> {
        val all = texts.joinToString("\n") { it.text }
        val found = linkedSetOf<String>()
        if (KANA.containsMatchIn(all)) found += "ja" else if (HAN.containsMatchIn(all)) found += "zh"
        if (HANGUL.containsMatchIn(all)) found += "ko"
        if (DEVANAGARI.containsMatchIn(all)) found += "hi"
        val lines = texts.flatMap { t -> t.textBlocks.flatMap { it.lines } }
        lines.map { it.recognizedLanguage }.filter { it.isNotBlank() && it != "und" && it != "en" && it.length <= 3 }
            .groupingBy { it }.eachCount().filter { it.value >= 2 }.keys.forEach { found += it }
        val unsure = lines.count { runCatching { it.confidence }.getOrDefault(1f) < 0.45f && it.text.count(Char::isLetter) >= 2 }
        val unreadable = !extraReaders && found.none { it in setOf("zh") } && lines.size >= 3 && unsure >= 2 && unsure * 4 >= lines.size
        return found to unreadable
    }
}
