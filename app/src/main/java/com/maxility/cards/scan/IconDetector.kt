package com.maxility.cards.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * Recognises the small logo printed just left of a handle or number (Instagram + "@maxility",
 * WhatsApp + "+971…"), offline, with a ~100 KB model trained on Font Awesome icons
 * (tools/icon-model). The result is written into the line as a label ("instagram: maxility",
 * "WhatsApp: +971…"), which the card parser already understands. When unsure, nothing changes.
 */
class IconDetector private constructor(private val interpreter: Interpreter, private val labels: List<String>) {

    /** Adds platform / phone labels to lines that have a recognised icon on their left. */
    fun label(lines: List<OcrLine>, upright: Bitmap): List<OcrLine> = lines.map { line ->
        if (line.left < 0 || line.height <= 0) return@map line
        val text = line.text.trim()
        val handle = HANDLE_ONLY.matchEntire(text)
        val phone = PHONE_ONLY.containsMatchIn(text) && !LABEL_FIRST.containsMatchIn(text)
        if (handle == null && !phone) return@map line
        // Up to three icons in a row (one handle next to several logos is saved for each).
        val found = mutableListOf<String>()
        var right = line.left
        repeat(3) {
            val cls = classify(upright, right, line.top, line.height) ?: return@repeat
            found += cls
            right -= (line.height * 1.5f).toInt()
        }
        if (found.isEmpty()) return@map line
        if (handle != null) {
            val name = handle.groupValues[1]
            val social = found.filter { it in SOCIAL }.distinct()
            if (social.isEmpty()) line else line.copy(text = social.joinToString(" ") { "$it: $name" })
        } else {
            val label = when (found.first()) {
                "whatsapp" -> "WhatsApp"; "mobile" -> "Mobile"; "fax" -> "Fax"; "phone" -> "Tel"; else -> null
            }
            if (label == null) line else line.copy(text = "$label: $text")
        }
    }

    /** The square just left of x = [right], as tall as the line (with a margin); null when not sure. */
    private fun classify(img: Bitmap, right: Int, top: Int, height: Int): String? {
        val side = (height * 1.45f).toInt().coerceAtLeast(8)
        val cx = right - side / 2 - (height * 0.15f).toInt()
        val cy = top + height / 2
        val x0 = cx - side / 2; val y0 = cy - side / 2
        if (x0 < 0 || y0 < 0 || x0 + side > img.width || y0 + side > img.height) return null
        val crop = Bitmap.createScaledBitmap(Bitmap.createBitmap(img, x0, y0, side, side), SIZE, SIZE, true)
        val px = IntArray(SIZE * SIZE)
        crop.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        val gray = FloatArray(px.size) { i -> val c = px[i]; 0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c) }
        val input = ByteBuffer.allocateDirect(4 * SIZE * SIZE).order(ByteOrder.nativeOrder())
        normalize(gray).forEach { input.putFloat(it) }
        input.rewind()
        val out = Array(1) { FloatArray(labels.size) }
        interpreter.run(input, out)
        val p = out[0]
        val best = p.indices.maxBy { p[it] }
        return if (best != 0 && p[best] >= THRESHOLD) labels[best] else null
    }

    companion object {
        private const val SIZE = 48
        private const val THRESHOLD = 0.85f
        private val SOCIAL = setOf("facebook", "instagram", "linkedin", "x", "snapchat", "tiktok", "youtube", "telegram")
        /** A bare handle: "@maxility", "maxility", "/maxility". */
        private val HANDLE_ONLY = Regex("""^[@/]?([A-Za-z0-9_.]{2,40})$""")
        private val PHONE_ONLY = Regex("""^\+?[\d\s()./-]{7,}$""")
        private val LABEL_FIRST = Regex("""^\p{L}""")

        /** Same contrast stretch as training (2nd–98th percentile to 0..1), so colour and print don't matter. */
        fun normalize(g: FloatArray): FloatArray {
            val sorted = g.sortedArray()
            val lo = sorted[(sorted.size * 0.02).toInt()]
            val hi = sorted[(sorted.size * 0.98).toInt().coerceAtMost(sorted.size - 1)]
            val range = (hi - lo).coerceAtLeast(1f)
            return FloatArray(g.size) { ((g[it] - lo) / range).coerceIn(0f, 1f) }
        }

        /** Loads the bundled model; null if it's missing (then cards are read exactly as before). */
        fun load(context: Context): IconDetector? = runCatching {
            val fd = context.assets.openFd("icons.tflite")
            val model = FileInputStream(fd.fileDescriptor).channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            val labels = context.assets.open("icons_labels.txt").bufferedReader().readLines().filter { it.isNotBlank() }
            IconDetector(Interpreter(model, Interpreter.Options().setNumThreads(2)), labels)
        }.getOrNull()
    }
}
