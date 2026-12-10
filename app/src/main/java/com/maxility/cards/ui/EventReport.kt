package com.maxility.cards.ui

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.maxility.cards.MaxilityApp
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.LeadStage
import com.maxility.cards.util.Exporters
import java.io.File

/** The numbers behind an event report: leads by stage and tag, hot leads first. */
data class EventSummary(
    val title: String,
    val cards: List<CardEntity>,
    val from: Long, val to: Long,
    val byStage: List<Pair<String, Int>>,
    val byTag: List<Pair<String, Int>>,
    /** Hot (or the first tag the user uses for hot leads) first, then by stage, then newest. */
    val ordered: List<CardEntity>,
) {
    companion object {
        fun of(title: String, cards: List<CardEntity>, hotTag: String, stageName: (String) -> String): EventSummary {
            val byStage = MaxilityApp.instance.labels.stages.map { s -> stageName(s.id) to cards.count { it.stage == s.id } }.filter { it.second > 0 } +
                listOfNotNull(cards.count { it.stage.isBlank() }.takeIf { it > 0 }?.let { "—" to it })
            val byTag = cards.flatMap { it.tags }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key to it.value }
            fun rank(c: CardEntity) = when {
                c.tags.any { it.equals(hotTag, true) } -> 0
                c.stage == LeadStage.Customer.name || c.stage == LeadStage.Prospect.name -> 1
                c.stage == LeadStage.Lead.name -> 2
                else -> 3
            }
            return EventSummary(
                title, cards, cards.minOfOrNull { it.createdAt } ?: 0, cards.maxOfOrNull { it.createdAt } ?: 0,
                byStage, byTag, cards.sortedWith(compareBy<CardEntity>({ rank(it) }, { -it.createdAt })),
            )
        }
    }
}

/** After-event report for a project (or the current list): totals, by stage and tag, hot leads first; share as PDF. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventReportScreen(title: String, cards: List<CardEntity>, onClose: () -> Unit) {
    val context = LocalContext.current
    val hot = stringResource(R.string.tag_hot)
    val labels = MaxilityApp.instance.labels
    val stageNames = labels.stages.associate { it.id to labels.stageName(it.id) }
    val s = remember(cards, stageNames) { EventSummary.of(title, cards, hot) { stageNames[it] ?: it } }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.event_report)) },
                    navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                )
            },
            bottomBar = {
                Button(
                    onClick = { shareReportPdf(context, s) }, enabled = cards.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(52.dp),
                ) { Icon(Icons.Filled.PictureAsPdf, null); Spacer(Modifier.padding(4.dp)); Text(stringResource(R.string.event_report_share)) }
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                if (cards.isNotEmpty()) Text(dateRange(context, s.from, s.to), color = MaterialTheme.colorScheme.onSurfaceVariant)
                SectionBox { Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.event_report_leads, cards.size), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                } }
                if (s.byStage.isNotEmpty()) SectionBox { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.col_stage), style = MaterialTheme.typography.titleSmall)
                    s.byStage.forEach { (n, c) -> Row { Text(n, Modifier.weight(1f)); Text("$c", fontWeight = FontWeight.Bold) } }
                } }
                if (s.byTag.isNotEmpty()) SectionBox { Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.col_tags), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.byTag.forEach { (t, c) -> SmallChip("$t · $c") }
                    }
                } }
                Text(stringResource(R.string.event_report_list), style = MaterialTheme.typography.titleSmall)
                SectionBox { Column {
                    s.ordered.take(50).forEachIndexed { i, c ->
                        if (i > 0) RowDivider()
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Text(c.name.ifBlank { c.company }, fontWeight = FontWeight.SemiBold)
                            Text(listOf(c.title, c.company).filter { it.isNotBlank() && it != c.name }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                            val tags = (listOfNotNull(stageNames[c.stage]) + c.tags).joinToString(" · ")
                            if (tags.isNotBlank()) Text(tags, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            c.memoText.lines().firstOrNull()?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                } }
            }
        }
    }
}

private fun dateRange(context: Context, from: Long, to: Long) =
    DateUtils.formatDateRange(context, from, to + 1, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)

/** Draws the report as an A4 PDF (text, so it stays sharp and searchable) and opens the share sheet. */
fun shareReportPdf(context: Context, s: EventSummary) {
    val doc = PdfDocument()
    val w = 595; val h = 842; val m = 44f
    var page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
    var c = page.canvas
    var y = m
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun newPageIfNeeded(need: Float) {
        if (y + need <= h - m) return
        doc.finishPage(page)
        page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, doc.pages.size + 1).create())
        c = page.canvas; y = m
    }
    fun line(text: String, size: Float, bold: Boolean = false, color: Int = 0xFF14161C.toInt(), gap: Float = 1.45f) {
        if (text.isBlank()) return
        p.textSize = size; p.color = color; p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        var t = text
        while (t.length > 3 && p.measureText(t) > w - 2 * m) t = t.dropLast(2) + "…"
        newPageIfNeeded(size * gap)
        y += size; c.drawText(t, m, y, p); y += size * (gap - 1f)
    }
    line(s.title, 22f, bold = true)
    if (s.cards.isNotEmpty()) line(dateRange(context, s.from, s.to), 11f, color = 0xFF5D6472.toInt())
    y += 8
    line(context.getString(R.string.event_report_leads, s.cards.size), 16f, bold = true)
    y += 6
    if (s.byStage.isNotEmpty()) {
        line(context.getString(R.string.col_stage), 12f, bold = true)
        s.byStage.forEach { (n, n2) -> line("$n: $n2", 11f) }
        y += 6
    }
    if (s.byTag.isNotEmpty()) {
        line(context.getString(R.string.col_tags), 12f, bold = true)
        line(s.byTag.joinToString("   ") { "${it.first}: ${it.second}" }, 11f)
        y += 6
    }
    line(context.getString(R.string.event_report_list), 12f, bold = true)
    y += 2
    for (card in s.ordered) {
        newPageIfNeeded(60f)
        line(card.name.ifBlank { card.company }, 11.5f, bold = true, gap = 1.3f)
        line(listOf(card.title, card.company).filter { it.isNotBlank() && it != card.name }.joinToString(" · "), 9.5f, gap = 1.3f)
        line(listOfNotNull(card.emails.firstOrNull(), card.phones.firstOrNull { it.number.isNotBlank() }?.number).joinToString("   "), 9.5f, color = 0xFF3C4250.toInt(), gap = 1.3f)
        line((listOfNotNull(card.stage.ifBlank { null }) + card.tags).joinToString(" · "), 9.5f, color = 0xFF0B6E4F.toInt(), gap = 1.3f)
        line(card.memoText.replace("\n", " ").take(160), 9.5f, color = 0xFF5D6472.toInt(), gap = 1.3f)
        y += 6
    }
    doc.finishPage(page)
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, s.title.replace(Regex("""[^\p{L}\p{N}]+"""), "_").trim('_').ifEmpty { "report" }.take(40) + "_report.pdf")
    file.outputStream().use { doc.writeTo(it) }
    doc.close()
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, Exporters.fileUri(context, file))
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.event_report) + ": " + s.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.event_report_share)))
}
