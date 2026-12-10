package com.maxility.cards.ui

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.maxility.cards.util.ContactsSaver
import com.maxility.cards.util.ExportFormats
import com.maxility.cards.MaxilityApp
import com.maxility.cards.R
import androidx.compose.ui.res.stringResource
import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import com.maxility.cards.data.CustomField
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.graphics.Color
import com.maxility.cards.data.LeadStage
import com.maxility.cards.data.ListFilter
import com.maxility.cards.data.ListSort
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.InputChip
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.material.icons.filled.ViewCarousel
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

private enum class ViewMode { Cards, Sheet, Gallery }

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
    onPlans: () -> Unit = {},
    bottomPadding: PaddingValues = PaddingValues(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    var query by remember { mutableStateOf("") }
    val filter = settings.dashboardFilter
    val allCards by remember(query, filter) { repo.search(query, filter) }.collectAsState(initial = emptyList())
    val listFilter = settings.listFilter
    val cards = remember(allCards, listFilter) { listFilter.apply(allCards) }
    var showFilters by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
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
    var contactsFor by remember { mutableStateOf<List<CardEntity>?>(null) }
    var contactAccounts by remember { mutableStateOf<List<ContactsSaver.Account>?>(null) }
    // Export is a paid feature; free users see the upgrade offer instead.
    fun export(list: List<CardEntity>) {
        if (monetization.unlimited) exportCards = list else paywall = PaywallReason.Export
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }

    // Drop selections that no longer exist (deleted / filtered out).
    val visibleIds = cards.map { it.id }.toSet()
    val activeSelection = selected intersect visibleIds
    val inSelection = selecting || activeSelection.isNotEmpty()

    fun toggle(id: Long) {
        selected = if (id in selected) selected - id else selected + id
    }

    fun clearSelection() { selected = emptySet(); selecting = false }

    if (reporting) EventReportScreen(
        title = when (filter) {
            ProjectFilter.All -> stringResource(R.string.all_cards)
            ProjectFilter.None -> stringResource(R.string.no_project)
            is ProjectFilter.In -> currentProject?.name ?: stringResource(R.string.col_project)
        },
        cards = cards,
    ) { reporting = false }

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
                        if (monetization.storeEdition) ProButton(monetization, onPlans)
                        Box {
                            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.more_options)) }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.select_cards)) },
                                    leadingIcon = { Icon(Icons.Filled.Checklist, null) },
                                    onClick = { menuOpen = false; selecting = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.export_all)) },
                                    leadingIcon = { Icon(Icons.Filled.FileDownload, null) },
                                    enabled = cards.isNotEmpty(),
                                    onClick = { menuOpen = false; export(cards) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.event_report)) },
                                    leadingIcon = { Icon(Icons.Filled.Assessment, null) },
                                    enabled = cards.isNotEmpty(),
                                    onClick = { menuOpen = false; reporting = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.columns_title)) },
                                    leadingIcon = { Icon(Icons.Filled.ViewColumn, null) },
                                    onClick = { menuOpen = false; onColumns() },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.settings)) },
                                    leadingIcon = { Icon(Icons.Filled.Settings, null) },
                                    onClick = { menuOpen = false; onSettings() },
                                )
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).padding(bottom = bottomPadding.calculateBottomPadding()).fillMaxSize()) {
            // A clearly visible search bar (bordered, with the word "Search").
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search)) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = if (query.isNotEmpty()) ({ IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, stringResource(R.string.clear_search)) } }) else null,
                singleLine = true, shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                SingleChoiceSegmentedButtonRow {
                    ViewMode.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = view == m,
                            onClick = { view = m; prefs.edit().putString("view", m.name).apply() },
                            shape = SegmentedButtonDefaults.itemShape(i, ViewMode.entries.size),
                            icon = {},
                        ) {
                            Icon(
                                when (m) {
                                    ViewMode.Cards -> Icons.Filled.ViewAgenda
                                    ViewMode.Sheet -> Icons.Filled.TableChart
                                    ViewMode.Gallery -> Icons.Filled.ViewCarousel
                                },
                                contentDescription = stringResource(
                                    when (m) {
                                        ViewMode.Cards -> R.string.view_contacts
                                        ViewMode.Sheet -> R.string.view_table
                                        ViewMode.Gallery -> R.string.view_gallery
                                    }
                                ),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                // Filter & sort after the layout switch; a dot shows when a filter is on.
                Spacer(Modifier.width(4.dp))
                BadgedBox(badge = { if (listFilter.active) Badge() }) {
                    IconButton(onClick = { showFilters = true }) { Icon(Icons.Filled.FilterList, stringResource(R.string.filter_sort)) }
                }
            }

            ProjectTabs(
                projects = projects,
                filter = filter,
                onSelect = {
                    settings.updateDashboardFilter(it)
                    // Scanning while a project is open saves new cards into it.
                    when (it) {
                        is ProjectFilter.In -> settings.updateActiveProject(it.id)
                        ProjectFilter.None -> settings.updateActiveProject(null)
                        ProjectFilter.All -> {}
                    }
                    clearSelection()
                },
                onNew = { creatingProject = true },
                onRename = { renamingProject = it },
                onDelete = { deletingProject = it },
            )

            if (listFilter.active) {
                ActiveFilterBar(listFilter, onClear = { settings.updateListFilter(listFilter.copy(favoritesOnly = false, stages = emptySet(), tags = emptySet())) })
            }

            if (cards.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        when {
                            query.isNotEmpty() || listFilter.active -> stringResource(R.string.no_matches)
                            filter is ProjectFilter.In -> stringResource(R.string.empty_project)
                            else -> stringResource(R.string.no_cards_yet)
                        },
                        textAlign = TextAlign.Center,
                    )
                }
            } else when (view) {
                ViewMode.Cards -> Box(Modifier.fillMaxSize()) {
                    val listState = rememberLazyListState()
                    val alphabetical = listFilter.sort == ListSort.NameAZ
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 12.dp, end = if (alphabetical) 28.dp else 12.dp, top = 4.dp, bottom = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(cards, key = { it.id }) { card ->
                            CardRow(
                                card = card,
                                selecting = inSelection,
                                isSelected = card.id in activeSelection,
                                onClick = { if (inSelection) toggle(card.id) else onOpen(card.id) },
                                onLongClick = { toggle(card.id) },
                                onToggleFavorite = { scope.launch { repo.setFavorite(card.id, !card.favorite) } },
                                cardPhoto = settings.listCardPhoto,
                                large = monetization.unlimited,
                            )
                        }
                    }
                    // A–Z side index when sorted by name.
                    if (alphabetical) AlphabetIndex(
                        cards = cards,
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp),
                    ) { index -> scope.launch { listState.scrollToItem(index) } }
                }
                ViewMode.Gallery -> GalleryView(
                    cards = cards,
                    // Free plan: medium-size photos and no screenshots (export is the paid way out).
                    protect = !monetization.unlimited,
                    onOpen = onOpen,
                )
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

    if (showFilters) {
        FilterSheet(
            filter = listFilter,
            allTags = allCards.flatMap { it.tags }.distinct().sortedBy { it.lowercase() },
            onChange = settings::updateListFilter,
            onDismiss = { showFilters = false },
            customFields = customFields,
        )
    }

    val groupName = currentProject?.name ?: "Maxility Cards"
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) contactAccounts = ContactsSaver.accounts(context)
        else { contactsFor = null; Toast.makeText(context, R.string.contacts_permission_needed, Toast.LENGTH_LONG).show() }
    }
    exportCards?.let { list ->
        ExportDialog(
            count = list.size,
            groupName = groupName,
            onDismiss = { exportCards = null },
            onExport = { choice ->
                exportCards = null
                scope.launch {
                    // Re-read so the export has the latest edits.
                    val fresh = withContext(Dispatchers.IO) { repo.getByIds(list.map { it.id }) }
                    val names = projects.associate { it.project.id to it.project.name }
                    when (choice) {
                        is ExportChoice.Table -> {
                            val cols = if (choice.allColumns) columns.ordered(customFields) else columns.visible(customFields)
                            val customNames = customFields.associate { it.id to it.name }
                            withContext(Dispatchers.IO) { Exporters.share(context, fresh, cols, choice.withFiles, names, currentProject?.name, customNames) }
                        }
                        ExportChoice.Vcf -> withContext(Dispatchers.IO) { Exporters.shareVcf(context, fresh, groupName) }
                        ExportChoice.Ics -> withContext(Dispatchers.IO) { Exporters.shareIcs(context, fresh, names) }
                        is ExportChoice.Crm -> withContext(Dispatchers.IO) { Exporters.shareCrm(context, choice.crm, fresh, names) }
                        ExportChoice.PhoneContacts -> {
                            contactsFor = fresh
                            val perms = arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
                            if (perms.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }) {
                                contactAccounts = ContactsSaver.accounts(context)
                            } else contactsPermission.launch(perms)
                        }
                    }
                    clearSelection()
                }
            },
        )
    }
    val toSave = contactsFor
    val accounts = contactAccounts
    if (toSave != null && accounts != null) {
        ContactsAccountDialog(
            accounts = accounts, groupName = groupName,
            onDismiss = { contactsFor = null; contactAccounts = null },
            onSave = { account, addDuplicates ->
                contactsFor = null; contactAccounts = null
                scope.launch {
                    val r = ContactsSaver.save(context, toSave, account, groupName, addDuplicates)
                    Toast.makeText(context, context.getString(R.string.export_saved_contacts, r.added, r.skipped), Toast.LENGTH_LONG).show()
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

/** What to export: a table (CSV / ZIP backup), contacts (.vcf or phone contacts) or a CRM-ready CSV. */
sealed interface ExportChoice {
    data class Table(val withFiles: Boolean, val allColumns: Boolean) : ExportChoice
    data object Vcf : ExportChoice
    data object Ics : ExportChoice
    data object PhoneContacts : ExportChoice
    data class Crm(val crm: ExportFormats.Crm) : ExportChoice
}

@Composable
private fun ExportDialog(count: Int, groupName: String, onDismiss: () -> Unit, onExport: (ExportChoice) -> Unit) {
    var kind by remember { mutableStateOf("csv") }
    var allColumns by remember { mutableStateOf(false) }
    var crm by remember { mutableStateOf(ExportFormats.Crm.HubSpot) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_n_cards, count)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Choice(stringResource(R.string.export_csv), kind == "csv") { kind = "csv" }
                Choice(stringResource(R.string.export_zip), kind == "zip") { kind = "zip" }
                if (kind == "csv" || kind == "zip") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 24.dp)) {
                        Checkbox(checked = allColumns, onCheckedChange = { allColumns = it })
                        Text(stringResource(R.string.include_hidden_columns), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Choice(stringResource(R.string.export_vcf), kind == "vcf") { kind = "vcf" }
                if (kind == "vcf") Hint(stringResource(R.string.export_vcf_help))
                Choice(stringResource(R.string.export_phone_contacts), kind == "phone") { kind = "phone" }
                if (kind == "phone") Hint(stringResource(R.string.export_phone_help, groupName))
                Choice(stringResource(R.string.export_ics), kind == "ics") { kind = "ics" }
                if (kind == "ics") Hint(stringResource(R.string.export_ics_help))
                Choice(stringResource(R.string.export_crm), kind == "crm") { kind = "crm" }
                if (kind == "crm") {
                    Hint(stringResource(R.string.export_crm_help))
                    ExportFormats.Crm.entries.forEach { c ->
                        Row(Modifier.padding(start = 24.dp)) { Choice(c.label, crm == c) { crm = c } }
                    }
                }
                if (kind == "csv" || kind == "zip") Text(
                    stringResource(R.string.export_order_note),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onExport(
                    when (kind) {
                        "zip" -> ExportChoice.Table(withFiles = true, allColumns = allColumns)
                        "vcf" -> ExportChoice.Vcf
                        "ics" -> ExportChoice.Ics
                        "phone" -> ExportChoice.PhoneContacts
                        "crm" -> ExportChoice.Crm(crm)
                        else -> ExportChoice.Table(withFiles = false, allColumns = allColumns)
                    }
                )
            }) { Text(stringResource(R.string.export)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 40.dp, bottom = 4.dp))
}

@Composable
private fun ContactsAccountDialog(accounts: List<ContactsSaver.Account>, groupName: String, onDismiss: () -> Unit, onSave: (ContactsSaver.Account, Boolean) -> Unit) {
    var account by remember { mutableStateOf(accounts.first()) }
    var addDuplicates by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_account)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.export_phone_help, groupName), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                accounts.forEach { a -> Choice(a.label, a == account) { account = a } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = addDuplicates, onCheckedChange = { addDuplicates = it })
                    Text(stringResource(R.string.export_add_duplicates), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(account, addDuplicates) }) { Text(stringResource(R.string.export_phone_contacts)) } },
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun CardRow(
    card: CardEntity,
    selecting: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    cardPhoto: Boolean = true,
    large: Boolean = false,
) {
    Card(
        Modifier.fillMaxWidth().clip(CardDefaults.shape).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selecting) Checkbox(checked = isSelected, onCheckedChange = { onClick() })
            ListPicture(card, cardPhoto, large)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    card.name.ifEmpty { card.company.ifEmpty { stringResource(R.string.unnamed_card) } },
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (card.title.isNotEmpty()) {
                    Text(card.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (card.company.isNotEmpty() && card.company != card.name) {
                    Text(card.company, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                (card.emails.firstOrNull() ?: card.phones.firstOrNull { it.number.isNotBlank() }?.number)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (card.stage.isNotEmpty() || card.tags.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                        if (card.stage.isNotEmpty()) StageBadge(card.stage)
                        card.tags.take(3).forEach { SmallChip(it) }
                        if (card.tags.size > 3) SmallChip("+${card.tags.size - 3}")
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (card.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        stringResource(R.string.favorite),
                        tint = if (card.favorite) Brand.Accent else MaterialTheme.colorScheme.outline,
                    )
                }
                Row(Modifier.padding(end = 10.dp)) {
                    val tint = MaterialTheme.colorScheme.primary
                    if (card.memoText.isNotEmpty()) Icon(Icons.AutoMirrored.Filled.Notes, stringResource(R.string.has_memo), Modifier.size(16.dp), tint)
                    if (card.audioPath.isNotEmpty()) Icon(Icons.Filled.GraphicEq, stringResource(R.string.has_voice_memo), Modifier.size(16.dp), tint)
                    if (card.qrCodes.isNotEmpty()) Icon(Icons.Filled.QrCode2, stringResource(R.string.has_qr), Modifier.size(16.dp), tint)
                }
            }
        }
    }
}

@Composable
fun StageBadge(id: String) {
    val labels = MaxilityApp.instance.labels
    val builtIn = LeadStage.of(id)
    val color = labels.stageColour(id).takeIf { it != 0 }?.let { Color(it) }
        ?: builtIn?.let { stageColor(it) } ?: MaterialTheme.colorScheme.primary
    Text(
        labels.stageName(id),
        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

fun stageColor(stage: LeadStage) = when (stage) {
    LeadStage.Lead -> StageColors.Lead
    LeadStage.Prospect -> StageColors.Prospect
    LeadStage.Customer -> StageColors.Customer
    LeadStage.Partner -> StageColors.Partner
    LeadStage.Inactive -> StageColors.Inactive
}

fun stageLabel(stage: LeadStage) = when (stage) {
    LeadStage.Lead -> R.string.stage_lead
    LeadStage.Prospect -> R.string.stage_prospect
    LeadStage.Customer -> R.string.stage_customer
    LeadStage.Partner -> R.string.stage_partner
    LeadStage.Inactive -> R.string.stage_inactive
}

/** Thin A–Z strip; tap a letter to jump to the first name starting with it. */
@Composable
private fun AlphabetIndex(cards: List<CardEntity>, modifier: Modifier, onJump: (Int) -> Unit) {
    val firstIndex = remember(cards) {
        val map = linkedMapOf<Char, Int>()
        cards.forEachIndexed { i, c ->
            val ch = c.name.ifBlank { c.company }.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'
            map.putIfAbsent(ch, i)
        }
        map
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        ('A'..'Z').forEach { ch ->
            val index = firstIndex[ch]
            Text(
                ch.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (index != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                fontWeight = if (index != null) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.clickable(enabled = index != null) { index?.let(onJump) }.padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun ActiveFilterBar(filter: ListFilter, onClear: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.FilterList, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(6.dp))
        val parts = buildList {
            if (filter.favoritesOnly) add(stringResource(R.string.favorites_only))
            val labels = MaxilityApp.instance.labels
            filter.stages.filter { id -> labels.stages.any { it.id == id } }.forEach { add(labels.stageName(it)) }
            addAll(filter.tags)
        }
        Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        TextButton(onClick = onClear) { Text(stringResource(R.string.clear)) }
    }
}

/** Filter by favourites, lead stage and tags; sort by date, name, company or title. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(filter: ListFilter, allTags: List<String>, onChange: (ListFilter) -> Unit, onDismiss: () -> Unit, customFields: List<CustomField> = emptyList()) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.filter_sort), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { onChange(ListFilter(sort = filter.sort)) }) { Text(stringResource(R.string.reset)) }
            }
            Spacer(Modifier.height(8.dp))
            FilterChip(
                selected = filter.favoritesOnly,
                onClick = { onChange(filter.copy(favoritesOnly = !filter.favoritesOnly)) },
                label = { Text(stringResource(R.string.favorites_only)) },
                leadingIcon = { Icon(Icons.Filled.Star, null, Modifier.size(18.dp), tint = Brand.Accent) },
            )
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.col_stage), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val labels = MaxilityApp.instance.labels
                labels.stages.forEach { st ->
                    val on = st.id in filter.stages
                    LabelChip(labels.stageName(st.id), st.colour, on) {
                        onChange(filter.copy(stages = if (on) filter.stages - st.id else filter.stages + st.id))
                    }
                }
            }
            if (allTags.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.col_tags), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    allTags.forEach { t ->
                        val on = t in filter.tags
                        FilterChip(
                            selected = on,
                            onClick = { onChange(filter.copy(tags = if (on) filter.tags - t else filter.tags + t)) },
                            label = { Text(t) },
                        )
                    }
                }
            }
            // Custom fields with choices (dropdown, multi-select, yes / no) can be filtered too.
            customFields.filter { it.fieldType.hasOptions || it.fieldType == com.maxility.cards.data.FieldType.YesNo }.forEach { f ->
                Spacer(Modifier.height(12.dp))
                Text(f.name, style = MaterialTheme.typography.titleSmall)
                val choices = if (f.fieldType == com.maxility.cards.data.FieldType.YesNo) listOf("Yes") else f.options
                val wanted = filter.custom[f.id].orEmpty()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { o ->
                        val on = o in wanted
                        FilterChip(
                            selected = on,
                            onClick = { onChange(filter.copy(custom = filter.custom + (f.id to (if (on) wanted - o else wanted + o)))) },
                            label = { Text(if (o == "Yes") stringResource(R.string.yes) else o) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.sort_by), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ListSort.entries.forEach { so ->
                    FilterChip(
                        selected = filter.sort == so,
                        onClick = { onChange(filter.copy(sort = so)) },
                        label = { Text(stringResource(sortLabel(so))) },
                    )
                }
            }
        }
    }
}

private fun sortLabel(s: ListSort) = when (s) {
    ListSort.Newest -> R.string.sort_newest
    ListSort.Oldest -> R.string.sort_oldest
    ListSort.NameAZ -> R.string.sort_name_az
    ListSort.NameZA -> R.string.sort_name_za
    ListSort.Company -> R.string.sort_company
    ListSort.Title -> R.string.sort_title
}
