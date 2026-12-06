package com.maxility.cards.scan

/**
 * Several photos of the same card, read one after another, agree on the real text; the stray letters the
 * small icons turn into ("M karim@…", "Q www…", "团") change from shot to shot, so they drop out.
 *
 * [merge] keeps the main shot's lines, each corrected by what the other shots read for the same line:
 * - a word at the start or end of a line that no other shot has there is dropped (an icon letter);
 * - when two shots read a line the same way and the main shot differs, the two win;
 * - a short line seen only in the main shot (no digit, "@" or ".") is dropped as noise;
 * - a line the main shot missed but every other shot read is added.
 */
object FrameVote {

    fun merge(main: List<OcrLine>, others: List<List<OcrLine>>): List<OcrLine> {
        val frames = others.filter { it.isNotEmpty() }
        if (frames.isEmpty()) return main
        val used = frames.map { BooleanArray(it.size) }
        val out = mutableListOf<OcrLine>()
        for (line in main) {
            val matches = frames.mapIndexedNotNull { f, frame ->
                val best = frame.indices.filter { !used[f][it] }.maxByOrNull { similarity(line.text, frame[it].text) }
                if (best != null && similarity(line.text, frame[best].text) >= MATCH) { used[f][best] = true; frame[best] } else null
            }
            if (matches.isEmpty()) {
                if (keepAlone(line)) out += line
                continue
            }
            out += line.copy(text = agreed(line.text, matches.map { it.text }))
        }
        // Lines every other shot read (at least two of them) that the main shot missed.
        if (frames.size >= 2) {
            val first = frames[0]
            for (i in first.indices) {
                if (used[0][i]) continue
                val line = first[i]
                val elsewhere = frames.drop(1).mapIndexedNotNull { k, frame ->
                    val f = k + 1
                    frame.indices.firstOrNull { !used[f][it] && similarity(line.text, frame[it].text) >= MATCH }?.also { used[f][it] = true }
                }
                if (elsewhere.size == frames.size - 1 && line.text.count(Char::isLetterOrDigit) >= 4) out += line
            }
        }
        return out.distinctBy { it.text }
    }

    private const val MATCH = 0.6

    /** A line only the main shot read: kept when it carries a number, email or website, or is long and sure. */
    private fun keepAlone(line: OcrLine): Boolean {
        val t = line.text
        if (t.any { it.isDigit() } || t.contains('@') || t.contains('.')) return true
        return t.count(Char::isLetterOrDigit) >= 6 && line.conf >= 0.7f
    }

    /** The main shot's text, with icon letters at the ends removed and a reading two shots share preferred. */
    internal fun agreed(main: String, others: List<String>): String {
        // Two other shots read it the same way, and differently from the main shot: they win.
        val counts = others.groupingBy { it.trim() }.eachCount()
        counts.entries.firstOrNull { it.value >= 2 && it.key != main.trim() }?.let { return it.key }
        var tokens = main.trim().split(Regex("""\s+""")).toMutableList()
        val otherTokens = others.map { o -> o.trim().split(Regex("""\s+""")).map(::key) }
        fun stray(token: String, position: (List<String>) -> String?): Boolean {
            if (token.count(Char::isLetterOrDigit) > 2) return false
            val k = key(token)
            return otherTokens.none { position(it) == k }
        }
        while (tokens.size > 1 && stray(tokens.first()) { it.firstOrNull() }) tokens.removeAt(0)
        while (tokens.size > 1 && stray(tokens.last()) { it.lastOrNull() }) tokens.removeAt(tokens.size - 1)
        return tokens.joinToString(" ")
    }

    private fun key(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** 1 = same text, 0 = nothing alike (letters and digits only, case ignored). */
    internal fun similarity(a: String, b: String): Double {
        val x = key(a); val y = key(b)
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        // An icon letter in front of one of them ("mkarim@…" vs "karim@…") still counts as the same line.
        if (x.length >= 6 && y.length >= 6 && (x.endsWith(y) || y.endsWith(x) || x.startsWith(y) || y.startsWith(x))) return 0.95
        return 1.0 - distance(x, y).toDouble() / maxOf(x.length, y.length)
    }

    private fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }
}
