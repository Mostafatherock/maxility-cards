package com.maxility.cards.scan

import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Reads the made-up cards (tools/reader-test/make_cards.py) with the app's real reader (Google ML Kit + the
 * parser + the icon model) and reports, per card and field, what came out right: once with one photo, once with
 * three photos (FrameVote). The report goes to logcat (tag ReaderReport) and to the app's files folder; the
 * workflow "Reader accuracy" puts it on the run's summary page. Nothing is asserted: it measures.
 */
@RunWith(AndroidJUnit4::class)
class ReaderAccuracyTest {

    private val fields = listOf("name", "title", "company", "phones", "emails", "websites")

    @Test
    fun readMadeUpCards() = runBlocking {
        val instr = InstrumentationRegistry.getInstrumentation()
        val assets = instr.context.assets
        val target = instr.targetContext
        val specs = JSONArray(assets.open("cards/cards.json").bufferedReader().readText())
        val report = StringBuilder()
        val totals = mutableMapOf<String, IntArray>() // "1:name" -> [right, total]
        val rows = mutableListOf<String>()
        val raw = StringBuilder()
        for (i in 0 until specs.length()) {
            val spec = specs.getJSONObject(i)
            val id = spec.getString("id")
            val region = spec.getString("region")
            val scanner = CardScanner(icons = IconDetector.load(target), region = { region })
            val photos = "abc".map { v -> assets.open("cards/${id}_$v.jpg").use { BitmapFactory.decodeStream(it) } }
            val one = scanner.combine(listOf(scanner.read(photos[0], 0))).card
            val started = System.currentTimeMillis()
            val side = scanner.read(photos[0], 0, photos.drop(1))
            val three = scanner.combine(listOf(side)).card
            val ms = System.currentTimeMillis() - started
            val marks = mutableListOf<String>()
            for ((tag, card) in listOf("1" to one, "3" to three)) {
                for (f in fields) {
                    val ok = right(f, spec, card)
                    totals.getOrPut("$tag:$f") { IntArray(2) }.let { it[0] += if (ok) 1 else 0; it[1] += 1 }
                    if (tag == "3") marks += if (ok) "✅" else "❌ ${shown(f, card)}"
                }
            }
            if (marks.any { it.startsWith("❌") }) {
                raw.appendLine("**$id** read lines: " + side.lines.joinToString(" ¦ ") { "${it.text} (${"%.2f".format(it.conf)})" }.replace("|", "/"))
                raw.appendLine()
            }
            rows += "| $id | ${spec.getJSONArray("notes").join(", ").replace("\"", "")} | " + marks.joinToString(" | ") + " | ${ms} ms |"
        }
        report.appendLine("## Reader accuracy: ${specs.length()} made-up cards")
        report.appendLine()
        report.appendLine("| Field | 1 photo | 3 photos |")
        report.appendLine("|---|---|---|")
        var all1 = 0; var all3 = 0; var n = 0
        for (f in fields) {
            val a = totals.getValue("1:$f"); val b = totals.getValue("3:$f")
            all1 += a[0]; all3 += b[0]; n += a[1]
            report.appendLine("| $f | ${a[0]}/${a[1]} (${a[0] * 100 / a[1]}%) | ${b[0]}/${b[1]} (${b[0] * 100 / b[1]}%) |")
        }
        report.appendLine("| **all fields** | **${all1 * 100 / n}%** | **${all3 * 100 / n}%** |")
        report.appendLine()
        report.appendLine("Per card (3 photos; ❌ shows what was read):")
        report.appendLine()
        report.appendLine("| Card | Conditions | " + fields.joinToString(" | ") + " | Time |")
        report.appendLine("|---|---|" + fields.joinToString("|") { "---" } + "|---|")
        rows.forEach { report.appendLine(it) }
        if (raw.isNotEmpty()) { report.appendLine(); report.appendLine("What the reader saw on the cards with a ❌ (sure-ness in brackets):"); report.appendLine(); report.append(raw) }
        File(target.filesDir, "reader-report.md").writeText(report.toString())
        report.lines().forEach { Log.i("ReaderReport", it) }
    }

    /** Accents are ignored ("A.Ş." = "A.S."): the Latin reader drops them, and the card is still found by its text. */
    private fun norm(s: String) = CardParser.plain(s).filter { it.isLetterOrDigit() }
    private fun list(o: JSONObject, k: String) = o.getJSONArray(k).let { a -> (0 until a.length()).map { a.getString(it) } }
    private fun site(s: String) = s.lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/')

    /** Right = the same text (case, spaces and punctuation ignored); for lists, exactly the expected items. */
    private fun right(f: String, spec: JSONObject, c: ParsedCard): Boolean = when (f) {
        "name" -> norm(c.name) == norm(spec.getString("name"))
        "title" -> norm(c.title) == norm(spec.getString("title"))
        "company" -> norm(c.company) == norm(spec.getString("company"))
        "phones" -> c.phones.map { it.number.filter(Char::isDigit).takeLast(9) }.toSet() == list(spec, "phones").map { it.filter(Char::isDigit).takeLast(9) }.toSet()
        "emails" -> c.emails.map { it.lowercase() }.toSet() == list(spec, "emails").map { it.lowercase() }.toSet()
        else -> c.websites.map(::site).toSet() == list(spec, "websites").map(::site).toSet()
    }

    private fun shown(f: String, c: ParsedCard): String = when (f) {
        "name" -> c.name; "title" -> c.title; "company" -> c.company
        "phones" -> c.phones.joinToString(", ") { it.number }
        "emails" -> c.emails.joinToString(", ")
        else -> c.websites.joinToString(", ")
    }.ifBlank { "(empty)" }.replace("|", "/").take(40)
}
