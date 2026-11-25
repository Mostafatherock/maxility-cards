package com.maxility.cards.ui

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.CardRepository
import com.maxility.cards.data.ColumnPrefs
import com.maxility.cards.util.Exporters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

private enum class ViewMode { Cards, Sheet }

/** Home for saved cards: a card list or an editable spreadsheet, with selection and export. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    repo: CardRepository,
    columns: ColumnPrefs,
    onScan: () -> Unit,
    onOpen: (Long) -> Unit,
    onColumns: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    var query by remember { mutableStateOf("") }
    val cards by remember(query) { repo.search(query) }.collectAsState(initial = emptyList())
    var view by remember { mutableStateOf(ViewMode.valueOf(prefs.getString("view", ViewMode.Cards.name)!!)) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var selecting by remember { mutableStateOf(false) }
    var exportCards by remember { mutableStateOf<List<CardEntity>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    // Drop selections that no longer exist (deleted / filtered out).
    val visibleIds = cards.map { it.id }.toSet()
    val activeSelection = selected intersect visibleIds
    val inSelection = selecting || activeSelection.isNotEmpty()

    fun toggle(id: Long) {
        selected = if (id in selected) selected - id else selected + id
    }

    fun clearSelection() { selected = emptySet(); selecting = false }

    Scaffold(
        topBar = {
            if (inSelection) {
                TopAppBar(
                    navigationIcon = { IconButton(onClick = ::clearSelection) { Icon(Icons.Filled.Close, "Cancel selection") } },
                    title = { Text("${activeSelection.size} selected") },
                    actions = {
                        IconButton(onClick = {
                            selected = if (activeSelection.size == cards.size) emptySet() else visibleIds
                        }) { Icon(Icons.Filled.SelectAll, "Select all") }
                        IconButton(
                            onClick = { exportCards = cards.filter { it.id in activeSelection } },
                            enabled = activeSelection.isNotEmpty(),
                        ) { Icon(Icons.Filled.FileDownload, "Export selected") }
                        IconButton(onClick = { confirmDelete = true }, enabled = activeSelection.isNotEmpty()) {
                            Icon(Icons.Filled.Delete, "Delete selected")
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = { Text("Cards (${cards.size})") },
                    actions = {
                        IconButton(onClick = { selecting = true }) { Icon(Icons.Filled.Checklist, "Select cards") }
                        IconButton(onClick = onColumns) { Icon(Icons.Filled.ViewColumn, "Columns") }
                        IconButton(onClick = { exportCards = cards }, enabled = cards.isNotEmpty()) {
                            Icon(Icons.Filled.FileDownload, "Export all")
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!inSelection) {
                ExtendedFloatingActionButton(
                    onClick = onScan,
                    icon = { Icon(Icons.Filled.PhotoCamera, null) },
                    text = { Text("Scan") },
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    placeholder = { Text("Search…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                SingleChoiceSegmentedButtonRow {
                    ViewMode.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = view == m,
                            onClick = { view = m; prefs.edit().putString("view", m.name).apply() },
                            shape = SegmentedButtonDefaults.itemShape(i, ViewMode.entries.size),
                            icon = {},
                        ) {
                            Icon(
                                if (m == ViewMode.Cards) Icons.Filled.ViewAgenda else Icons.Filled.TableChart,
                                contentDescription = m.name, modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            if (cards.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (query.isEmpty()) "No cards yet. Tap Scan." else "No matches")
                }
            } else when (view) {
                ViewMode.Cards -> LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(cards, key = { it.id }) { card ->
                        CardRow(
                            card = card,
                            selecting = inSelection,
                            isSelected = card.id in activeSelection,
                            onClick = { if (inSelection) toggle(card.id) else onOpen(card.id) },
                            onLongClick = { toggle(card.id) },
                        )
                    }
                }
                ViewMode.Sheet -> SheetView(
                    cards = cards,
                    columns = columns.visible,
                    selected = activeSelection,
                    onToggle = ::toggle,
                    onToggleAll = { selected = if (activeSelection.size == cards.size) emptySet() else visibleIds },
                    onOpen = onOpen,
                    onEdit = { card, column, value -> scope.launch { repo.update(column.set(card, value)) } },
                )
            }
        }
    }

    exportCards?.let { list ->
        ExportDialog(
            count = list.size,
            onDismiss = { exportCards = null },
            onExport = { withFiles, allColumns ->
                exportCards = null
                scope.launch {
                    val cols = if (allColumns) columns.order else columns.visible
                    // Re-read so the export has the latest edits.
                    val fresh = withContext(Dispatchers.IO) { repo.getByIds(list.map { it.id }) }
                    Exporters.share(context, fresh, cols, withFiles)
                    clearSelection()
                }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${activeSelection.size} card(s)?") },
            text = { Text("Their photos, data and memos will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        cards.filter { it.id in activeSelection }.forEach { repo.delete(it) }
                        clearSelection()
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ExportDialog(count: Int, onDismiss: () -> Unit, onExport: (withFiles: Boolean, allColumns: Boolean) -> Unit) {
    var withFiles by remember { mutableStateOf(false) }
    var allColumns by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export $count card(s)") },
        text = {
            Column {
                Choice("CSV file (Excel / Google Sheets)", !withFiles) { withFiles = false }
                Choice("ZIP: CSV + card photos + voice memos", withFiles) { withFiles = true }
                Spacer(Modifier.size(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allColumns, onCheckedChange = { allColumns = it })
                    Text("Include hidden columns too")
                }
                Text(
                    "Columns are exported in the order set under Columns.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onExport(withFiles, allColumns) }) { Text("Export") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, onClick = onClick, role = Role.RadioButton).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CardRow(
    card: CardEntity,
    selecting: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth().clip(CardDefaults.shape).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = if (isSelected) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        else CardDefaults.cardColors(),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selecting) {
                Checkbox(checked = isSelected, onCheckedChange = { onClick() })
            }
            AsyncImage(
                model = File(card.imagePath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 88.dp, height = 52.dp).clip(RoundedCornerShape(6.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    card.name.ifEmpty { card.company.ifEmpty { "Unnamed card" } },
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val sub = listOf(card.title, card.company).filter { it.isNotEmpty() && it != card.name }.joinToString(" · ")
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(card.createdAt)),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline,
                )
            }
            Row {
                val tint = MaterialTheme.colorScheme.primary
                if (card.memoText.isNotEmpty()) Icon(Icons.AutoMirrored.Filled.Notes, "Has memo", Modifier.size(18.dp), tint)
                if (card.audioPath.isNotEmpty()) Icon(Icons.Filled.GraphicEq, "Has voice memo", Modifier.size(18.dp), tint)
                if (card.qrCodes.isNotEmpty()) Icon(Icons.Filled.QrCode2, "Has QR", Modifier.size(18.dp), tint)
            }
        }
    }
}
