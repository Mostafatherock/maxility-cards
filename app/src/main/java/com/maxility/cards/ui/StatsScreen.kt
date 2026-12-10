package com.maxility.cards.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maxility.cards.MaxilityApp
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.CardRepository
import java.util.Calendar
import kotlin.math.atan2
import kotlin.math.sqrt

/** One part of a chart: a day, an hour, a label, a stage or a memo group, and the cards it stands for. */
private data class Bucket(val title: String, val cards: List<CardEntity>, val colour: Color)

/**
 * Dashboard: score cards, cards per day (a line chart you scroll and tap), cards per hour (bars), labels
 * (donut), stages (bars) and memos (donut). Tap a point, bar, slice or row to select it, then "Show cards".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(repo: CardRepository, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val cards by produceState<List<CardEntity>?>(initialValue = null) { value = repo.getAll() }
    var sheet by remember { mutableStateOf<Bucket?>(null) }
    val labels = MaxilityApp.instance.labels
    val palette = listOf(
        MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.outline, Color(0xFF8E24AA), Color(0xFF00897B),
        Color(0xFFFB8C00), Color(0xFF6D4C41), Color(0xFF1E88E5),
    )
    val noStage = stringResource(R.string.stats_no_stage)
    val withMemo = stringResource(R.string.stats_with_memo)
    val noMemo = stringResource(R.string.stats_no_memo)
    val withVoice = stringResource(R.string.stats_with_voice)
    val noCardsDay = stringResource(R.string.stats_no_cards_day)
    val dayTitleFmt = stringResource(R.string.stats_day_title)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.stats_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        val all = cards ?: return@Scaffold
        if (all.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.stats_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }
        val now = System.currentTimeMillis()
        val dayStart = startOfDay(now)
        val weekStart = dayStart - 6L * 86_400_000L
        val days = remember(all) { dayBuckets(all, 30) }
        val hours = remember(all) { hourBuckets(all) }
        val byLabel = remember(all) {
            val groups = LinkedHashMap<String, Pair<String, MutableList<CardEntity>>>()
            all.forEach { c -> c.tags.forEach { t -> groups.getOrPut(t.lowercase()) { t to mutableListOf() }.second.add(c) } }
            groups.values.map { (name, list) -> name to list.distinctBy { it.id } }.sortedByDescending { it.second.size }
        }
        val byStage = remember(all, labels.stages) {
            labels.stages.map { s -> Triple(labels.stageName(s.id), all.filter { it.stage == s.id }, labels.stageColour(s.id)) } +
                Triple(noStage, all.filter { it.stage.isEmpty() }, 0)
        }
        val withMemoCards = all.filter { it.memoText.isNotBlank() }
        val noMemoCards = all.filter { it.memoText.isBlank() }
        val voiceCards = all.filter { it.audioPath.isNotEmpty() }

        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ---- Score cards ----
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ScoreCard(all.size.toString(), stringResource(R.string.stats_score_total), Modifier.weight(1f))
                ScoreCard(all.count { it.createdAt >= weekStart }.toString(), stringResource(R.string.stats_score_week), Modifier.weight(1f))
                ScoreCard(all.count { it.createdAt >= dayStart }.toString(), stringResource(R.string.stats_score_today), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val pct = if (all.isEmpty()) 0 else withMemoCards.size * 100 / all.size
                ScoreCard("$pct%", stringResource(R.string.stats_score_memo), Modifier.weight(1f))
                ScoreCard(all.count { it.favorite }.toString(), stringResource(R.string.stats_score_favourite), Modifier.weight(1f))
                ScoreCard(all.count { it.stage.isNotEmpty() }.toString(), stringResource(R.string.stats_score_staged), Modifier.weight(1f))
            }

            // ---- Per day: a line you scroll sideways; tap a point to select the day ----
            ChartBox(stringResource(R.string.stats_per_day), stringResource(R.string.stats_pick_hint)) { hint ->
                var picked by remember { mutableStateOf<Int?>(days.lastIndex) }
                LineChart(
                    values = days.map { it.second.size },
                    selected = picked,
                    onSelect = { picked = it },
                    labelAt = { i -> if (i % 5 == 0 || i == days.lastIndex) days[i].first else "" },
                )
                val i = picked
                if (i != null) {
                    val (label, list) = days[i]
                    val title = if (list.isEmpty()) "$label · $noCardsDay" else dayTitleFmt.format(label)
                    SelectionRow(Bucket(title, list, MaterialTheme.colorScheme.primary)) { sheet = it }
                }
            }

            // ---- Per hour of the day: bars; tap a bar ----
            ChartBox(stringResource(R.string.stats_per_hour), stringResource(R.string.stats_pick_hint)) { _ ->
                var picked by remember { mutableStateOf<Int?>(null) }
                BarChart(
                    values = hours.map { it.second.size },
                    selected = picked,
                    onSelect = { picked = it },
                    labelAt = { i -> if (i % 3 == 0) "%02d".format(i) else "" },
                )
                picked?.let { i ->
                    SelectionRow(Bucket("%02d:00".format(i), hours[i].second, MaterialTheme.colorScheme.primary)) { sheet = it }
                }
            }

            // ---- Labels: donut; tap a slice or a legend row ----
            val labelBuckets = byLabel.take(10).mapIndexed { i, (name, list) ->
                Bucket(name, list, labels.tagColour(name).takeIf { it != 0 }?.let { Color(it) } ?: palette[i % palette.size])
            }
            ChartBox(stringResource(R.string.stats_by_label), stringResource(R.string.stats_pick_hint)) { _ ->
                if (labelBuckets.isEmpty()) Text(stringResource(R.string.stats_no_label), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                else DonutWithLegend(labelBuckets, centre = all.size.toString(), onOpen = { sheet = it })
            }

            // ---- Stages: bars; tap a row ----
            val stageBuckets = byStage.map { (name, list, colour) ->
                Bucket(name, list, colour.takeIf { it != 0 }?.let { Color(it) } ?: Color.Gray)
            }
            ChartBox(stringResource(R.string.stats_by_stage), stringResource(R.string.stats_pick_hint)) { _ ->
                var picked by remember { mutableStateOf<Int?>(null) }
                HorizontalBars(
                    rows = stageBuckets.map { it.title to it.cards.size },
                    colours = stageBuckets.map { it.colour },
                    selected = picked,
                    onSelect = { picked = it },
                )
                picked?.let { i -> SelectionRow(stageBuckets[i]) { sheet = it } }
            }

            // ---- Memos and voice notes: donut ----
            val memoBuckets = listOf(
                Bucket(withMemo, withMemoCards, MaterialTheme.colorScheme.primary),
                Bucket(noMemo, noMemoCards, MaterialTheme.colorScheme.outline),
                Bucket(withVoice, voiceCards, MaterialTheme.colorScheme.tertiary),
            )
            ChartBox(stringResource(R.string.stats_memos), stringResource(R.string.stats_pick_hint)) { _ ->
                DonutWithLegend(memoBuckets, centre = all.size.toString(), onOpen = { sheet = it }, legendCounts = true)
            }
        }
    }

    sheet?.let { b ->
        ModalBottomSheet(onDismissRequest = { sheet = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                Text(b.title, style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.stats_count_cards, b.cards.size), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LazyColumn {
                    items(b.cards.sortedByDescending { it.createdAt }, key = { it.id }) { c ->
                        Column(Modifier.fillMaxWidth().clickable { sheet = null; onOpen(c.id) }.padding(vertical = 10.dp)) {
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

// ---------------------------------------------------------------- pieces

@Composable
private fun ScoreCard(value: String, label: String, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ChartBox(title: String, hint: String, content: @Composable (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        content(hint)
    }
}

/** Under a chart: the selected part and its "Show cards" button. */
@Composable
private fun SelectionRow(b: Bucket, onOpen: (Bucket) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(b.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.stats_count_cards, b.cards.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (b.cards.isNotEmpty()) TextButton(onClick = { onOpen(b) }) { Text(stringResource(R.string.stats_show_cards)) }
    }
}

/** A line through one point per day. Wider than the screen when there are many days (scroll sideways). */
@Composable
private fun LineChart(values: List<Int>, selected: Int?, onSelect: (Int) -> Unit, labelAt: (Int) -> String) {
    val line = MaterialTheme.colorScheme.primary
    val fill = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val text = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val slot = 40.dp
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Canvas(
            Modifier.width(slot * values.size.coerceAtLeast(1)).height(170.dp)
                .pointerInput(values) {
                    detectTapGestures { p ->
                        val i = (p.x / slot.toPx()).toInt().coerceIn(0, values.lastIndex.coerceAtLeast(0))
                        if (values.isNotEmpty()) onSelect(i)
                    }
                },
        ) {
            if (values.isEmpty()) return@Canvas
            val step = slot.toPx()
            val bottom = size.height - 20.dp.toPx()
            val top = 22.dp.toPx()
            fun xOf(i: Int) = i * step + step / 2
            fun yOf(v: Int) = bottom - (v.toFloat() / max) * (bottom - top)
            val path = androidx.compose.ui.graphics.Path()
            values.forEachIndexed { i, v ->
                if (i == 0) path.moveTo(xOf(i), yOf(v)) else path.lineTo(xOf(i), yOf(v))
            }
            if (values.size > 1) {
                val area = androidx.compose.ui.graphics.Path().apply {
                    addPath(path); lineTo(xOf(values.lastIndex), bottom); lineTo(xOf(0), bottom); close()
                }
                drawPath(area, fill)
            }
            drawPath(path, line, style = Stroke(width = 2.5.dp.toPx()))
            values.forEachIndexed { i, v ->
                val isSel = i == selected
                drawCircle(if (isSel) line else Color.White, radius = if (isSel) 7.dp.toPx() else 4.dp.toPx(), center = Offset(xOf(i), yOf(v)))
                drawCircle(line, radius = if (isSel) 7.dp.toPx() else 4.dp.toPx(), center = Offset(xOf(i), yOf(v)), style = Stroke(2.dp.toPx()))
                if (v > 0) drawNumber(measurer, v, xOf(i), yOf(v) - 16.dp.toPx(), text)
                labelAt(i).takeIf { it.isNotEmpty() }?.let { drawCentred(measurer, it, xOf(i), size.height - 14.dp.toPx(), text, 10.sp) }
            }
        }
    }
}

/** Vertical bars; a tap selects the bar under the finger and it is drawn highlighted. */
@Composable
private fun BarChart(values: List<Int>, selected: Int?, onSelect: (Int) -> Unit, labelAt: (Int) -> String) {
    val bar = MaterialTheme.colorScheme.primary
    val barSel = MaterialTheme.colorScheme.tertiary
    val text = MaterialTheme.colorScheme.onSurfaceVariant
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    val measurer = rememberTextMeasurer()
    Canvas(
        Modifier.fillMaxWidth().height(160.dp).pointerInput(values) {
            detectTapGestures { p ->
                val slot = size.width / values.size.coerceAtLeast(1)
                if (values.isNotEmpty()) onSelect((p.x / slot).toInt().coerceIn(0, values.lastIndex))
            }
        },
    ) {
        if (values.isEmpty()) return@Canvas
        val slot = size.width / values.size
        val labelH = 18.dp.toPx()
        val chartH = size.height - labelH
        values.forEachIndexed { i, v ->
            val h = if (v == 0) 0f else (v.toFloat() / max) * (chartH - 16.dp.toPx())
            val left = i * slot + slot * 0.18f
            val w = slot * 0.64f
            if (v > 0) drawRoundRect(if (i == selected) barSel else bar, Offset(left, chartH - h), Size(w, h), CornerRadius(3.dp.toPx()))
            if (v > 0) drawNumber(measurer, v, left + w / 2, chartH - h - 14.dp.toPx(), text)
            labelAt(i).takeIf { it.isNotEmpty() }?.let { drawCentred(measurer, it, i * slot + slot / 2, chartH + 2.dp.toPx(), text, 10.sp) }
        }
    }
}

/** A donut with its legend. Tap a slice or a legend row to select it (the caller shows "Show cards"). */
@Composable
private fun DonutWithLegend(
    parts: List<Bucket>,
    centre: String,
    onOpen: (Bucket) -> Unit,
    legendCounts: Boolean = false,
) {
    var picked by remember(parts) { mutableStateOf<Int?>(null) }
    val total = parts.sumOf { it.cards.size }.coerceAtLeast(1)
    val measurer = rememberTextMeasurer()
    val text = MaterialTheme.colorScheme.onSurface
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Canvas(
            Modifier.size(150.dp).pointerInput(parts) {
                detectTapGestures { p ->
                    val cx = size.width / 2f; val cy = size.height / 2f
                    val dx = p.x - cx; val dy = p.y - cy
                    val r = sqrt(dx * dx + dy * dy)
                    val outer = size.width / 2f; val inner = outer * 0.6f
                    if (r < inner || r > outer || total == 0) return@detectTapGestures
                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                    if (angle < 0) angle += 360f
                    var acc = 0f
                    for ((i, b) in parts.withIndex()) {
                        val sweep = 360f * b.cards.size / total
                        if (angle < acc + sweep) { picked = i; return@detectTapGestures }
                        acc += sweep
                    }
                }
            },
        ) {
            var start = -90f
            val stroke = size.width * 0.2f
            parts.forEachIndexed { i, b ->
                if (b.cards.isEmpty()) return@forEachIndexed
                val sweep = 360f * b.cards.size / total
                drawArc(
                    b.colour, start, sweep, useCenter = false,
                    topLeft = Offset(stroke / 2, stroke / 2), size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = if (picked == i) stroke * 1.15f else stroke),
                )
                start += sweep
            }
            drawCentred(measurer, centre, size.width / 2, size.height / 2, text, 18.sp, bold = true)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            parts.forEachIndexed { i, b ->
                Row(
                    Modifier.fillMaxWidth().clickable { picked = i }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(b.colour))
                    Spacer(Modifier.width(8.dp))
                    Text(b.title, style = MaterialTheme.typography.bodySmall, fontWeight = if (picked == i) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${b.cards.size}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    picked?.let { i -> SelectionRow(parts[i]) { onOpen(it) } }
}

/** Horizontal bars, one row per item; tap a row to select it. */
@Composable
private fun HorizontalBars(rows: List<Pair<String, Int>>, colours: List<Color>, selected: Int?, onSelect: (Int) -> Unit) {
    val max = (rows.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEachIndexed { i, (name, count) ->
            Row(
                Modifier.fillMaxWidth().clickable { onSelect(i) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (selected == i) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.width(110.dp))
                Box(Modifier.weight(1f).height(if (selected == i) 16.dp else 12.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val w = if (count == 0) 0f else size.width * count / max
                        drawRoundRect(colours.getOrElse(i) { Color.Gray }, Offset.Zero,
                            Size(w.coerceAtLeast(if (count > 0) 4.dp.toPx() else 0f), size.height), CornerRadius(4.dp.toPx()))
                    }
                }
                Text("$count", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 10.dp).width(34.dp))
            }
        }
    }
}

private fun DrawScope.drawNumber(m: TextMeasurer, v: Int, cx: Float, top: Float, color: Color) {
    drawCentred(m, v.toString(), cx, top, color, 11.sp)
}

/** Text centred horizontally on [cx], its top at [top]. */
private fun DrawScope.drawCentred(m: TextMeasurer, s: String, cx: Float, top: Float, color: Color, fontSize: androidx.compose.ui.unit.TextUnit, bold: Boolean = false) {
    val r = m.measure(s, TextStyle(fontSize = fontSize, color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal))
    drawText(r, topLeft = Offset(cx - r.size.width / 2f, (top - r.size.height / 2f).coerceAtLeast(0f)))
}

// ---------------------------------------------------------------- data

private fun startOfDay(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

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
