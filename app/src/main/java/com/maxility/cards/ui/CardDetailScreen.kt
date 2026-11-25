package com.maxility.cards.ui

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
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.CardRepository
import com.maxility.cards.data.CustomField
import com.maxility.cards.data.Phone
import com.maxility.cards.data.trimTrailingBlanks
import com.maxility.cards.util.ContactAction
import com.maxility.cards.util.ContactActions
import com.maxility.cards.util.Exporters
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
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<CardEntity?>(null) }
    LaunchedEffect(id) { original = repo.get(id) }
    val customFields by remember { repo.observeCustomFields() }.collectAsState(initial = emptyList())
    val projects by remember { repo.observeProjects() }.collectAsState(initial = emptyList())
    val card = original ?: return

    var name by remember(card.id) { mutableStateOf(card.name) }
    var title by remember(card.id) { mutableStateOf(card.title) }
    var company by remember(card.id) { mutableStateOf(card.company) }
    val defaultLabel = stringResource(R.string.phone_label_default)
    val phones = remember(card.id) {
        mutableStateListOf<Phone>().apply {
            addAll(card.phones)
            while (size < CardEntity.MAX_PHONES) add(Phone(defaultLabel, ""))
        }
    }
    var emails by remember(card.id) { mutableStateOf(card.emails.joinToString("\n")) }
    var websites by remember(card.id) { mutableStateOf(card.websites.joinToString("\n")) }
    var social by remember(card.id) { mutableStateOf(card.social.joinToString("\n")) }
    var address by remember(card.id) { mutableStateOf(card.address) }
    var memo by remember(card.id) { mutableStateOf(card.memoText) }
    var services by remember(card.id) { mutableStateOf(card.services) }
    var otherInfo by remember(card.id) { mutableStateOf(card.otherInfo) }
    var stage by remember(card.id) { mutableStateOf(card.stage) }
    val tags = remember(card.id) { mutableStateListOf<String>().apply { addAll(card.tags) } }
    var newTag by remember(card.id) { mutableStateOf("") }
    // Contact photo: picked from the gallery, saved straight away.
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = savePhoto(context, uri, card.id) ?: return@launch
            if (card.photoPath.isNotEmpty() && card.photoPath != path) File(card.photoPath).delete()
            val updated = card.copy(photoPath = path)
            repo.update(updated); original = updated
        }
    }
    val custom = remember(card.id) { mutableStateMapOf<Long, String>().apply { putAll(card.customValues) } }
    var showPhoto by remember { mutableStateOf<String?>(null) }
    var recordMemo by remember { mutableStateOf(false) }
    var pickingProject by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val projectName = projects.firstOrNull { it.project.id == card.projectId }?.project?.name

    fun lines(s: String) = s.lines().map { it.trim() }.filter { it.isNotEmpty() }
    fun current() = card.copy(
        name = name.trim(), title = title.trim(), company = company.trim(),
        phones = phones.map { it.copy(number = it.number.trim()) }.trimTrailingBlanks(),
        emails = lines(emails), websites = lines(websites), social = lines(social), address = address.trim(),
        memoText = memo.trim(), services = services.trim(), otherInfo = otherInfo.trim(),
        customValues = custom.filterValues { it.isNotBlank() }.mapValues { it.value.trim() },
        stage = stage, tags = tags.toList(),
    )
    val dirty = current() != card

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(name.ifEmpty { stringResource(R.string.card) }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                    IconButton(onClick = { shareCard(context, current(), fullShare) }) {
                        Icon(Icons.Filled.Share, stringResource(R.string.share))
                    }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header: photo (tap to change), name, title, company, quick actions.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    Avatar(current(), 96.dp, Modifier.clickable {
                        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    })
                    Icon(
                        Icons.Filled.PhotoCamera, stringResource(R.string.change_photo),
                        tint = Color.White,
                        modifier = Modifier.align(Alignment.BottomEnd).size(30.dp).clip(CircleShape)
                            .background(Brand.Primary).padding(6.dp),
                    )
                }
                if (card.photoPath.isNotEmpty()) {
                    TextButton(onClick = {
                        scope.launch {
                            File(card.photoPath).delete()
                            val updated = card.copy(photoPath = ""); repo.update(updated); original = updated
                        }
                    }) { Text(stringResource(R.string.remove_photo), style = MaterialTheme.typography.labelSmall) }
                } else Spacer(Modifier.height(8.dp))
                Text(name.ifEmpty { stringResource(R.string.unnamed_card) }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                if (title.isNotEmpty()) Text(title, color = MaterialTheme.colorScheme.outline, textAlign = TextAlign.Center)
                if (company.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        company, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                QuickActions(current(), phoneRegion)
            }

            // Lead stage (tap again to clear) and tags.
            Text(stringResource(R.string.col_stage), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LeadStage.entries.forEach { st ->
                    FilterChip(
                        selected = stage == st.name,
                        onClick = { stage = if (stage == st.name) "" else st.name },
                        label = { Text(stringResource(stageLabel(st))) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = stageColor(st).copy(alpha = 0.18f), selectedLabelColor = stageColor(st),
                        ),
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

            val sides = listOf(R.string.front to card.imagePath, R.string.back_side to card.backImagePath)
                .filter { it.second.isNotEmpty() }
            sides.forEach { (side, path) ->
                if (sides.size > 1) Text(stringResource(side), style = MaterialTheme.typography.labelMedium)
                AsyncImage(
                    model = File(path), contentDescription = stringResource(R.string.photo_tap_to_enlarge),
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showPhoto = path },
                )
            }

            OutlinedButton(onClick = { pickingProject = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Folder, null); Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.project_label, projectName ?: stringResource(R.string.no_project)),
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(stringResource(R.string.change), color = MaterialTheme.colorScheme.primary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { Exporters.addToContacts(context, current()) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.PersonAdd, null); Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.add_to_contacts), maxLines = 1)
                }
                OutlinedButton(onClick = onScanNext, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.PhotoCamera, null); Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.scan_next), maxLines = 1)
                }
            }

            if (card.audioPath.isNotEmpty() && File(card.audioPath).exists()) AudioPlayer(card.audioPath)

            OutlinedButton(onClick = { recordMemo = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Mic, null); Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(
                        if (card.audioPath.isEmpty() && card.memoText.isEmpty()) R.string.record_memo else R.string.add_to_memo
                    )
                )
            }
            Field(stringResource(R.string.col_memo), memo, { memo = it }, singleLine = false)
            HorizontalDivider()
            Field(stringResource(R.string.col_name), name, { name = it })
            Field(stringResource(R.string.col_title), title, { title = it })
            Field(stringResource(R.string.col_company), company, { company = it })

            Text(stringResource(R.string.phones_header, CardEntity.MAX_PHONES), style = MaterialTheme.typography.titleSmall)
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
                if (p.number.isNotBlank()) ActionRow(ContactActions.forPhone(p.number, phoneRegion))
            }

            Field(stringResource(R.string.emails_one_per_line), emails, { emails = it }, singleLine = false)
            lines(emails).forEach { e -> LinkButton(e, ContactActions.forEmail(e).first()) }

            Field(stringResource(R.string.websites_one_per_line), websites, { websites = it }, singleLine = false)
            lines(websites).forEach { w -> LinkButton(w, ContactActions.forWeb(w).first()) }

            Field(stringResource(R.string.social_one_per_line), social, { social = it }, singleLine = false)
            lines(social).forEach { s ->
                val actions = ContactActions.forSocial(s)
                if (actions.size == 1) {
                    LinkButton("${stringResource(ContactActions.platformName(s))} · ${s.substringAfter("://")}", actions[0])
                } else {
                    Text(s, style = MaterialTheme.typography.bodyMedium)
                    ActionRow(actions)
                }
            }

            Field(stringResource(R.string.col_address), address, { address = it }, singleLine = false)
            if (address.isNotBlank()) LinkButton(stringResource(R.string.open_in_maps), ContactActions.forAddress(address).first())

            Field(stringResource(R.string.col_services), services, { services = it }, singleLine = false)

            customFields.forEach { f: CustomField ->
                Field(f.name, custom[f.id].orEmpty(), { custom[f.id] = it }, singleLine = false)
            }

            Field(stringResource(R.string.col_other_info), otherInfo, { otherInfo = it }, singleLine = false)

            if (card.qrCodes.isNotEmpty()) {
                Text(stringResource(R.string.qr_codes), style = MaterialTheme.typography.titleSmall)
                card.qrCodes.forEach { q ->
                    if (q.startsWith("http", ignoreCase = true) || q.startsWith("www.", ignoreCase = true)) {
                        LinkButton(q, ContactActions.forWeb(q).first())
                    } else {
                        Text(q, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (card.rawText.isNotEmpty()) {
                var showRaw by remember { mutableStateOf(false) }
                TextButton(onClick = { showRaw = !showRaw }) {
                    Text(stringResource(if (showRaw) R.string.hide_raw_text else R.string.show_raw_text))
                }
                if (showRaw) Text(card.rawText, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = { scope.launch { val c = current(); repo.update(c); original = c } },
                enabled = dirty,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(if (dirty) R.string.save_changes else R.string.saved)) }
            Spacer(Modifier.height(24.dp))
        }
    }

    showPhoto?.let { path ->
        Dialog(onDismissRequest = { showPhoto = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { showPhoto = null }, contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = File(path), contentDescription = stringResource(R.string.card_photo),
                    contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
                )
            }
        }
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

    if (recordMemo) {
        MemoDialog(
            card = current(),
            readMillis = -1,
            initialMemo = memo,
            dismissLabel = stringResource(R.string.cancel),
            onRetake = { recordMemo = false },
            onSave = { text, audio ->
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
            if (c.address.isNotEmpty()) appendLine(c.address)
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

/** Copies a picked picture into app storage, shrunk to at most 512 px. Returns its path. */
private suspend fun savePhoto(context: Context, uri: android.net.Uri, cardId: Long): String? = withContext(Dispatchers.IO) {
    runCatching {
        val src = context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it) } ?: return@runCatching null
        val scale = 512f / maxOf(src.width, src.height)
        val bmp = if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true) else src
        val dir = File(context.filesDir, "cards").apply { mkdirs() }
        val file = File(dir, "photo_${cardId}_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }
        file.absolutePath
    }.getOrNull()
}
