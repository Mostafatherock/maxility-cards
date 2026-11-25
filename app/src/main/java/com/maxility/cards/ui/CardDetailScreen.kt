package com.maxility.cards.ui

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.CardRepository
import com.maxility.cards.data.Phone
import com.maxility.cards.data.trimTrailingBlanks
import com.maxility.cards.util.Exporters
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailScreen(repo: CardRepository, id: Long, onBack: () -> Unit, onScanNext: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<CardEntity?>(null) }
    LaunchedEffect(id) { original = repo.get(id) }
    val card = original ?: return

    var name by remember(card.id) { mutableStateOf(card.name) }
    var title by remember(card.id) { mutableStateOf(card.title) }
    var company by remember(card.id) { mutableStateOf(card.company) }
    val phones = remember(card.id) {
        mutableStateListOf<Phone>().apply {
            addAll(card.phones)
            while (size < CardEntity.MAX_PHONES) add(Phone("Phone", ""))
        }
    }
    var emails by remember(card.id) { mutableStateOf(card.emails.joinToString("\n")) }
    var websites by remember(card.id) { mutableStateOf(card.websites.joinToString("\n")) }
    var address by remember(card.id) { mutableStateOf(card.address) }
    var memo by remember(card.id) { mutableStateOf(card.memoText) }
    var services by remember(card.id) { mutableStateOf(card.services) }
    var showPhoto by remember { mutableStateOf<String?>(null) }
    var recordMemo by remember { mutableStateOf(false) }
    var pickingProject by remember { mutableStateOf(false) }
    val projects by remember { repo.observeProjects() }.collectAsState(initial = emptyList())
    val projectName = projects.firstOrNull { it.project.id == card.projectId }?.project?.name
    var confirmDelete by remember { mutableStateOf(false) }

    fun lines(s: String) = s.lines().map { it.trim() }.filter { it.isNotEmpty() }
    fun current() = card.copy(
        name = name.trim(), title = title.trim(), company = company.trim(),
        phones = phones.map { it.copy(number = it.number.trim()) }.trimTrailingBlanks(),
        emails = lines(emails), websites = lines(websites), address = address.trim(), memoText = memo.trim(),
        services = services.trim(),
    )
    val dirty = current() != card

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(name.ifEmpty { "Card" }) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = {
                        val photos = listOf(card.imagePath, card.backImagePath).filter { it.isNotEmpty() }
                            .map { Exporters.fileUri(context, File(it)) }
                        val send = Intent(if (photos.size > 1) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND).apply {
                            type = if (photos.isEmpty()) "text/plain" else "image/jpeg"
                            putExtra(Intent.EXTRA_TEXT, shareText(current()))
                            when (photos.size) {
                                0 -> {}
                                1 -> putExtra(Intent.EXTRA_STREAM, photos[0])
                                else -> putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(photos))
                            }
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(send, "Share card"))
                    }) { Icon(Icons.Filled.Share, "Share") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            listOf("Front" to card.imagePath, "Back" to card.backImagePath).filter { it.second.isNotEmpty() }.forEach { (side, path) ->
                if (card.backImagePath.isNotEmpty()) Text(side, style = MaterialTheme.typography.labelMedium)
                AsyncImage(
                    model = File(path), contentDescription = "$side of card (tap to enlarge)",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showPhoto = path },
                )
            }

            // Project (event folder) this card belongs to.
            OutlinedButton(onClick = { pickingProject = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Folder, null); Spacer(Modifier.width(8.dp))
                Text("Project: " + (projectName ?: "No project"), modifier = Modifier.weight(1f))
                Text("Change", color = MaterialTheme.colorScheme.primary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { Exporters.addToContacts(context, current()) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.PersonAdd, null); Spacer(Modifier.width(6.dp)); Text("Add to contacts")
                }
                OutlinedButton(onClick = onScanNext, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.PhotoCamera, null); Spacer(Modifier.width(6.dp)); Text("Scan next")
                }
            }

            if (card.audioPath.isNotEmpty() && File(card.audioPath).exists()) AudioPlayer(card.audioPath)

            OutlinedButton(onClick = { recordMemo = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Mic, null); Spacer(Modifier.width(6.dp))
                Text(if (card.audioPath.isEmpty() && card.memoText.isEmpty()) "Record a memo" else "Add to memo / re-record")
            }
            Field("Memo", memo, { memo = it }, singleLine = false)
            HorizontalDivider()
            Field("Name", name, { name = it })
            Field("Title", title, { title = it })
            Field("Company", company, { company = it })

            Text("Phones (up to ${CardEntity.MAX_PHONES})", style = MaterialTheme.typography.titleSmall)
            phones.forEachIndexed { i, p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = p.label, onValueChange = { phones[i] = p.copy(label = it) },
                        label = { Text("Label") }, singleLine = true, modifier = Modifier.width(110.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = p.number, onValueChange = { phones[i] = p.copy(number = it) },
                        label = { Text("Number") }, singleLine = true, modifier = Modifier.weight(1f),
                    )
                    if (p.number.isNotBlank()) {
                        IconButton(onClick = {
                            Exporters.open(context, Uri.parse("tel:" + p.number.filter { it.isDigit() || it == '+' }), Intent.ACTION_DIAL)
                        }) { Icon(Icons.Filled.Call, "Call") }
                    }
                }
            }

            Field("Emails (one per line)", emails, { emails = it }, singleLine = false)
            lines(emails).forEach { e ->
                LinkRow(Icons.Filled.Email, e) { Exporters.open(context, Uri.parse("mailto:$e"), Intent.ACTION_SENDTO) }
            }
            Field("Websites (one per line)", websites, { websites = it }, singleLine = false)
            lines(websites).forEach { w -> LinkRow(Icons.AutoMirrored.Filled.OpenInNew, w) { Exporters.open(context, Exporters.webUri(w)) } }
            Field("Address", address, { address = it }, singleLine = false)
            Field("Services provided", services, { services = it }, singleLine = false)

            if (card.qrCodes.isNotEmpty()) {
                Text("QR codes", style = MaterialTheme.typography.titleSmall)
                card.qrCodes.forEach { q ->
                    if (q.startsWith("http", ignoreCase = true) || q.startsWith("www.", ignoreCase = true)) {
                        LinkRow(Icons.AutoMirrored.Filled.OpenInNew, q) { Exporters.open(context, Exporters.webUri(q)) }
                    } else {
                        Text(q, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (card.rawText.isNotEmpty()) {
                var showRaw by remember { mutableStateOf(false) }
                TextButton(onClick = { showRaw = !showRaw }) { Text(if (showRaw) "Hide text read from card" else "Show all text read from card") }
                if (showRaw) Text(card.rawText, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = { scope.launch { val c = current(); repo.update(c); original = c } },
                enabled = dirty,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (dirty) "Save changes" else "Saved") }
            Spacer(Modifier.height(24.dp))
        }
    }

    showPhoto?.let { path ->
        Dialog(onDismissRequest = { showPhoto = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { showPhoto = null }, contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = File(path), contentDescription = "Card photo",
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
            title = "Move card to",
            projects = projects,
            current = card.projectId,
            onDismiss = { pickingProject = false },
            onPick = { pickingProject = false; assign(it) },
            onCreate = { name -> pickingProject = false; scope.launch { assign(repo.createProject(name)) } },
        )
    }

    if (recordMemo) {
        MemoDialog(
            card = current(),
            readMillis = -1,
            initialMemo = memo,
            dismissLabel = "Cancel",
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
            title = { Text("Delete this card?") },
            text = { Text("The photo, data and memo will be removed.") },
            confirmButton = {
                TextButton(onClick = { scope.launch { repo.delete(card); onBack() } }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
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

@Composable
private fun LinkRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(icon, null); Spacer(Modifier.width(8.dp)); Text(text, maxLines = 2)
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
        Text((if (playing) "Pause" else "Play") + " voice memo (${secs / 60}:${"%02d".format(secs % 60)})", fontWeight = FontWeight.Medium)
    }
}

private fun shareText(c: CardEntity) = buildString {
    listOf(c.name, c.title, c.company).filter { it.isNotEmpty() }.forEach { appendLine(it) }
    c.phones.filter { it.number.isNotBlank() }.forEach { appendLine("${it.label}: ${it.number}") }
    c.emails.forEach { appendLine(it) }
    c.websites.forEach { appendLine(it) }
    if (c.address.isNotEmpty()) appendLine(c.address)
    if (c.services.isNotEmpty()) appendLine("Services: ${c.services}")
    c.qrCodes.forEach { appendLine("QR: $it") }
    if (c.memoText.isNotEmpty()) { appendLine(); appendLine("Note: ${c.memoText}") }
}.trim()
