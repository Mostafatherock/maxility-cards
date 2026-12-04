package com.maxility.cards.scan

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

/**
 * Reads Arabic text on cards, offline, with Tesseract 4 and its "fast" Arabic model (bundled, ~1.4 MB;
 * Google's ML Kit has no Arabic reader). Only lines that contain Arabic letters are returned: Latin text
 * on the same card is still read by ML Kit, which is better at it.
 */
class ArabicReader private constructor(private val dataDir: File) {
    private val lock = Any()
    private var api: TessBaseAPI? = null

    private fun ensure(): TessBaseAPI? {
        api?.let { return it }
        return runCatching {
            TessBaseAPI().also { a ->
                if (!a.init(dataDir.absolutePath, "ara", TessBaseAPI.OEM_LSTM_ONLY)) error("init failed")
                a.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            }
        }.getOrNull().also { api = it }
    }

    /** Arabic lines with their position, like ML Kit's lines. */
    fun read(bitmap: Bitmap): List<OcrLine> = synchronized(lock) {
        val a = ensure() ?: return emptyList()
        runCatching {
            a.setImage(bitmap)
            a.utF8Text // runs the recognition
            val it = a.resultIterator ?: return emptyList()
            val lines = mutableListOf<Pair<OcrLine, Float>>()
            it.begin()
            do {
                val text = it.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)?.trim().orEmpty()
                val conf = it.confidence(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                if (text.isNotEmpty() && ARABIC.containsMatchIn(text) && conf > 55f) {
                    val r = it.getBoundingRect(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                    lines += OcrLine(text, r.height(), r.left, r.top) to conf
                }
            } while (it.next(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE))
            it.delete()
            a.clear()
            realArabic(lines)
        }.getOrDefault(emptyList())
    }

    companion object {
        /**
         * Logos and pictures make Tesseract "see" Arabic letters. Arabic is kept only when the side really has Arabic
         * writing: at least one line has a common word, or the reading is very sure. Then each line must pass too.
         */
        internal fun realArabic(lines: List<Pair<OcrLine, Float>>): List<OcrLine> {
            if (lines.isEmpty()) return emptyList()
            val withWord = lines.filter { (l, _) -> hasCommonWord(l.text) }
            val sure = lines.filter { it.second >= 80f }
            if (withWord.isEmpty() && sure.size < 2) return emptyList()
            return lines.filter { (l, c) -> c >= 72f || hasCommonWord(l.text) }.map { it.first }
        }

        internal fun hasCommonWord(text: String): Boolean {
            val words = text.split(Regex("""[^\u0600-\u06FF\u0750-\u077F]+""")).map { normalize(it) }.filter { it.length >= 2 }
            return words.any { w -> w in COMMON || (w.startsWith("ال") && w.removePrefix("ال") in COMMON) || (w.startsWith("لل") && w.removePrefix("لل") in COMMON) }
        }

        /** Same letter whatever the hamza / final form, so "أحمد" and "احمد" match. */
        private fun normalize(w: String) = w.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه').replace("ـ", "")

        /** Words seen on most Arabic business cards (titles, company words, places, labels, common names). */
        private val COMMON: Set<String> = (
            "شركه مؤسسه مجموعه تجاره للتجاره التجاره ذ.م.م ذمم المحدوده محدوده مدير المدير مديره رئيس نائب مسؤول مهندس مستشار " +
            "مبيعات المبيعات تسويق التسويق مالي العام عام تنفيذي اداره الاداره قسم مكتب فرع فرعي المقر الرئيسي مصنع مستودع معرض " +
            "هاتف الهاتف جوال الجوال موبايل فاكس تلفون بريد البريد الالكتروني الموقع ص.ب ص ب صندوق شارع طريق برج مبني الطابق مكتب " +
            "دبي ابوظبي ابو ظبي الشارقه عجمان الفجيره العين الرياض جده الدمام الدوحه الكويت المنامه مسقط عمان القاهره بيروت " +
            "الامارات العربيه المتحده السعوديه المملكه قطر البحرين الكويت مصر الاردن لبنان المنطقه الحره المنطقه الصناعيه " +
            "للصناعه الصناعات للخدمات خدمات الخدمات للمقاولات مقاولات العقارات عقارات للاستشارات الاستثمار استثمار الدوليه دوليه " +
            "العالميه الخليج الشرق الاوسط الغذائيه المواد مواد للمواد اغذيه الاغذيه للنقل النقل اللوجستيه شحن الشحن " +
            "محمد احمد علي عبد عبدالله عبدالرحمن عبدالعزيز حسن حسين خالد عمر سعيد سالم ابراهيم يوسف مصطفي محمود فاطمه مريم نور " +
            "سارة ساره عائشه خليل راشد سلطان حمد ناصر فيصل طارق وليد هشام كريم سامي ماجد بن ابن ال"
            ).split(' ').filter { it.isNotBlank() }.map { normalize(it) }.toSet()

        val ARABIC = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\uFB50-\\uFDFF\\uFE70-\\uFEFF]")

        /** Copies the bundled model to app storage once (Tesseract reads it from a file). */
        fun create(context: Context): ArabicReader? = runCatching {
            val dir = File(context.filesDir, "tesseract")
            val data = File(dir, "tessdata/ara.traineddata")
            if (!data.exists() || data.length() == 0L) {
                data.parentFile?.mkdirs()
                context.assets.open("tessdata/ara.traineddata").use { input -> data.outputStream().use { input.copyTo(it) } }
            }
            ArabicReader(dir)
        }.getOrNull()
    }
}
