package com.maxility.cards.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.Phone
import com.maxility.cards.scan.CardParser
import com.maxility.cards.scan.OcrLine
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import java.io.File

/** One editable line of the review step. [group] is "name", "phones", "emails", … (matches the doubtful keys). */
private data class ReviewField(val group: String, val label: String, val value: String, val phoneLabel: String = "")

/**
 * Review step after a scan: the card photo at the top zooms to the field being edited, doubtful fields are marked,
 * and a count check says when the card seems to show more numbers, emails or websites than were read.
 */
@Composable
fun ScanReviewDialog(
    card: CardEntity,
    lines: List<OcrLine>,
    doubtful: Set<String>,
    onDismiss: () -> Unit,
    onSave: (CardEntity) -> Unit,
) {
    val labels = mapOf(
        "name" to stringResource(R.string.col_name), "title" to stringResource(R.string.col_title),
        "company" to stringResource(R.string.col_company), "phones" to stringResource(R.string.phone_label_default),
        "emails" to stringResource(R.string.col_email1), "websites" to stringResource(R.string.website),
        "address" to stringResource(R.string.col_address),
    )
    val fields = remember(card.id) {
        mutableStateListOf<ReviewField>().apply {
            add(ReviewField("name", labels.getValue("name"), card.name))
            add(ReviewField("title", labels.getValue("title"), card.title))
            add(ReviewField("company", labels.getValue("company"), card.company))
            card.phones.filter { it.number.isNotBlank() }.forEach { add(ReviewField("phones", it.label.ifBlank { labels.getValue("phones") }, it.number, it.label)) }
            card.emails.forEach { add(ReviewField("emails", labels.getValue("emails"), it)) }
            card.websites.forEach { add(ReviewField("websites", labels.getValue("websites"), it)) }
            add(ReviewField("address", labels.getValue("address"), card.address))
        }
    }
    // No "X seen, Y read" warnings (owner, 4 Dec): they sounded sure while being wrong.
    val counts = emptyList<CardParser.CountCheck>()
    var focused by remember { mutableStateOf<Int?>(null) }
    /** A line tapped on the card photo, waiting for the user to pick its field. */
    var tapped by remember { mutableStateOf<OcrLine?>(null) }

    /** Puts [text] in field group [g]: replaces a single field; for numbers, emails and websites fills an empty one or adds one. */
    fun useAs(g: String, text: String) {
        val value = when (g) {
            "emails" -> text.replace(" ", "").lowercase()
            "websites" -> text.replace(" ", "").lowercase()
            else -> text
        }
        when (g) {
            "phones", "emails", "websites" -> {
                val empty = fields.indexOfFirst { it.group == g && it.value.isBlank() }
                if (empty >= 0) fields[empty] = fields[empty].copy(value = value)
                else {
                    val at = fields.indexOfLast { it.group == g }.let { if (it < 0) fields.indexOfFirst { f -> f.group == "address" } else it + 1 }
                    fields.add(at.coerceIn(0, fields.size), ReviewField(g, labels.getValue(g), value))
                }
            }
            "address" -> {
                // An address often spans several lines: a tapped line is added to it.
                val i = fields.indexOfFirst { it.group == g }
                if (i >= 0) fields[i] = fields[i].copy(value = listOf(fields[i].value.trim(), value).filter { it.isNotEmpty() }.joinToString(", "))
            }
            else -> {
                val i = fields.indexOfFirst { it.group == g }
                if (i >= 0) fields[i] = fields[i].copy(value = value)
            }
        }
    }

    fun save() {
        val byGroup = fields.groupBy { it.group }
        fun one(g: String) = byGroup[g]?.firstOrNull()?.value?.trim().orEmpty()
        fun many(g: String) = byGroup[g].orEmpty().map { it.value.trim() }.filter { it.isNotEmpty() }
        val phones = byGroup["phones"].orEmpty().filter { it.value.isNotBlank() }
            .map { Phone(it.phoneLabel.ifBlank { labels.getValue("phones") }, it.value.trim()) }
        onSave(
            card.copy(
                name = one("name"), title = one("title"), company = one("company"), address = one("address"),
                phones = phones.take(CardEntity.MAX_PHONES), emails = many("emails"), websites = many("websites"),
            )
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, stringResource(R.string.cancel)) }
                    Text(stringResource(R.string.review_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Button(onClick = ::save) { Text(stringResource(R.string.save)) }
                }
                val focusValue = focused?.let { fields.getOrNull(it) }
                val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
                ZoomedPhoto(
                    card.imagePath, lines, focusValue, Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    // Tap to fix: on the whole card, tapping a line offers to put it in a field; on a zoomed field,
                    // tapping shows the whole card again.
                    onTapLine = { tapped = it },
                    onTapZoomed = { focused = null; focusManager.clearFocus() },
                )
                tapped?.let { line ->
                    val text = CardParser.cleanLine(line.text).trim()
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { tapped = null },
                        title = { Text(stringResource(R.string.review_use_as)) },
                        text = {
                            Column {
                                Text("“$text”", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
                                listOf("name", "title", "company", "phones", "emails", "websites", "address").forEach { g ->
                                    TextButton(onClick = {
                                        useAs(g, text)
                                        tapped = null
                                    }, modifier = Modifier.fillMaxWidth()) { Text(labels.getValue(g), modifier = Modifier.fillMaxWidth()) }
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = { TextButton(onClick = { tapped = null }) { Text(stringResource(R.string.cancel)) } },
                    )
                }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.review_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (lines.any { it.left >= 0 && it.width > 0 }) Text(stringResource(R.string.review_tap_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    counts.forEach { c ->
                        val text = when (c.field) {
                            "phones" -> stringResource(R.string.review_count_phones, c.seen, c.read)
                            "emails" -> stringResource(R.string.review_count_emails, c.seen, c.read)
                            else -> stringResource(R.string.review_count_websites, c.seen, c.read)
                        }
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.errorContainer).padding(start = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Warning, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.width(8.dp))
                            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                val at = fields.indexOfLast { it.group == c.field }.let { if (it < 0) fields.indexOfFirst { f -> f.group == "address" } else it + 1 }
                                fields.add(at.coerceIn(0, fields.size), ReviewField(c.field, labels.getValue(c.field), ""))
                            }) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Text(stringResource(R.string.review_add)) }
                        }
                    }
                    if (doubtful.isNotEmpty()) Text(stringResource(R.string.scan_check_marked), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    fields.forEachIndexed { i, f ->
                        val doubt = f.group in doubtful
                        OutlinedTextField(
                            value = f.value, onValueChange = { fields[i] = f.copy(value = it) },
                            label = { Text(if (doubt) "⚠ ${f.label}" else f.label) },
                            isError = doubt, singleLine = f.group != "address",
                            colors = OutlinedTextFieldDefaults.colors(),
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) focused = i },
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

/** The card photo, zoomed to the line where [field] was read (whole card when it can't be found). */
@Composable
private fun ZoomedPhoto(
    path: String, lines: List<OcrLine>, field: ReviewField?, modifier: Modifier = Modifier,
    onTapLine: (OcrLine) -> Unit = {}, onTapZoomed: () -> Unit = {},
) {
    val loaded = remember(path) {
        runCatching {
            if (path.isEmpty() || !File(path).exists()) return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sample = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 1600)
            val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@runCatching null
            Triple(bmp.asImageBitmap(), bounds.outWidth, bounds.outHeight)
        }.getOrNull()
    } ?: return
    val (image, fullW, fullH) = loaded
    val line = field?.let { lineFor(it, lines) }?.takeIf { it.left >= 0 && it.top >= 0 && it.left < fullW && it.top < fullH }
    val outline = MaterialTheme.colorScheme.primary
    // Lines that can be tapped (their place and width are known).
    val tappable = remember(lines, fullW, fullH) { lines.filter { it.left >= 0 && it.top >= 0 && it.width > 0 && it.left < fullW && it.top < fullH } }
    Box(
        modifier.fillMaxWidth().height(if (line == null && tappable.isNotEmpty()) 200.dp else 150.dp)
            .clip(RoundedCornerShape(10.dp)).background(Color.Black).clipToBounds()
            .pointerInput(line, tappable) {
                detectTapGestures { tap ->
                    if (line != null) { onTapZoomed(); return@detectTapGestures }
                    val fit = minOf(size.width.toFloat() / image.width, size.height.toFloat() / image.height)
                    val toImage = image.width.toFloat() / fullW
                    val ox = (size.width - image.width * fit) / 2; val oy = (size.height - image.height * fit) / 2
                    // The tap in the photo's own pixels.
                    val x = (tap.x - ox) / fit / toImage; val y = (tap.y - oy) / fit / toImage
                    val slack = 24.dp.toPx() / fit / toImage
                    tappable.minByOrNull { l ->
                        val dx = maxOf(l.left - x, 0f, x - (l.left + l.width)); val dy = maxOf(l.top - y, 0f, y - (l.top + maxOf(l.height, 1)))
                        dx * dx + dy * dy
                    }?.takeIf { l ->
                        x >= l.left - slack && x <= l.left + l.width + slack && y >= l.top - slack && y <= l.top + maxOf(l.height, 1) + slack
                    }?.let(onTapLine)
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val toImage = image.width.toFloat() / fullW
            val fit = minOf(size.width / image.width, size.height / image.height)
            if (line == null) {
                val w = image.width * fit; val h = image.height * fit
                val ox = (size.width - w) / 2; val oy = (size.height - h) / 2
                drawImage(image, dstOffset = IntOffset(ox.toInt(), oy.toInt()), dstSize = IntSize(w.toInt(), h.toInt()))
                // A light frame around each line that can be tapped.
                val k = fit * toImage
                tappable.forEach { l ->
                    drawRoundRect(
                        outline.copy(alpha = 0.55f), Offset(ox + l.left * k - 2f, oy + l.top * k - 2f),
                        androidx.compose.ui.geometry.Size(l.width * k + 4f, maxOf(l.height, 1) * k + 4f),
                        androidx.compose.ui.geometry.CornerRadius(3f), style = Stroke(width = 1.5f),
                    )
                }
            } else {
                // The line's box in the decoded image; its width is guessed from the text when not known.
                val h = maxOf(line.height, 12) * toImage
                val textW = if (line.width > 0) line.width * toImage
                else (field.value.length.coerceAtLeast(6) * h * 0.55f).coerceAtMost(image.width.toFloat())
                val box = Rect(Offset(line.left * toImage, line.top * toImage), androidx.compose.ui.geometry.Size(textW, h))
                val scale = minOf(size.width / (box.width * 1.25f), size.height / (box.height * 3.5f)).coerceAtLeast(fit)
                val dx = size.width / 2 - box.center.x * scale
                val dy = size.height / 2 - box.center.y * scale
                withTransform({ translate(dx, dy); scale(scale, scale, Offset.Zero) }) {
                    drawImage(image)
                    drawRect(outline, box.topLeft - Offset(4f, 4f), box.size.copy(box.width + 8f, box.height + 8f), style = Stroke(width = 3f / scale))
                }
            }
        }
    }
}

/** The line a value was read from: digits for numbers, otherwise the text itself. */
private fun lineFor(f: ReviewField, lines: List<OcrLine>): OcrLine? {
    val v = f.value.trim()
    if (v.isEmpty()) return null
    if (f.group == "phones") {
        val digits = v.filter(Char::isDigit).takeLast(7)
        return lines.firstOrNull { digits.length >= 5 && it.text.filter(Char::isDigit).contains(digits) }
    }
    val lower = v.lowercase()
    return lines.firstOrNull { it.text.lowercase().contains(lower) }
        ?: lines.firstOrNull { l -> l.text.length >= 4 && lower.contains(l.text.lowercase()) }
        ?: lines.firstOrNull { l -> lower.split(Regex("""[\s,]+""")).firstOrNull()?.let { w -> w.length >= 4 && l.text.lowercase().contains(w) } == true }
}
