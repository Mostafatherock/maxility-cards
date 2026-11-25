package com.maxility.cards.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.maxility.cards.audio.MemoRecorder
import com.maxility.cards.audio.SpeechTranscriber
import com.maxility.cards.data.CardEntity
import kotlinx.coroutines.delay
import java.io.File

private enum class MemoMode(val label: String) { Text("Speak → text"), Audio("Keep voice file") }

/** Speech-to-text language. null tag = the phone's language. */
private enum class MemoLanguage(val label: String, val tag: String?) {
    Auto("Phone default", null), English("English", "en-US"), Arabic("العربية", "ar-AE")
}

/**
 * Pops up right after a scan: shows what was read and lets you dictate a note (converted to
 * text) or keep a voice recording. "OK" saves everything.
 */
@Composable
fun MemoDialog(
    card: CardEntity,
    readMillis: Long,
    onSave: (memoText: String, audioPath: String?) -> Unit,
    onRetake: () -> Unit,
    initialMemo: String = "",
    dismissLabel: String = "Retake",
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    var mode by remember { mutableStateOf(MemoMode.valueOf(prefs.getString("memoMode", MemoMode.Text.name)!!)) }
    var language by remember {
        mutableStateOf(MemoLanguage.entries.firstOrNull { it.name == prefs.getString("memoLang", null) } ?: MemoLanguage.Auto)
    }
    var memo by remember { mutableStateOf(initialMemo) }
    var partial by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var audioFile by remember { mutableStateOf<File?>(null) }
    var recordStart by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }

    val transcriber = remember {
        SpeechTranscriber(
            context,
            onText = { committed, p -> memo = committed; partial = p },
            onListeningChanged = { listening = it },
            onError = { error = it },
        )
    }
    val recorder = remember { MemoRecorder(context) }

    fun startCurrentMode() {
        error = null
        when (mode) {
            MemoMode.Text -> transcriber.start(memo, language.tag)
            MemoMode.Audio -> runCatching {
                audioFile?.delete()
                audioFile = recorder.start(File(context.filesDir, "cards"))
                recordStart = System.currentTimeMillis()
                recording = true
            }.onFailure { error = "Couldn't start recording: ${it.message}" }
        }
    }

    fun stopAll() {
        if (listening) {
            transcriber.stop()
            if (partial.isNotBlank()) { memo = (memo + " " + partial).trim(); partial = "" }
        }
        if (recording) { audioFile = recorder.stop(); recording = false }
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCurrentMode() else error = "Microphone permission is needed for voice memos."
    }

    fun toggle() {
        if (listening || recording) { stopAll(); return }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startCurrentMode()
        } else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    // Start listening as soon as the pop-up appears, so you can just talk.
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startCurrentMode()
        }
    }
    LaunchedEffect(recording) {
        while (recording) { elapsed = System.currentTimeMillis() - recordStart; delay(250) }
    }
    DisposableEffect(Unit) { onDispose { transcriber.stop(); recorder.stop() } }

    val busy = listening || recording

    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = false),
        title = {
            Column {
                Text(card.name.ifEmpty { "Card saved" }, fontWeight = FontWeight.Bold)
                val sub = listOf(card.title, card.company).filter { it.isNotEmpty() }.joinToString(" · ")
                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodyMedium)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (readMillis >= 0) {
                    ExtractedSummary(card, readMillis)
                    Spacer(Modifier.height(16.dp))
                }
                Text("Add a memo", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    MemoMode.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = mode == m,
                            onClick = {
                                if (mode != m) {
                                    stopAll(); mode = m
                                    prefs.edit().putString("memoMode", m.name).apply()
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(i, MemoMode.entries.size),
                        ) { Text(m.label, style = MaterialTheme.typography.labelMedium) }
                    }
                }
                if (mode == MemoMode.Text) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MemoLanguage.entries.forEach { l ->
                            FilterChip(
                                selected = language == l,
                                onClick = {
                                    if (language != l) {
                                        val wasListening = listening
                                        stopAll()
                                        language = l
                                        prefs.edit().putString("memoLang", l.name).apply()
                                        if (wasListening) transcriber.start(memo, l.tag)
                                    }
                                },
                                label = { Text(l.label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val pulse = rememberInfiniteTransition(label = "pulse").animateFloat(
                        1f, 1.15f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "scale",
                    )
                    FilledIconButton(
                        onClick = ::toggle,
                        modifier = Modifier.size(56.dp).scale(if (busy) pulse.value else 1f),
                        colors = if (busy) IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFD32F2F))
                        else IconButtonDefaults.filledIconButtonColors(),
                    ) { Icon(if (busy) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = "Record") }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        when {
                            listening -> "Listening… talk naturally, tap ■ when done"
                            recording -> "Recording ${elapsed / 60000}:${"%02d".format((elapsed / 1000) % 60)}"
                            mode == MemoMode.Audio && audioFile != null -> "Voice memo recorded ✓ (tap to redo)"
                            else -> "Tap the mic to start"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = if (partial.isEmpty()) memo else (memo + " " + partial).trim(),
                    onValueChange = { if (!listening) memo = it },
                    label = { Text("Note") },
                    placeholder = { Text("Met at…, interested in…, follow up on…") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                stopAll()
                onSave(memo.trim(), audioFile?.takeIf { it.exists() && it.length() > 0 }?.absolutePath)
            }) { Text("OK") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { stopAll(); audioFile?.delete(); onRetake() }) { Text(dismissLabel) }
            }
        },
    )
}

@Composable
private fun ExtractedSummary(card: CardEntity, readMillis: Long) {
    val rows = buildList {
        card.phones.forEach { add("${it.label}: ${it.number}") }
        card.emails.forEach { add(it) }
        card.websites.forEach { add(it) }
        card.qrCodes.forEach { add("QR: " + if (it.length > 60) it.take(60) + "…" else it) }
    }
    Column {
        rows.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (rows.isEmpty()) Text("No contact details found. You can edit after saving.", style = MaterialTheme.typography.bodySmall)
        Text(
            "Read in %.1f s".format(readMillis / 1000.0),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
