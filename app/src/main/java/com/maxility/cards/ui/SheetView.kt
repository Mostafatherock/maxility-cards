package com.maxility.cards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.Column as BuiltIn
import com.maxility.cards.data.SheetField
import com.maxility.cards.util.ContactAction
import com.maxility.cards.util.ContactActions
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.maxility.cards.R
import java.io.File

private val ROW_HEIGHT = 56.dp
private val FROZEN_WIDTH = 104.dp

/**
 * Spreadsheet view: one row per card, one column per field (in the user's chosen order).
 * Tap any cell to edit it; tap the photo to open the full card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SheetView(
    cards: List<CardEntity>,
    columns: List<SheetField>,
    phoneRegion: String,
    selected: Set<Long>,
    onToggle: (Long) -> Unit,
    onToggleAll: () -> Unit,
    onOpen: (Long) -> Unit,
    onEdit: (CardEntity, SheetField, String) -> Unit,
) {
    val context = LocalContext.current
    // One scroll state shared by the header and every row, so columns stay aligned.
    val hScroll = rememberScrollState()
    var editing by remember { mutableStateOf<Pair<CardEntity, SheetField>?>(null) }
    var actions by remember { mutableStateOf<Pair<String, List<ContactAction>>?>(null) }
    val grid = MaterialTheme.colorScheme.outlineVariant

    Column(Modifier.fillMaxWidth()) {
        // Header
        Row(Modifier.height(44.dp).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Row(Modifier.width(FROZEN_WIDTH).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                TriStateCheckbox(
                    state = when {
                        selected.isEmpty() -> ToggleableState.Off
                        selected.size == cards.size -> ToggleableState.On
                        else -> ToggleableState.Indeterminate
                    },
                    onClick = onToggleAll,
                )
                Text(stringResource(R.string.card), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.horizontalScroll(hScroll)) {
                columns.forEach { col ->
                    Box(
                        Modifier.width(col.widthDp.dp).fillMaxHeight().border(0.5.dp, grid).padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(col.label(context), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        LazyColumn(Modifier.fillMaxWidth()) {
            itemsIndexed(cards, key = { _, c -> c.id }) { index, card ->
                val isSelected = card.id in selected
                val rowColor = when {
                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                    index % 2 == 1 -> MaterialTheme.colorScheme.surfaceContainerLow
                    else -> MaterialTheme.colorScheme.surface
                }
                Row(Modifier.height(ROW_HEIGHT).background(rowColor)) {
                    // Frozen: checkbox + card photo (tap to open the card).
                    Row(
                        Modifier.width(FROZEN_WIDTH).fillMaxHeight().border(0.5.dp, grid),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = isSelected, onCheckedChange = { onToggle(card.id) })
                        AsyncImage(
                            model = File(card.imagePath),
                            contentDescription = stringResource(R.string.open_card),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(width = 52.dp, height = 34.dp).clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onOpen(card.id) },
                        )
                    }
                    Row(Modifier.horizontalScroll(hScroll)) {
                        columns.forEach { col ->
                            Box(
                                Modifier.width(col.widthDp.dp).fillMaxHeight().border(0.5.dp, grid)
                                    .combinedClickable(
                                        enabled = col.editable,
                                        onClick = { editing = card to col },
                                        // Long-press a phone / email / link / address to call, WhatsApp, open…
                                        onLongClick = {
                                            val list = ContactActions.forField(col, col.get(card), phoneRegion)
                                            if (list.isNotEmpty()) actions = col.get(card) to list
                                        },
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(
                                    col.get(card),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            item { Box(Modifier.height(96.dp)) } // room for the Scan button
        }
    }

    actions?.let { (value, list) ->
        AlertDialog(
            onDismissRequest = { actions = null },
            title = { Text(value, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    list.forEach { a ->
                        TextButton(onClick = { actions = null; a.run(context) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(a.icon, null); Spacer(Modifier.width(10.dp))
                            Text(stringResource(a.label), modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { actions = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    editing?.let { (card, col) ->
        CellEditDialog(
            title = col.label(context) + (if (card.name.isNotEmpty()) " · ${card.name}" else ""),
            initial = col.get(card),
            multiline = col.multiline,
            keyboard = when (col) {
                BuiltIn.PHONE1, BuiltIn.PHONE2, BuiltIn.PHONE3, BuiltIn.PHONE4, BuiltIn.PHONE5, BuiltIn.PHONE_MORE -> KeyboardType.Phone
                BuiltIn.EMAIL1, BuiltIn.EMAIL2 -> KeyboardType.Email
                BuiltIn.WEBSITES, BuiltIn.QR_LINK, BuiltIn.SOCIAL -> KeyboardType.Uri
                else -> KeyboardType.Text
            },
            onDismiss = { editing = null },
            onSave = { value -> editing = null; onEdit(card, col, value) },
        )
    }
}

@Composable
private fun CellEditDialog(
    title: String,
    initial: String,
    multiline: Boolean,
    keyboard: KeyboardType,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = !multiline,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                    modifier = Modifier.fillMaxWidth().then(if (multiline) Modifier.heightIn(min = 120.dp) else Modifier),
                )
                if (keyboard == KeyboardType.Email || keyboard == KeyboardType.Uri) {
                    Text(
                        stringResource(R.string.separate_with_semicolon),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(value) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
