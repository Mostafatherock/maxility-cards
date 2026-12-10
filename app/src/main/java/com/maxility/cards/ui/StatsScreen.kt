package com.maxility.cards.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maxility.cards.MaxilityApp
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.CardRepository
import com.maxility.cards.data.LeadStage
import java.util.Calendar

/** One chart's selection: the title and the cards it stands for. */
private data class Selection(val title: String, val cards: List<CardEntity>)

/**
 * Dashboard: how many cards were scanned per day and per hour, the labels, the stages and the
 * cards with a memo. Tap a bar or a row to see those cards; tap a card to open it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(repo: CardRepository, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val cards by produceState<List<CardEntity>?>(initialValue = null) { value = repo.getAll() }
    var selection by remember { mutableStateOf<Selection?>(null) }
    val labels = MaxilityApp.instance.labels
    val noStage = stringResource(R.string.stats_no_stage)
    val withMemoText = stringResource(R.string.stats_with_memo)
    val noMemoText = stringResource(R.string.stats_no_memo)
    val withVoiceText = stringResource(R.string.stats_with_voice)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.stats_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        val all = cards
        if (all == null) return@Scaffold
        if (all.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.stats_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.stats_total, all.size), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.stats_tap_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            // ---- Cards scanned per day (last 30 days) ----
            val days = remember(all) { dayBuckets(all, 30) }
            ChartBox(stringResource(R.string.stats_per_day)) {
                BarChart(
                    values = days.map { it.second.size },
                    labels = days.map { it.first },
                    onTap = { i -> selection = Selection(days[i].first, days[i].second) },
                )
            }

            // ---- Cards scanned per hour of the day ----
            val hours = remember(all) { hourBuckets(all) }
            ChartBox(stringResource(R.string.stats_per_hour)) {
                BarChart(
                    values = hours.map { it.second.size },
                    labels = hours.mapIndexed { i, _ -> if (i % 3 == 0) "%02d".format(i) else "" },
                    onTap = { i -> selection = Selection("%02d:00".format(i), hours[i].second) },
                )
            }

            // ---- Cards by label (tags) ----
            val byLabel = remember(all) {
                val groups = LinkedHashMap<String, Pair<String, MutableList<CardEntity>>>()
                all.forEach { c -> c.tags.forEach { t -> groups.getOrPut(t.lowercase()) { t to mutableListOf() }.second.add(c) } }
                groups.values.map { (name, list) -> name to list.distinctBy { it.id } }.sortedByDescending { it.second.size }
            }
            ChartBox(stringResource(R.string.stats_by_label)) {
                if (byLabel.isEmpty()) Text(stringResource(R.string.stats_no_label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else HorizontalBars(
                    rows = byLabel.take(15).map { (name, list) -> name to list.size },
                    colours = byLabel.take(15).map { labels.tagColour(it.first).takeIf { c -> c != 0 }?.let { c -> Color(c) } ?: MaterialTheme.colorScheme.primary },
                    onTap = { i -> selection = Selection(byLabel[i].first, byLabel[i].second) },
                )
            }

            // ---- Cards by stage ----
            val byStage = remember(all, labels.stages) {
                val rows = labels.stages.map { s -> Triple(s.id, labels.stageName(s.id), all.filter { it.stage == s.id }) }
                val none = all.filter { it.stage.isEmpty() }
                (rows + Triple("", noStage, none))
            }
            ChartBox(stringResource(R.string.stats_by_stage)) {
                HorizontalBars(
                    rows = byStage.map { it.second to it.third.size },
                    colours = byStage.map { (id, _, _) ->
                        labels.stageColour(id).takeIf { it != 0 }?.let { Color(it) }
                            ?: LeadStage.of(id)?.let { stageColor(it) } ?: MaterialTheme.colorScheme.outline
                    },
                    onTap = { i -> selection = Selection(byStage[i].second, byStage[i].third) },
                )
            }

            // ---- Cards with a memo / voice note ----
            val withMemo = all.filter { it.memoText.isNotBlank() }
            val withVoice = all.filter { it.audioPath.isNotEmpty() }
            val noMemo = all.filter { it.memoText.isBlank() }
            ChartBox(stringResource(R.string.stats_memos)) {
                HorizontalBars(
                    rows = listOf(
                        withMemoText to withMemo.size,
                        noMemoText to noMemo.size,
                        withVoiceText to withVoice.size,
                    ),
                    colours = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.tertiary),
                    onTap = { i ->
                        selection = when (i) {
                            0 -> Selection(withMemoText, withMemo)
                            1 -> Selection(noMemoText, noMemo)
                            else -> Selection(withVoiceText, withVoice)
                        }
                    },
                )
            }
        }
    }

    selection?.let { sel ->
        ModalBottomSheet(onDismissRequest = { selection = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                Text(sel.title, style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.stats_count_cards, sel.cards.size), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LazyColumn {
                    items(sel.cards.sortedByDescending { it.createdAt }, key = { it.id }) { c ->
                        Column(Modifier.fillMaxWidth().clickable { selection = null; onOpen(c.id) }.padding(vertical = 10.dp)) {
                            Text(c.name.ifBlank { c.company.ifBlank { stringResource(R.string.unnamed_card) } },
                                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sub = listOf(c.company, c.title).filter { it.isNotBlank() }.joinToString(" · ")
                            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartBox(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

/** Vertical bars; a tap picks the bar under the finger. */
@Composable
private fun BarChart(values: List<Int>, labels: List<String>, onTap: (Int) -> Unit) {
    val bar = MaterialTheme.colorScheme.primary
    val text = MaterialTheme.colorScheme.onSurfaceVariant
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    Canvas(
        Modifier.fillMaxWidth().height(160.dp)
            .pointerInput(values) {
                detectTapGestures { p ->
                    val slot = size.width / values.size.coerceAtLeast(1)
                    val i = (p.x / slot).toInt().coerceIn(0, values.lastIndex.coerceAtLeast(0))
                    if (values.isNotEmpty()) onTap(i)
                }
            },
    ) {
        if (values.isEmpty()) return@Canvas
        val slot = size.width / values.size
        val labelH = 18.dp.toPx()
        val chartH = size.height - labelH
        values.forEachIndexed { i, v ->
            val h = if (v == 0) 0f else (v.toFloat() / max) * (chartH - 14.dp.toPx())
            val left = i * slot + slot * 0.18f
            val w = slot * 0.64f
            if (v > 0) drawRoundRect(bar, Offset(left, chartH - h), androidx.compose.ui.geometry.Size(w, h),
                androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
            if (v > 0) drawValue(measurer, v, left, chartH - h - 14.dp.toPx(), w, text)
            val l = labels.getOrElse(i) { "" }
            if (l.isNotEmpty()) drawLabel(measurer, l, i * slot, chartH + 2.dp.toPx(), slot, text)
        }
    }
}

/** One row per item: name, a bar and the count. Tap a row to see its cards. */
@Composable
private fun HorizontalBars(rows: List<Pair<String, Int>>, colours: List<Color>, onTap: (Int) -> Unit) {
    val max = (rows.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEachIndexed { i, (name, count) ->
            Row(
                Modifier.fillMaxWidth().clickable { onTap(i) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(110.dp))
                Box(Modifier.weight(1f).height(14.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val w = if (count == 0) 0f else size.width * count / max
                        drawRoundRect(colours.getOrElse(i) { Color.Gray }, Offset(0f, 0f),
                            androidx.compose.ui.geometry.Size(w.coerceAtLeast(if (count > 0) 4.dp.toPx() else 0f), size.height),
                            androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
                    }
                }
                Text("$count", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 10.dp).width(34.dp))
            }
        }
    }
}

private fun DrawScope.drawValue(m: androidx.compose.ui.text.TextMeasurer, v: Int, left: Float, top: Float, w: Float, color: Color) {
    val r = m.measure(v.toString(), androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = color))
    drawText(r, topLeft = Offset(left + (w - r.size.width) / 2, top.coerceAtLeast(0f)))
}

private fun DrawScope.drawLabel(m: androidx.compose.ui.text.TextMeasurer, s: String, left: Float, top: Float, slot: Float, color: Color) {
    val r = m.measure(s, androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = color))
    drawText(r, topLeft = Offset(left + (slot - r.size.width) / 2, top))
}

/** The last [days] days, oldest first; each with its label ("d/M") and the cards scanned that day. */
private fun dayBuckets(cards: List<CardEntity>, days: Int): List<Pair<String, List<CardEntity>>> {
    val start = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
    start.add(Calendar.DAY_OF_YEAR, -(days - 1))
    return (0 until days).map { d ->
        val from = start.clone() as Calendar
        from.add(Calendar.DAY_OF_YEAR, d)
        val to = from.clone() as Calendar
        to.add(Calendar.DAY_OF_YEAR, 1)
        val label = "${from.get(Calendar.DAY_OF_MONTH)}/${from.get(Calendar.MONTH) + 1}"
        label to cards.filter { it.createdAt >= from.timeInMillis && it.createdAt < to.timeInMillis }
    }
}

private fun hourBuckets(cards: List<CardEntity>): List<Pair<Int, List<CardEntity>>> {
    val cal = Calendar.getInstance()
    val byHour = cards.groupBy { c -> cal.apply { timeInMillis = c.createdAt }.get(Calendar.HOUR_OF_DAY) }
    return (0 until 24).map { h -> h to byHour[h].orEmpty() }
}
