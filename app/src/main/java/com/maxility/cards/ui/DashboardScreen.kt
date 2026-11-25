package com.maxility.cards.ui

import com.maxility.cards.R
import androidx.compose.ui.res.stringResource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.ui.text.style.TextAlign
import com.maxility.cards.billing.Monetization
import com.maxility.cards.data.AppSettings
import com.maxility.cards.data.Project
import com.maxility.cards.data.ProjectFilter
import com.maxility.cards.data.ProjectWithCount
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
    settings: AppSettings,
    monetization: Monetization,
    onScan: () -> Unit,
    onOpen: (Long) -> Unit,
    onColumns: () -> Unit,
    onSettings: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    var query by remember { mutableStateOf("") }
    val filter = settings.dashboardFilter
    val cards by remember(query, filter) { repo.search(query, filter) }.collectAsState(initial = emptyList())
    val projects by remember { repo.observeProjects() }.collectAsState(initial = emptyList())
    val customFields by remember { repo.observeCustomFields() }.collectAsState(initial = emptyList())
    val currentProject = (filter as? ProjectFilter.In)?.let { f -> projects.firstOrNull { it.project.id == f.id }?.project }
    var moving by remember { mutableStateOf(false) }
    var creatingProject by remember { mutableStateOf(false) }
    var renamingProject by remember { mutableStateOf<Project?>(null) }
    var deletingProject by remember { mutableStateOf<Project?>(null) }
    var paywall by remember { mutableStateOf<PaywallReason?>(null) }
    var view by remember { mutableStateOf(ViewMode.valueOf(prefs.getString("view", ViewMode.Cards.name)!!)) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var selecting by remember { mutableStateOf(false) }
    var exportCards by remember { mutableStateOf<List<CardEntity>?>(null) }
    // Export is a paid feature; free users see the upgrade offer instead.
    fun export(list: List<CardEntity>) {
        if (monetization.unlimited) exportCards = list else paywall = PaywallReason.Export
    }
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
                    navigationIcon = { IconButton(onClick = ::clearSelection) { Icon(Icons.Filled.Close, stringResource(R.string.cancel_selection)) } },
                    title = { Text(stringResource(R.string.n_selected, activeSelection.size)) },
                    actions = {
                        IconButton(onClick = {
                            selected = if (activeSelection.size == cards.size) emptySet() else visibleIds
                        }) { Icon(Icons.Filled.SelectAll, stringResource(R.string.select_all)) }
                        IconButton(
                            onClick = { export(cards.filter { it.id in activeSelection }) },
                            enabled = activeSelection.isNotEmpty(),
                        ) { Icon(Icons.Filled.FileDownload, stringResource(R.string.export_selected)) }
                        IconButton(onClick = { moving = true }, enabled = activeSelection.isNotEmpty()) {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, stringResource(R.string.move_to_project))
                        }
                        IconButton(onClick = { confirmDelete = true }, enabled = activeSelection.isNotEmpty()) {
                            Icon(Icons.Filled.Delete, stringResource(R.string.delete_selected))
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = {
                        val name = when (filter) {
                            ProjectFilter.All -> stringResource(R.string.all_cards)
                            ProjectFilter.None -> stringResource(R.string.no_project)
                            is ProjectFilter.In -> currentProject?.name ?: stringResource(R.string.col_project)
                        }
                        Text("$name (${cards.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    actions = {
                        IconButton(onClick = { selecting = true }) { Icon(Icons.Filled.Checklist, stringResource(R.string.select_cards)) }
                        IconButton(onClick = onColumns) { Icon(Icons.Filled.ViewColumn, stringResource(R.string.columns_title)) }
                        IconButton(onClick = { export(cards) }, enabled = cards.isNotEmpty()) {
                            Icon(Icons.Filled.FileDownload, stringResource(R.string.export_all))
                        }
                        IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, stringResource(R.string.settings)) }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!inSelection) {
                ExtendedFloatingActionButton(
                    onClick = {
                        // Scanning from inside a project saves the new cards into that project.
                        when (filter) {
                            is ProjectFilter.In -> settings.updateActiveProject(filter.id)
                            ProjectFilter.None -> settings.updateActiveProject(null)
                            ProjectFilter.All -> {}
                        }
                        onScan()
                    },
                    icon = { Icon(Icons.Filled.PhotoCamera, null) },
                    text = { Text(stringResource(R.string.scan)) },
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
                    placeholder = { Text(stringResource(R.string.search)) },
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

            ProjectTabs(
                projects = projects,
                filter = filter,
                onSelect = { settings.updateDashboardFilter(it); clearSelection() },
                onNew = { creatingProject = true },
                onRename = { renamingProject = it },
                onDelete = { deletingProject = it },
            )

            if (cards.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        when {
                            query.isNotEmpty() -> stringResource(R.string.no_matches)
                            filter is ProjectFilter.In -> stringResource(R.string.empty_project)
                            else -> stringResource(R.string.no_cards_yet)
                        },
                        textAlign = TextAlign.Center,
                    )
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
                    columns = columns.visible(customFields),
                    phoneRegion = settings.phoneRegion,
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
                    val cols = if (allColumns) columns.ordered(customFields) else columns.visible(customFields)
                    // Re-read so the export has the latest edits.
                    val fresh = withContext(Dispatchers.IO) { repo.getByIds(list.map { it.id }) }
                    val names = projects.associate { it.project.id to it.project.name }
                    withContext(Dispatchers.IO) {
                        Exporters.share(context, fresh, cols, withFiles, names, currentProject?.name)
                    }
                    clearSelection()
                }
            },
        )
    }

    if (moving) {
        val ids = activeSelection
        ProjectPickerDialog(
            title = stringResource(R.string.move_n_cards_to, ids.size),
            projects = projects,
            current = currentProject?.id,
            onDismiss = { moving = false },
            onPick = { pid -> moving = false; scope.launch { repo.moveToProject(ids, pid); clearSelection() } },
            onCreate = { name ->
                moving = false
                scope.launch { repo.moveToProject(ids, repo.createProject(name)); clearSelection() }
            },
        )
    }

    if (creatingProject) {
        ProjectNameDialog(
            title = stringResource(R.string.new_project),
            onDismiss = { creatingProject = false },
            onConfirm = { name ->
                creatingProject = false
                scope.launch {
                    val id = repo.createProject(name)
                    settings.updateDashboardFilter(ProjectFilter.In(id))
                    settings.updateActiveProject(id) // new scans go into the new project
                }
                if (!monetization.unlimited) paywall = PaywallReason.NewProject
            },
        )
    }

    renamingProject?.let { p ->
        ProjectNameDialog(
            title = stringResource(R.string.rename_project), initial = p.name, confirmLabel = stringResource(R.string.save),
            onDismiss = { renamingProject = null },
            onConfirm = { name -> renamingProject = null; scope.launch { repo.renameProject(p, name) } },
        )
    }

    deletingProject?.let { p ->
        val count = projects.firstOrNull { it.project.id == p.id }?.cardCount ?: 0
        fun delete(withCards: Boolean) {
            deletingProject = null
            scope.launch {
                repo.deleteProject(p, withCards)
                if (settings.activeProjectId == p.id) settings.updateActiveProject(null)
                settings.updateDashboardFilter(ProjectFilter.All)
            }
        }
        AlertDialog(
            onDismissRequest = { deletingProject = null },
            title = { Text(stringResource(R.string.delete_project_title, p.name)) },
            text = {
                Column {
                    Text(if (count == 0) stringResource(R.string.project_empty) else stringResource(R.string.project_cards_question, count))
                    Spacer(Modifier.size(8.dp))
                    if (count > 0) {
                        TextButton(onClick = { delete(false) }) { Text(stringResource(R.string.keep_cards)) }
                        TextButton(onClick = { delete(true) }) {
                            Text(stringResource(R.string.delete_cards_too), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = { if (count == 0) TextButton(onClick = { delete(false) }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { deletingProject = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    paywall?.let { reason -> PaywallDialog(monetization, reason) { paywall = null } }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_n_cards, activeSelection.size)) },
            text = { Text(stringResource(R.string.delete_n_cards_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        cards.filter { it.id in activeSelection }.forEach { repo.delete(it) }
                        clearSelection()
                    }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Folder tabs: All · each project · No project · + New. Tap the selected project again to rename/delete it. */
@Composable
private fun ProjectTabs(
    projects: List<ProjectWithCount>,
    filter: ProjectFilter,
    onSelect: (ProjectFilter) -> Unit,
    onNew: () -> Unit,
    onRename: (Project) -> Unit,
    onDelete: (Project) -> Unit,
) {
    var menuFor by remember { mutableStateOf<Project?>(null) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(selected = filter == ProjectFilter.All, onClick = { onSelect(ProjectFilter.All) }, label = { Text(stringResource(R.string.all)) })
        }
        items(projects, key = { it.project.id }) { p ->
            val selected = filter == ProjectFilter.In(p.project.id)
            Box {
                FilterChip(
                    selected = selected,
                    onClick = { if (selected) menuFor = p.project else onSelect(ProjectFilter.In(p.project.id)) },
                    label = { Text("${p.project.name} (${p.cardCount})", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Filled.Folder, null, Modifier.size(18.dp)) },
                    trailingIcon = if (selected) ({ Icon(Icons.Filled.MoreVert, stringResource(R.string.project_options), Modifier.size(18.dp)) }) else null,
                )
                DropdownMenu(expanded = menuFor?.id == p.project.id, onDismissRequest = { menuFor = null }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { menuFor = null; onRename(p.project) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.delete_project)) }, onClick = { menuFor = null; onDelete(p.project) })
                }
            }
        }
        item {
            FilterChip(selected = filter == ProjectFilter.None, onClick = { onSelect(ProjectFilter.None) }, label = { Text(stringResource(R.string.no_project)) })
        }
        item {
            AssistChip(onClick = onNew, label = { Text(stringResource(R.string.new_project)) }, leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)) })
        }
    }
}

@Composable
private fun ExportDialog(count: Int, onDismiss: () -> Unit, onExport: (withFiles: Boolean, allColumns: Boolean) -> Unit) {
    var withFiles by remember { mutableStateOf(false) }
    var allColumns by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_n_cards, count)) },
        text = {
            Column {
                Choice(stringResource(R.string.export_csv), !withFiles) { withFiles = false }
                Choice(stringResource(R.string.export_zip), withFiles) { withFiles = true }
                Spacer(Modifier.size(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allColumns, onCheckedChange = { allColumns = it })
                    Text(stringResource(R.string.include_hidden_columns))
                }
                Text(
                    stringResource(R.string.export_order_note),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onExport(withFiles, allColumns) }) { Text(stringResource(R.string.export)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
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
                    card.name.ifEmpty { card.company.ifEmpty { stringResource(R.string.unnamed_card) } },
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
                if (card.memoText.isNotEmpty()) Icon(Icons.AutoMirrored.Filled.Notes, stringResource(R.string.has_memo), Modifier.size(18.dp), tint)
                if (card.audioPath.isNotEmpty()) Icon(Icons.Filled.GraphicEq, stringResource(R.string.has_voice_memo), Modifier.size(18.dp), tint)
                if (card.qrCodes.isNotEmpty()) Icon(Icons.Filled.QrCode2, stringResource(R.string.has_qr), Modifier.size(18.dp), tint)
            }
        }
    }
}
