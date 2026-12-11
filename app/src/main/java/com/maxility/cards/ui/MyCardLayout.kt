package com.maxility.cards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Button
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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

/** Height of the coloured header when the layout is custom. */
private val HEADER_HEIGHT = 170.dp

/** Where each header item starts on the standard layout (top-left, fraction of the header). */
private fun standardPlace(key: String): Pair<Float, Float> = when (key) {
    "name" -> 0.05f to 0.12f
    "title" -> 0.05f to 0.46f
    "company" -> 0.05f to 0.64f
    "photo" -> 0.74f to 0.16f
    else -> 0.05f to 0.1f
}

/** The header items that are on this card: the name always, the others when they have text (or a photo). */
internal fun headerKeys(card: MyCard): List<String> = listOfNotNull(
    "name",
    "title".takeIf { card.title.isNotBlank() },
    "company".takeIf { card.company.isNotBlank() },
    "photo".takeIf { card.photoPath.isNotEmpty() && File(card.photoPath).exists() },
)

/** The starting places for all items on this card (the standard layout, written out so it can be moved). */
internal fun standardPlaces(card: MyCard): List<MyPlace> = headerKeys(card).map { key ->
    val (x, y) = standardPlace(key)
    MyPlace(key, x, y, 1f)
}

/**
 * The card header with items placed freely (My card → Edit layout). With [onDrag] set, items can be
 * dragged and [onSelect] picks one (used by the editor).
 */
@Composable
internal fun FreeHeader(
    card: MyCard,
    onMain: Color,
    places: List<MyPlace>,
    modifier: Modifier = Modifier,
    selected: String? = null,
    onSelect: ((String) -> Unit)? = null,
    onDrag: ((String, Float, Float) -> Unit)? = null,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth().height(HEADER_HEIGHT)) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        headerKeys(card).forEach { key ->
            val p = places.firstOrNull { it.key == key } ?: standardPlaces(card).first { it.key == key }
            val latest by rememberUpdatedState(p)
            var itemModifier = Modifier.offset(x = maxWidth * p.x, y = maxHeight * p.y)
            if (onDrag != null) itemModifier = itemModifier
                .pointerInput(key, wPx, hPx) {
                    detectDragGestures(
                        onDragStart = { onSelect?.invoke(key) },
                    ) { change, amount ->
                        change.consume()
                        onDrag(key, latest.x + amount.x / wPx, latest.y + amount.y / hPx)
                    }
                }
            if (onSelect != null) itemModifier = itemModifier.pointerInput(key) {
                detectTapGestures(onTap = { onSelect(key) })
            }
            if (selected == key) itemModifier = itemModifier.background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
            when (key) {
                "name" -> Text(
                    card.name.ifEmpty { "—" }, color = onMain,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp * p.size),
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = itemModifier.widthIn(max = maxWidth * (1f - p.x).coerceAtLeast(0.2f)),
                )
                "title" -> Text(
                    card.title, color = onMain.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp * p.size),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = itemModifier.widthIn(max = maxWidth * (1f - p.x).coerceAtLeast(0.2f)),
                )
                "company" -> Text(
                    card.company, color = onMain.copy(alpha = 0.92f), fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp * p.size),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = itemModifier.widthIn(max = maxWidth * (1f - p.x).coerceAtLeast(0.2f)),
                )
                "photo" -> MyPhoto(card, 76.dp * p.size * (card.photoSize.coerceIn(60, 160) / 100f), itemModifier)
            }
        }
    }
}

/**
 * Edit layout: drag each item on the card and pick one to change its size. Undo goes back one step
 * (one move or resize at a time); Reset puts the standard layout back. Save and Reset ask Yes / No first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MyCardLayoutEditor(card: MyCard, onSave: (List<MyPlace>) -> Unit, onClose: () -> Unit) {
    var places by remember { mutableStateOf(card.layout.ifEmpty { standardPlaces(card) }) }
    val history = remember { mutableStateListOf<List<MyPlace>>() }
    var selected by remember { mutableStateOf("name") }
    var confirm by remember { mutableStateOf<String?>(null) }
    var sliding by remember { mutableStateOf(false) }
    val main = card.mainColor()
    val onMain = card.headerText()

    // Keep the layout as it was before a change, so Undo can return to it (no repeats).
    fun keepStep() { if (history.lastOrNull() != places) history.add(places) }
    fun undo() {
        while (history.isNotEmpty() && history.last() == places) history.removeAt(history.lastIndex)
        if (history.isNotEmpty()) places = history.removeAt(history.lastIndex)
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
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.my_card_layout_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.material3.Card(shape = RoundedCornerShape(16.dp)) {
                Box(Modifier.fillMaxWidth().background(main)) {
                    FreeHeader(
                        card, onMain, places, Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        selected = selected, onSelect = { key -> keepStep(); selected = key },
                        onDrag = { key, x, y ->
                            places = places.map { if (it.key == key) it.copy(x = x.coerceIn(0f, 0.9f), y = y.coerceIn(0f, 0.85f)) else it }
                        },
                    )
                }
            }
            val current = places.firstOrNull { it.key == selected }
            if (current != null) {
                Text(stringResource(itemLabel(selected)) + " · " + stringResource(R.string.my_card_layout_size), style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = current.size,
                    onValueChange = { v ->
                        if (!sliding) { keepStep(); sliding = true }
                        places = places.map { if (it.key == selected) it.copy(size = v) else it }
                    },
                    onValueChangeFinished = { sliding = false },
                    valueRange = 0.6f..1.6f,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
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
                    if (what == "save") onSave(places) else { keepStep(); places = standardPlaces(card) }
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
    else -> R.string.col_name
}
