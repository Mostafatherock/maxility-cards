package com.maxility.cards.ui

import android.media.MediaMetadataRetriever
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.platform.LocalConfiguration
import com.maxility.cards.ai.AiException
import com.maxility.cards.ai.AiService
import com.maxility.cards.ai.AiSignInDialog
import com.maxility.cards.ai.CardCheck
import com.maxility.cards.ai.CardCheckDialog
import com.maxility.cards.ai.Research
import com.maxility.cards.ai.ResearchSheet
import com.maxility.cards.ai.TranscriptDialog
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import com.maxility.cards.data.LeadStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.maxility.cards.R
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.CardRepository
import com.maxility.cards.data.CustomField
import com.maxility.cards.data.Phone
import com.maxility.cards.data.trimTrailingBlanks
import com.maxility.cards.util.ContactAction
import com.maxility.cards.util.ContactActions
import com.maxility.cards.util.Exporters
import com.maxility.cards.util.Photos
import kotlinx.coroutines.launch
import java.io.File

/**
 * One card: photos, every field (editable), and tap-to-contact buttons next to each phone,
 * email, link, address and social profile.
 *
 * [fullShare]: share the full details as text; when false (free plan) sharing sends the photo and name only.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CardDetailScreen(
    repo: CardRepository,
    id: Long,
    phoneRegion: String,
    fullShare: Boolean,
    onBack: () -> Unit,
    onScanNext: () -> Unit,
    ai: AiService? = null,
    userBusiness: String = "",
    onAiPack: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<CardEntity?>(null) }
    LaunchedEffect(id) { original = repo.get(id) }
    val customFields by remember { repo.observeCustomFields() }.collectAsState(initial = emptyList())
    val projects by remember { repo.observeProjects() }.collectAsState(initial = emptyList())
    val card = original ?: return
    // The page opens as a clean view; the pencil opens the edit form. editKey resets the form on cancel.
    var editing by remember { mutableStateOf(false) }
    var editKey by remember { mutableIntStateOf(0) }
    BackHandler(enabled = editing) { editKey++; editing = false }

    var name by remember(card, editKey) { mutableStateOf(card.name) }
    var title by remember(card, editKey) { mutableStateOf(card.title) }
    var company by remember(card, editKey) { mutableStateOf(card.company) }
    var group by remember(card, editKey) { mutableStateOf(card.companyGroup) }
    val defaultLabel = stringResource(R.string.phone_label_default)
    val phones = remember(card, editKey) {
        mutableStateListOf<Phone>().apply {
            addAll(card.phones)
            // 5 boxes, or one free box after the last number (up to the maximum).
            while (size < maxOf(5, card.phones.size + 1).coerceAtMost(CardEntity.MAX_PHONES)) add(Phone(defaultLabel, ""))
        }
    }
    var emails by remember(card, editKey) { mutableStateOf(card.emails.joinToString("\n")) }
    var websites by remember(card, editKey) { mutableStateOf(card.websites.joinToString("\n")) }
    var social by remember(card, editKey) { mutableStateOf(card.social.joinToString("\n")) }
    var address by remember(card, editKey) { mutableStateOf(card.address) }
    // Sites: name, address and numbers ("Fax +971 4 880 1001", one per line) while editing.
    val sites = remember(card, editKey) {
        mutableStateListOf<SiteDraft>().apply { card.locations.forEach { add(SiteDraft.of(it)) } }
    }
    var memo by remember(card, editKey) { mutableStateOf(card.memoText) }
    var services by remember(card, editKey) { mutableStateOf(card.services) }
    var stage by remember(card, editKey) { mutableStateOf(card.stage) }
    val tags = remember(card, editKey) { mutableStateListOf<String>().apply { addAll(card.tags) } }
    var newTag by remember(card, editKey) { mutableStateOf("") }
    // Contact photo: picked from the gallery, saved straight away.
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = Photos.save(context, uri, "photo_${card.id}") ?: return@launch
            if (card.photoPath.isNotEmpty() && card.photoPath != path) File(card.photoPath).delete()
            val updated = card.copy(photoPath = path)
            repo.update(updated); original = updated
        }
    }
    val custom = remember(card, editKey) { mutableStateMapOf<Long, String>().apply { putAll(card.customValues) } }
    var showPhoto by remember { mutableStateOf<String?>(null) }
    var reminding by remember { mutableStateOf(false) }
    var messaging by remember { mutableStateOf(false) }
    if (reminding) ReminderDialog(card, onDismiss = { reminding = false }, onPick = { at ->
        reminding = false
        scope.launch {
            val updated = card.copy(remindAt = at); repo.update(updated); original = updated
            com.maxility.cards.notify.Notifications.scheduleReminder(context, card.id, at)
        }
    })
    var recordMemo by remember { mutableStateOf(false) }
    var pickingProject by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val projectName = projects.firstOrNull { it.project.id == card.projectId }?.project?.name
    if (messaging) FollowUpMessageSheet(card, projectName, phoneRegion) { messaging = false }
    var ownAiReading by remember { mutableStateOf(false) }
    if (ownAiReading) com.maxility.cards.ownkey.ReadWithAiDialog(card, phoneRegion, onApply = { updated ->
        scope.launch { repo.update(updated); original = updated }
    }, onClose = { ownAiReading = false })

    // ---- AI (research, transcription) and the free email / website check ----
    var aiBusy by remember { mutableStateOf<String?>(null) }
    var aiResearch by remember { mutableStateOf<Research?>(null) }
    var aiTranscript by remember { mutableStateOf<AiService.Transcript?>(null) }
    var aiCheck by remember { mutableStateOf<CardCheck?>(null) }
    var aiError by remember { mutableStateOf<AiException?>(null) }
    var aiSignIn by remember { mutableStateOf(false) }
    val language = LocalConfiguration.current.locales[0].language
    fun runAi(kind: String, needsAccount: Boolean, block: suspend (AiService) -> Unit) {
        val service = ai ?: return
        if (needsAccount && !service.signedIn) { aiSignIn = true; return }
        aiBusy = kind
        scope.launch {
            try { block(service) }
            catch (e: AiException) { aiError = e }
            catch (e: Exception) { aiError = AiException("unknown", e.message ?: "") }
            finally { aiBusy = null }
        }
    }
    val aiRow: (@Composable () -> Unit)? = if (ai?.available == true) ({
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    runAi("research", needsAccount = true) {
                        aiResearch = it.research(card.name, card.title, card.company, card.websites.firstOrNull().orEmpty(), userBusiness, language)
                    }
                },
                enabled = aiBusy == null && (card.name.isNotBlank() || card.company.isNotBlank()),
            ) {
                if (aiBusy == "research") CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.ai_research))
            }
            if (card.emails.isNotEmpty() || card.websites.isNotEmpty()) OutlinedButton(
                onClick = {
                    runAi("check", needsAccount = false) {
                        aiCheck = it.cardCheck(card.emails.firstOrNull().orEmpty(), card.websites.firstOrNull().orEmpty())
                    }
                },
                enabled = aiBusy == null,
            ) {
                if (aiBusy == "check") CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(Icons.Filled.FactCheck, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.ai_check_card), maxLines = 1)
            }
        }
    }) else null
    val voiceExtra: (@Composable () -> Unit)? = if (ai?.available == true) ({
        TextButton(
            onClick = {
                runAi("transcribe", needsAccount = true) { service ->
                    val f = File(card.audioPath)
                    val seconds = runCatching {
                        MediaMetadataRetriever().use { m -> m.setDataSource(f.path); (m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L) / 1000 }
                    }.getOrDefault(60L).toInt()
                    aiTranscript = service.transcribe(f, seconds, card.name, card.company, card.services, language)
                }
            },
            enabled = aiBusy == null,
            modifier = Modifier.padding(start = 32.dp),
        ) {
            if (aiBusy == "transcribe") { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Spacer(Modifier.width(6.dp)) }
            Text(stringResource(if (aiBusy == "transcribe") R.string.ai_working else R.string.ai_transcribe))
        }
    }) else null

    fun lines(s: String) = s.lines().map { it.trim() }.filter { it.isNotEmpty() }
    fun current() = card.copy(
        name = name.trim(), title = title.trim(), company = company.trim(), companyGroup = group.trim(),
        phones = phones.map { it.copy(number = it.number.trim()) }.trimTrailingBlanks(),
        emails = lines(emails), websites = lines(websites), social = lines(social),
        locations = sites.map { it.toLocation(defaultLabel) }.filter { !it.isEmpty },
        address = sites.map { it.toLocation(defaultLabel) }.firstOrNull { it.address.isNotBlank() }?.address ?: address.trim(),
        memoText = memo.trim(), services = services.trim(),
        customValues = custom.filterValues { it.isNotBlank() }.mapValues { it.value.trim() },
        stage = stage, tags = tags.toList(),
    )
    val dirty = current() != card

    Scaffold(
        topBar = {
            if (editing) TopAppBar(
                title = { Text(stringResource(R.string.edit_card)) },
                navigationIcon = {
                    IconButton(onClick = { editKey++; editing = false }) { Icon(Icons.Filled.Close, stringResource(R.string.cancel)) }
                },
                actions = {
                    TextButton(onClick = {
                        scope.launch { val c = current(); repo.update(c); original = c; editing = false }
                    }) { Text(stringResource(R.string.save)) }
                },
            ) else TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
                actions = {
                    IconButton(onClick = {
                        scope.launch { repo.setFavorite(card.id, !card.favorite); original = card.copy(favorite = !card.favorite) }
                    }) {
                        Icon(
                            if (card.favorite) Icons.Filled.Star else Icons.Filled.StarBorder, stringResource(R.string.favorite),
                            tint = if (card.favorite) Brand.Accent else LocalContentColor.current,
                        )
                    }
                    IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, stringResource(R.string.edit_card)) }
                    Box {
                        var menu by remember { mutableStateOf(false) }
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.more_options)) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.share)) }, leadingIcon = { Icon(Icons.Filled.Share, null) },
                                onClick = { menu = false; shareCard(context, card, fullShare) },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.add_to_contacts)) }, leadingIcon = { Icon(Icons.Filled.PersonAdd, null) },
                                onClick = { menu = false; Exporters.addToContacts(context, card) },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.follow_up_message)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Send, null) },
                                onClick = { menu = false; messaging = true },
                            )
                            DropdownMenuItem(
                                text = { Text(if (card.remindAt > 0) stringResource(R.string.reminder_set_for, reminderLabel(card.remindAt)) else stringResource(R.string.remind_me)) },
                                leadingIcon = { Icon(Icons.Filled.Alarm, null) },
                                onClick = { menu = false; reminding = true },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.add_to_calendar)) }, leadingIcon = { Icon(Icons.Filled.Event, null) },
                                onClick = { menu = false; ContactActions.addFollowUp(context, card, projectName) },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.move_to_project)) }, leadingIcon = { Icon(Icons.Filled.Folder, null) },
                                onClick = { menu = false; pickingProject = true },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(if (card.photoPath.isEmpty()) R.string.add_thumbnail else R.string.change_thumbnail)) },
                                leadingIcon = { Icon(Icons.Filled.PhotoCamera, null) },
                                onClick = { menu = false; pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            )
                            if (card.photoPath.isNotEmpty()) DropdownMenuItem(
                                text = { Text(stringResource(R.string.remove_photo)) },
                                onClick = {
                                    menu = false
                                    scope.launch {
                                        File(card.photoPath).delete()
                                        val updated = card.copy(photoPath = ""); repo.update(updated); original = updated
                                    }
                                },
                            )
                            if (com.maxility.cards.ownkey.OwnAi.available && card.imagePath.isNotEmpty()) DropdownMenuItem(
                                text = { Text(stringResource(R.string.own_ai_read)) }, leadingIcon = { Icon(Icons.Filled.AutoAwesome, null) },
                                onClick = { menu = false; ownAiReading = true },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.scan_next)) }, leadingIcon = { Icon(Icons.Filled.PhotoCamera, null) },
                                onClick = { menu = false; onScanNext() },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menu = false; confirmDelete = true },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!editing) {
                CardViewContent(
                    card = card,
                    projectName = projectName,
                    customFields = customFields,
                    phoneRegion = phoneRegion,
                    onOpenPhoto = { showPhoto = it },
                    onAvatarClick = {
                        if (card.photoPath.isEmpty()) pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        else if (card.imagePath.isNotEmpty()) showPhoto = card.imagePath
                    },
                    onRecordMemo = { recordMemo = true },
                    onPickProject = { pickingProject = true },
                    audioPlayer = { AudioPlayer(it) },
                    aiRow = aiRow,
                    voiceExtra = voiceExtra,
                    onAddActivity = { a -> scope.launch { val u = card.copy(activities = card.activities + a); repo.update(u); original = u } },
                    onDeleteActivity = { a -> scope.launch { val u = card.copy(activities = card.activities - a); repo.update(u); original = u } },
                )
                return@Column
            }

            Field(stringResource(R.string.col_name), name, { name = it })
            Field(stringResource(R.string.col_title), title, { title = it })
            Field(stringResource(R.string.col_company), company, { company = it })
            Field(stringResource(R.string.col_group), group, { group = it })

            Text(stringResource(R.string.phones_header), style = MaterialTheme.typography.titleSmall)
            phones.forEachIndexed { i, p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = p.label, onValueChange = { phones[i] = p.copy(label = it) },
                        label = { Text(stringResource(R.string.phone_label)) }, singleLine = true,
                        modifier = Modifier.width(104.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = p.number, onValueChange = { phones[i] = p.copy(number = it) },
                        label = { Text(stringResource(R.string.phone_number)) }, singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Field(stringResource(R.string.emails_one_per_line), emails, { emails = it }, singleLine = false)

            Field(stringResource(R.string.websites_one_per_line), websites, { websites = it }, singleLine = false)

            Field(stringResource(R.string.social_one_per_line), social, { social = it }, singleLine = false)
            if (sites.isEmpty()) Field(stringResource(R.string.col_address), address, { address = it }, singleLine = false)

            // Locations (several sites of the company); one-address cards don't need any.
            sites.forEachIndexed { i, site ->
                androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.location_n, i + 1), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = { sites.removeAt(i) }) { Icon(Icons.Filled.Close, stringResource(R.string.location_remove)) }
                        }
                        Field(stringResource(R.string.location_site), site.name, { sites[i] = site.copy(name = it) })
                        Field(stringResource(R.string.col_address), site.address, { sites[i] = site.copy(address = it) }, singleLine = false)
                        Field(stringResource(R.string.location_phones), site.phones, { sites[i] = site.copy(phones = it) }, singleLine = false)
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    // The first location takes over the card's address, so nothing has to be typed twice.
                    if (sites.isEmpty() && address.isNotBlank()) sites.add(SiteDraft("", address.trim(), ""))
                    else sites.add(SiteDraft("", "", ""))
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.location_add)) }

            Field(stringResource(R.string.col_services), services, { services = it }, singleLine = false)

            customFields.forEach { f: CustomField ->
                CustomFieldInput(f, custom[f.id].orEmpty()) { custom[f.id] = it }
            }

            Field(stringResource(R.string.col_memo), memo, { memo = it }, singleLine = false)

            // Lead stage (tap again to clear) and tags.
            Text(stringResource(R.string.col_stage), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LeadStage.entries.forEach { st ->
                    FilterChip(
                        selected = stage == st.name,
                        onClick = { stage = if (stage == st.name) "" else st.name },
                        label = { Text(stringResource(stageLabel(st))) },
                    )
                }
            }
            Text(stringResource(R.string.col_tags), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { t ->
                    InputChip(
                        selected = true, onClick = { tags.remove(t) }, label = { Text(t) },
                        trailingIcon = { Icon(Icons.Filled.Close, stringResource(R.string.remove_tag, t), Modifier.size(16.dp)) },
                    )
                }
            }
            OutlinedTextField(
                value = newTag, onValueChange = { newTag = it.replace("\n", "") },
                placeholder = { Text(stringResource(R.string.add_tag_hint)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    val t = newTag.trim().trim(',', ';')
                    if (t.isNotEmpty() && tags.none { it.equals(t, true) }) tags.add(t)
                    newTag = ""
                }),
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = { scope.launch { val c = current(); repo.update(c); original = c; editing = false } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.save_changes)) }
            Spacer(Modifier.height(24.dp))
        }
    }

    showPhoto?.let { path ->
        val photos = listOf(card.imagePath, card.backImagePath).filter { it.isNotEmpty() }
        PhotoViewer(photos, startIndex = photos.indexOf(path).coerceAtLeast(0), secure = !fullShare, onClose = { showPhoto = null })
    }

    if (pickingProject) {
        fun assign(pid: Long?) {
            scope.launch {
                repo.moveToProject(listOf(card.id), pid)
                original = card.copy(projectId = pid)
            }
        }
        ProjectPickerDialog(
            title = stringResource(R.string.move_card_to),
            projects = projects,
            current = card.projectId,
            onDismiss = { pickingProject = false },
            onPick = { pickingProject = false; assign(it) },
            onCreate = { n -> pickingProject = false; scope.launch { assign(repo.createProject(n)) } },
        )
    }

    val researchHeader = stringResource(R.string.research_note_header)
    aiResearch?.let { r ->
        ResearchSheet(r, onDismiss = { aiResearch = null }, onSave = {
            scope.launch {
                val tag = r.tag.replaceFirstChar { it.uppercase() }
                val updated = card.copy(
                    memoText = listOf(card.memoText, r.asNote(researchHeader)).filter { it.isNotBlank() }.joinToString("\n\n"),
                    tags = if (tag.isNotBlank() && tag !in card.tags) card.tags + tag else card.tags,
                )
                repo.update(updated); original = updated; memo = updated.memoText
            }
        })
    }
    aiTranscript?.let { t ->
        val stage = when (t.stage) {
            "lead" -> LeadStage.Lead; "prospect" -> LeadStage.Prospect; "customer" -> LeadStage.Customer
            "partner" -> LeadStage.Partner; "inactive" -> LeadStage.Inactive; else -> null
        }
        val followUp = if (t.followUpDate.isNotBlank()) stringResource(R.string.transcribe_followup, t.followUpDate) else ""
        TranscriptDialog(t, stage?.let { stringResource(stageLabel(it)) }, onDismiss = { aiTranscript = null }, onSave = {
            scope.launch {
                val text = listOf(card.memoText, t.summary, t.transcript, followUp).filter { it.isNotBlank() }.joinToString("\n\n")
                val updated = card.copy(
                    memoText = text,
                    tags = (card.tags + t.tags.filter { it.isNotBlank() }).distinct(),
                    stage = stage?.name ?: card.stage,
                )
                repo.update(updated); original = updated; memo = updated.memoText
            }
        })
    }
    aiCheck?.let { CardCheckDialog(it) { aiCheck = null } }
    if (aiSignIn && ai != null) AiSignInDialog(ai) { aiSignIn = false }
    aiError?.let { e ->
        AlertDialog(
            onDismissRequest = { aiError = null },
            text = { Text(e.message ?: "") },
            confirmButton = { TextButton(onClick = { aiError = null }) { Text(stringResource(R.string.ok)) } },
            dismissButton = if (e.code == "resource_exhausted" && e.message?.contains("Daily") != true) ({
                TextButton(onClick = { aiError = null; onAiPack() }) { Text(stringResource(R.string.ai_buy)) }
            }) else null,
        )
    }

    if (recordMemo) {
        MemoDialog(
            card = current(),
            readMillis = -1,
            initialMemo = memo,
            dismissLabel = stringResource(R.string.cancel),
            onRetake = { recordMemo = false },
            onSave = { r ->
                val text = r.memo; val audio = r.audioPath
                recordMemo = false
                memo = text
                scope.launch {
                    var updated = current().copy(memoText = text)
                    if (audio != null) {
                        if (card.audioPath.isNotEmpty() && card.audioPath != audio) File(card.audioPath).delete()
                        updated = updated.copy(audioPath = audio)
                    }
                    repo.update(updated)
                    original = updated
                }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_card_title)) },
            text = { Text(stringResource(R.string.delete_card_text)) },
            confirmButton = {
                TextButton(onClick = { scope.launch { repo.delete(card); onBack() } }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, singleLine: Boolean = true) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        singleLine = singleLine, modifier = Modifier.fillMaxWidth(),
    )
}

/** Big, thumb-friendly buttons: Call · WhatsApp · SMS. */
@Composable
private fun ActionRow(actions: List<ContactAction>) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(start = 4.dp)) {
        actions.forEach { a ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FilledTonalIconButton(onClick = { a.run(context) }, modifier = Modifier.size(48.dp)) {
                    Icon(a.icon, stringResource(a.label))
                }
                Text(stringResource(a.label), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun LinkButton(text: String, action: ContactAction) {
    val context = LocalContext.current
    TextButton(onClick = { action.run(context) }) {
        Icon(action.icon, stringResource(action.label)); Spacer(Modifier.width(8.dp))
        Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AudioPlayer(path: String) {
    var playing by remember { mutableStateOf(false) }
    val player = remember(path) { MediaPlayer() }
    DisposableEffect(path) {
        runCatching { player.setDataSource(path); player.prepare() }
        player.setOnCompletionListener { playing = false; it.seekTo(0) }
        onDispose { player.release() }
    }
    OutlinedButton(onClick = {
        if (playing) player.pause() else player.start()
        playing = !playing
    }, modifier = Modifier.fillMaxWidth()) {
        Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null)
        Spacer(Modifier.width(8.dp))
        val secs = runCatching { player.duration / 1000 }.getOrDefault(0)
        val time = "${secs / 60}:${"%02d".format(secs % 60)}"
        Text(
            stringResource(if (playing) R.string.pause_voice_memo else R.string.play_voice_memo, time),
            fontWeight = FontWeight.Medium,
        )
    }
}

/**
 * Shares one card. Paid plans send every detail as text; the free plan sends the photo and name only.
 * Both end with a short "Scanned with Maxility Cards" line.
 */
fun shareCard(context: Context, c: CardEntity, full: Boolean) {
    val text = buildString {
        if (full) {
            listOf(c.name, c.title, c.company).filter { it.isNotEmpty() }.forEach { appendLine(it) }
            c.phones.filter { it.number.isNotBlank() }.forEach { appendLine("${it.label}: ${it.number}") }
            c.emails.forEach { appendLine(it) }
            c.websites.forEach { appendLine(it) }
            c.social.forEach { appendLine(it) }
            if (c.locations.isEmpty()) { if (c.address.isNotEmpty()) appendLine(c.address) }
            else c.locations.forEach { appendLine(it.summary()) }
            if (c.services.isNotEmpty()) appendLine(context.getString(R.string.col_services) + ": " + c.services)
            c.qrCodes.forEach { appendLine("QR: $it") }
            if (c.memoText.isNotEmpty()) { appendLine(); appendLine(context.getString(R.string.col_memo) + ": " + c.memoText) }
        } else {
            appendLine(c.name.ifEmpty { c.company })
        }
        appendLine()
        append(context.getString(R.string.share_footer))
    }.trim()
    val photos = listOf(c.imagePath, c.backImagePath).filter { it.isNotEmpty() && File(it).exists() }
        .map { Exporters.fileUri(context, File(it)) }
    val send = Intent(if (photos.size > 1) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND).apply {
        type = if (photos.isEmpty()) "text/plain" else "image/jpeg"
        putExtra(Intent.EXTRA_TEXT, text)
        when (photos.size) {
            0 -> {}
            1 -> putExtra(Intent.EXTRA_STREAM, photos[0])
            else -> putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(photos))
        }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share_card)))
}

/** Round quick buttons under the name: call, WhatsApp, email, website, map (only those available). */
@Composable
private fun QuickActions(card: CardEntity, region: String) {
    val context = LocalContext.current
    val phone = card.phones.firstOrNull { it.number.isNotBlank() }?.number
    val actions = buildList {
        if (phone != null) addAll(ContactActions.forPhone(phone, region).take(2)) // Call, WhatsApp
        card.emails.firstOrNull()?.let { addAll(ContactActions.forEmail(it)) }
        card.websites.firstOrNull()?.let { w ->
            add(ContactAction(R.string.website, Icons.Filled.Language) { ContactActions.web(it, w) })
        }
        if (card.address.isNotBlank()) addAll(ContactActions.forAddress(card.address))
    }
    if (actions.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        actions.forEach { a ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FilledIconButton(
                    onClick = { a.run(context) }, modifier = Modifier.size(52.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Brand.Primary, contentColor = Color.White),
                ) { Icon(a.icon, stringResource(a.label)) }
                Text(stringResource(a.label), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** A location being edited: numbers as text, one per line ("Fax +971 4 880 1001"; no word = default label). */
internal data class SiteDraft(val name: String, val address: String, val phones: String) {
    fun toLocation(defaultLabel: String) = com.maxility.cards.data.Location(
        name.trim(), address.trim(),
        phones.lines().map { it.trim() }.filter { it.any { c -> c.isDigit() } }.map { line ->
            val m = Regex("""^([\p{L}][\p{L} .]*?)[:\s]+(\+?[\d(].*)$""").find(line)
            if (m != null) Phone(m.groupValues[1].trim().trimEnd('.'), m.groupValues[2].trim()) else Phone(defaultLabel, line)
        },
    )

    companion object {
        fun of(l: com.maxility.cards.data.Location) =
            SiteDraft(l.name, l.address, l.phones.joinToString("\n") { "${it.label} ${it.number}".trim() })
    }
}
