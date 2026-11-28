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
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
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
 * Writing systems that need their own reader. Chinese and Japanese are bundled in the app and always
 * read; Korean and Hindi are downloaded on demand by Google Play services when switched on in Settings.
 */
enum class CardScript(val bundled: Boolean) {
    Chinese(true), Japanese(true), Korean(false), Devanagari(false);

    fun client(): TextRecognizer = when (this) {
        Chinese -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        Japanese -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        Korean -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        Devanagari -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }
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
)

/**
 * On-device OCR + QR reading. The models ship inside the APK, so there is no network
 * round-trip: a typical card is read in well under a second.
 */
class CardScanner(
    /** Extra writing systems switched on in Settings (Chinese, Japanese, …). */
    private val extraScripts: () -> Set<CardScript> = { emptySet() },
    /** Optional logo / phone-icon reader (bundled model); null reads cards exactly as before. */
    private val icons: IconDetector? = null,
) {
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val extraRecognizers = mutableMapOf<CardScript, TextRecognizer>()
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
        // Korean / Hindi readers (switched on in Settings) also read Latin text, so they replace the Latin reader.
        val scripts = extraScripts().filterNot { it.bundled }
        var texts: List<Text>
        if (scripts.isNotEmpty()) {
            val results = scripts.map { script -> async { runCatching { recognizerFor(script).process(image).await() }.getOrNull() } }
            texts = results.mapNotNull { it.await() }
            if (texts.isEmpty()) texts = listOf(textRecognizer.process(image).await()) // model not downloaded yet
        } else {
            // Latin, Chinese and Japanese readers run side by side; the Latin result is kept unless the card
            // actually has Chinese or Japanese writing (kana -> Japanese, Han characters only -> Chinese).
            val latin = async { textRecognizer.process(image).await() }
            val zh = async { runCatching { recognizerFor(CardScript.Chinese).process(image).await() }.getOrNull() }
            val ja = async { runCatching { recognizerFor(CardScript.Japanese).process(image).await() }.getOrNull() }
            val jaText = ja.await(); val zhText = zh.await()
            texts = listOf(
                when {
                    jaText != null && KANA.containsMatchIn(jaText.text) -> jaText
                    zhText != null && HAN.containsMatchIn(zhText.text) -> zhText
                    jaText != null && HAN.containsMatchIn(jaText.text) -> jaText
                    else -> latin.await()
                }
            )
        }
        val (languages, unreadable) = languagesOf(texts, scripts.isNotEmpty())
        var lines = texts.flatMap { t ->
            t.textBlocks.flatMap { b -> b.lines.map { OcrLine(it.text, it.boundingBox?.height() ?: 0, it.boundingBox?.left ?: -1, it.boundingBox?.top ?: -1) } }
        }.distinctBy { it.text }
        // Logos next to handles / numbers (Instagram + "@name", WhatsApp + number) become labels the parser understands.
        icons?.let { d ->
            val upright = if (rotationDegrees == 0) bitmap else Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(rotationDegrees.toFloat()) }, true,
            )
            lines = runCatching { d.label(lines, upright) }.getOrDefault(lines)
        }
        SideScan(lines, barcodeJob.await(), texts.joinToString("\n") { it.text }, System.currentTimeMillis() - start, languages, unreadable)
    }

    suspend fun scan(bitmap: Bitmap, rotationDegrees: Int, customFields: List<String> = emptyList()): ScanResult =
        combine(listOf(read(bitmap, rotationDegrees)), customFields)

    /** Treats the front and back as one card: all text is parsed together, QR codes from both sides kept. */
    fun combine(sides: List<SideScan>, customFields: List<String> = emptyList()): ScanResult {
        var parsed = CardParser.parse(sides.flatMap { it.lines }, customFields)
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

    private fun recognizerFor(script: CardScript): TextRecognizer = extraRecognizers.getOrPut(script) { script.client() }

    companion object {
        private val HANGUL = Regex("[\\uAC00-\\uD7AF\\u1100-\\u11FF]")
        private val DEVANAGARI = Regex("[\\u0900-\\u097F]")
        private val KANA = Regex("[\\u3040-\\u30FF]")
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
     * about (low confidence, no language) are what Korean, Hindi or Arabic writing turns into without its reader.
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
        val unreadable = !extraReaders && found.none { it in setOf("ja", "zh") } && lines.size >= 3 && unsure >= 2 && unsure * 4 >= lines.size
        return found to unreadable
    }
}
