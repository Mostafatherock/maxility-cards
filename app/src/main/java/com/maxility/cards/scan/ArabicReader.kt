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
            val lines = mutableListOf<OcrLine>()
            it.begin()
            do {
                val text = it.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)?.trim().orEmpty()
                if (text.isNotEmpty() && ARABIC.containsMatchIn(text) && it.confidence(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE) > 40f) {
                    val r = it.getBoundingRect(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                    lines += OcrLine(text, r.height(), r.left, r.top)
                }
            } while (it.next(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE))
            it.delete()
            a.clear()
            lines
        }.getOrDefault(emptyList())
    }

    companion object {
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
