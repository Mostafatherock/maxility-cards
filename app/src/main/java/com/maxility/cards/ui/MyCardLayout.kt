package com.maxility.cards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maxility.cards.R
import com.maxility.cards.data.MyCard
import com.maxility.cards.data.MyPlace
import java.io.File
import kotlin.math.max

/** Item positions are stored as fractions of this height (y) and of the card width (x). */
private val REF_H = 170.dp
private val EDGE = 24.dp
private val MIN_HEADER = 110.dp

/** Items that sit on the coloured header. The rest sit on the white part of the card. */
private val HEADER_KEYS = setOf("name", "title", "company", "photo")

/** Where each item starts on the standard layout (x, y as fractions). */
private fun standardPlace(key: String): Pair<Float, Float> = when (key) {
    "name" -> 0.05f to 0.12f
    "title" -> 0.05f to 0.46f
    "company" -> 0.05f to 0.64f
    "photo" -> 0.74f to 0.16f
    "mobile" -> 0.05f to 1.10f
    "email" -> 0.05f to 1.30f
    "website" -> 0.05f to 1.50f
    "services" -> 0.05f to 1.70f
    else -> 0.05f to 0.1f
}

/** Every item on this card: the name always, the others when they have text (or a photo). */
internal fun layoutKeys(card: MyCard): List<String> = listOfNotNull(
    "name",
    "title".takeIf { card.title.isNotBlank() },
    "company".takeIf { card.company.isNotBlank() },
    "photo".takeIf { card.photoPath.isNotEmpty() && File(card.photoPath).exists() },
    "mobile".takeIf { card.mobile.isNotBlank() },
    "email".takeIf { card.email.isNotBlank() },
    "website".takeIf { card.website.isNotBlank() },
    "services".takeIf { card.services.isNotBlank() },
)

/** The placement of one item; falls back to the standard place when the saved layout does not have it. */
internal fun placeOf(places: List<MyPlace>, key: String): MyPlace =
    places.firstOrNull { it.key == key } ?: standardPlace(key).let { (x, y) -> MyPlace(key, x, y, 1f) }

/** The starting places for all items on this card (the standard layout, written out so it can be moved). */
internal fun standardPlaces(card: MyCard): List<MyPlace> = layoutKeys(card).map { placeOf(emptyList(), it) }

/** Replaces one item's place (adds it if the list did not have it). */
private fun withPlace(places: List<MyPlace>, key: String, change: (MyPlace) -> MyPlace): List<MyPlace> =
    places.filter { it.key != key } + change(placeOf(places, key))

/**
 * The whole card with every item placed freely: the coloured header grows and shrinks with its items,
 * and the contact lines sit on the white part. With [onDrag] set, items can be dragged and [onSelect]
 * picks one (used by the layout editor).
 */
@Composable
internal fun FreeCard(
    card: MyCard,
    places: List<MyPlace>,
    modifier: Modifier = Modifier,
    selected: String? = null,
    onSelect: ((String) -> Unit)? = null,
    onDrag: ((String, Float, Float) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val main = card.mainColor()
    val onMain = card.headerText()
    val accent = card.accentColor()
    val keys = layoutKeys(card)
    // Measured height of each item, so the card can fit its items exactly.
    val heights = remember { mutableStateMapOf<String, Int>() }
    val refPx = with(density) { REF_H.toPx() }
    val edgePx = with(density) { EDGE.toPx() }
    fun topOf(key: String) = placeOf(places, key).y * refPx
    fun bottomOf(key: String) = topOf(key) + (heights[key] ?: 0)
    val headerPx = max(
        keys.filter { it in HEADER_KEYS }.maxOfOrNull { bottomOf(it) } ?: 0f,
        with(density) { MIN_HEADER.toPx() } - edgePx,
    ) + edgePx
    val cardPx = max(keys.maxOfOrNull { bottomOf(it) } ?: 0f, headerPx) + edgePx

    BoxWithConstraints(modifier.fillMaxWidth().height(with(density) { cardPx.toDp() })) {
        val wPx = with(density) { maxWidth.toPx() }
        // The coloured header: as tall as the items on it.
        Box(Modifier.fillMaxWidth().height(with(density) { headerPx.toDp() }).background(main))
        keys.forEach { key ->
            val p = placeOf(places, key)
            val inHeader = p.y * refPx < headerPx
            val ink = if (inHeader) onMain else MaterialTheme.colorScheme.onSurface
            val latest by rememberUpdatedState(p)
            var m = Modifier.offset(x = maxWidth * p.x, y = REF_H * p.y).onSizeChanged { heights[key] = it.height }
            if (onDrag != null) m = m.pointerInput(key, wPx) {
                detectDragGestures(onDragStart = { onSelect?.invoke(key) }) { change, amount ->
                    change.consume()
                    onDrag(key, latest.x + amount.x / wPx, latest.y + amount.y / refPx)
                }
            }
            if (onSelect != null) m = m.pointerInput(key) { detectTapGestures(onTap = { onSelect(key) }) }
            if (selected == key) m = m.background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
            val room = (maxWidth * (1f - p.x)).coerceAtLeast(120.dp)
            when (key) {
                "photo" -> MyPhoto(card, 76.dp * (card.photoSize.coerceIn(60, 100) / 100f), m)
                "name" -> Text(
                    card.name.ifEmpty { "—" }, color = ink,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp * p.size),
                    fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = m.widthIn(max = room),
                )
                "title" -> Text(
                    card.title, color = ink.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp * p.size),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = m.widthIn(max = room),
                )
                "company" -> Text(
                    card.company, color = ink.copy(alpha = 0.92f), fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp * p.size),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = m.widthIn(max = room),
                )
                else -> Row(m.widthIn(max = room), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(28.dp * p.size).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                        Icon(
                            when (key) {
                                "mobile" -> Icons.Filled.PhoneAndroid
                                "email" -> Icons.Filled.Email
                                "website" -> Icons.Filled.Language
                                else -> Icons.Filled.Work
                            },
                            null, tint = contentOn(accent), modifier = Modifier.size(16.dp * p.size),
                        )
                    }
                    Text(
                        card.coreValue(key), color = ink,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp * p.size),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

/** One saved step of the layout editor: the item places and the photo size. */
internal data class LayoutStep(val places: List<MyPlace>, val photo: Int)

/**
 * Edit layout: drag any item on the card and pick one to change its size. The photo size is the same
 * value as in Photo size. Undo goes back one step; Reset puts the standard layout back. Save and Reset
 * ask Yes / No first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MyCardLayoutEditor(card: MyCard, onSave: (List<MyPlace>, Int) -> Unit, onClose: () -> Unit) {
    var places by remember { mutableStateOf(card.layout.ifEmpty { standardPlaces(card) }) }
    var photo by remember { mutableStateOf(card.photoSize.coerceIn(60, 100)) }
    val history = remember { mutableStateListOf<LayoutStep>() }
    var selected by remember { mutableStateOf("name") }
    var confirm by remember { mutableStateOf<String?>(null) }
    var sliding by remember { mutableStateOf(false) }

    fun now() = LayoutStep(places, photo)
    // Keep the layout as it was before a change, so Undo can return to it (no repeats).
    fun keepStep() { if (history.lastOrNull() != now()) history.add(now()) }
    fun undo() {
        while (history.isNotEmpty() && history.last() == now()) history.removeAt(history.lastIndex)
        if (history.isNotEmpty()) {
            val step = history.removeAt(history.lastIndex)
            places = step.places
            photo = step.photo
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.my_card_layout_title)) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cancel)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.my_card_layout_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Card(shape = RoundedCornerShape(16.dp)) {
                FreeCard(
                    card.copy(photoSize = photo), places, Modifier.padding(vertical = 8.dp),
                    selected = selected,
                    onSelect = { key -> keepStep(); selected = key },
                    onDrag = { key, x, y ->
                        places = withPlace(places, key) { it.copy(x = x.coerceIn(0f, 0.9f), y = y.coerceIn(0f, 2.2f)) }
                    },
                )
            }
            if (selected == "photo") {
                Text(stringResource(R.string.my_card_photo_size_title) + " · $photo%", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = photo.toFloat(),
                    onValueChange = { v ->
                        if (!sliding) { keepStep(); sliding = true }
                        photo = v.toInt()
                    },
                    onValueChangeFinished = { sliding = false },
                    valueRange = 60f..100f,
                )
            } else {
                val current = placeOf(places, selected)
                Text(stringResource(itemLabel(selected)) + " · " + stringResource(R.string.my_card_layout_size), style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = current.size,
                    onValueChange = { v ->
                        if (!sliding) { keepStep(); sliding = true }
                        places = withPlace(places, selected) { it.copy(size = v) }
                    },
                    onValueChangeFinished = { sliding = false },
                    valueRange = 0.6f..1.6f,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { undo() }, enabled = history.isNotEmpty(), modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.my_card_undo))
                }
                OutlinedButton(onClick = { confirm = "reset" }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.my_card_reset))
                }
            }
            Button(onClick = { confirm = "save" }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.save))
            }
        }
    }

    confirm?.let { what ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(if (what == "save") R.string.my_card_confirm_save else R.string.my_card_confirm_reset)) },
            confirmButton = {
                TextButton(onClick = {
                    if (what == "save") onSave(places, photo) else {
                        keepStep()
                        places = standardPlaces(card)
                        photo = 100
                    }
                    confirm = null
                }) { Text(stringResource(R.string.my_card_yes)) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.my_card_no)) } },
        )
    }
}

private fun itemLabel(key: String): Int = when (key) {
    "title" -> R.string.col_title
    "company" -> R.string.col_company
    "photo" -> R.string.my_card_layout_photo
    "mobile" -> R.string.myfield_phone
    "email" -> R.string.col_email1
    "website" -> R.string.website
    "services" -> R.string.col_services
    else -> R.string.col_name
}
