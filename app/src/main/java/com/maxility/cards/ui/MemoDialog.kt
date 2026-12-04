package com.maxility.cards.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.maxility.cards.R
import com.maxility.cards.audio.MemoRecorder
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.LeadStage
import kotlinx.coroutines.delay
import java.io.File

/** What the after-scan pop-up hands back. */
data class MemoResult(
    val memo: String,
    val audioPath: String?,
    val tags: List<String>,
    val stage: String,
)

/** How many tag chips are shown directly; the rest are under "More…". */
private const val QUICK_TAGS = 6

/**
 * Pops up right after a scan (and from a card's page): shows what was read, lets you tag the lead,
 * record a voice note and/or type a note. Nothing records until Record is pressed.
 * [tagOptions] are the user's tags, most-used first; when null the tag section is hidden.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoDialog(
    card: CardEntity,
    readMillis: Long,
    onSave: (MemoResult) -> Unit,
    onRetake: () -> Unit,
    initialMemo: String = "",
    dismissLabel: String? = null,
    tagOptions: List<String>? = null,
    /** Shown at the top, e.g. "This card contains Chinese" after a scan. */
    notice: (@Composable () -> Unit)? = null,
    /** Fields that were corrected or look doubtful after the scan, shown to check. */
    doubtful: Set<String> = emptySet(),
    /** Extra button under the summary, e.g. "Read with AI" in the personal edition. */
    extraAction: (@Composable () -> Unit)? = null,
    /** "Scan again to improve": keeps this card and merges the next scan into it. */
    onScanAgain: (() -> Unit)? = null,
    /** Opens the review step (each field next to the zoomed photo). */
    onReview: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    var memo by remember { mutableStateOf(initialMemo) }
    var recording by remember { mutableStateOf(false) }
    var audioFile by remember { mutableStateOf<File?>(null) }
    var recordStart by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    val recorder = remember { MemoRecorder(context) }

    // Tags: start from the card's own, or the previous scan's when "keep for next scan" is on.
    var keepTags by remember { mutableStateOf(prefs.getBoolean("keepTags", false)) }
    val selectedTags = remember {
        mutableStateListOf<String>().apply {
            addAll(card.tags)
            if (tagOptions != null && keepTags && card.tags.isEmpty()) {
                addAll(prefs.getString("lastTags", "").orEmpty().split('\n').filter { it.isNotBlank() })
            }
        }
    }
    var stage by remember {
        mutableStateOf(card.stage.ifEmpty { if (tagOptions != null && keepTags) prefs.getString("lastStage", "").orEmpty() else "" })
    }

    fun startRecording() {
        error = null
        runCatching {
            audioFile?.delete()
            audioFile = recorder.start(File(context.filesDir, "cards"))
            recordStart = System.currentTimeMillis()
            recording = true
        }.onFailure { error = context.getString(R.string.recording_failed, it.message.orEmpty()) }
    }

    fun stopRecording() {
        if (recording) { audioFile = recorder.stop(); recording = false }
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else error = context.getString(R.string.mic_needed_memo)
    }

    fun toggleRecording() {
        if (recording) { stopRecording(); return }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startRecording()
        } else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    LaunchedEffect(recording) {
        while (recording) { elapsed = System.currentTimeMillis() - recordStart; delay(250) }
    }
    DisposableEffect(Unit) { onDispose { recorder.stop() } }

    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = false),
        title = {
            Column {
                Text(card.name.ifEmpty { stringResource(R.string.card_saved) }, fontWeight = FontWeight.Bold)
                val sub = listOf(card.title, card.company).filter { it.isNotEmpty() }.joinToString(" · ")
                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodyMedium)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                notice?.let { it(); Spacer(Modifier.height(12.dp)) }
                if (readMillis >= 0) {
                    ExtractedSummary(card, readMillis, doubtful)
                    onReview?.let { review ->
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = review) {
                            Icon(Icons.Filled.Check, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.review_button))
                        }
                    }
                    extraAction?.let { Spacer(Modifier.height(8.dp)); it() }
                    onScanAgain?.let { again ->
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { stopRecording(); audioFile?.delete(); again() }) {
                            Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.scan_again_improve))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                if (tagOptions != null) {
                    TagPicker(
                        options = tagOptions,
                        selected = selectedTags,
                        stage = stage,
                        onStage = { stage = it },
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = keepTags, onCheckedChange = { keepTags = it; prefs.edit().putBoolean("keepTags", it).apply() })
                        Text(stringResource(R.string.keep_tags_next), style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(12.dp))
                }

                // Voice note: idle until Record is pressed (never records the conversation by surprise).
                Text(stringResource(R.string.voice_memo), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledIconButton(
                        onClick = ::toggleRecording,
                        modifier = Modifier.size(52.dp),
                        colors = if (recording) IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ) else IconButtonDefaults.filledIconButtonColors(),
                    ) { Icon(if (recording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = stringResource(R.string.record)) }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        when {
                            recording -> stringResource(R.string.recording_time, "${elapsed / 60000}:${"%02d".format((elapsed / 1000) % 60)}")
                            audioFile != null -> stringResource(R.string.voice_recorded)
                            else -> stringResource(R.string.tap_mic)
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
                    value = memo,
                    onValueChange = { memo = it },
                    label = { Text(stringResource(R.string.note)) },
                    placeholder = { Text(stringResource(R.string.note_hint)) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                stopRecording()
                val tags = selectedTags.toList()
                if (tagOptions != null) {
                    prefs.edit().putString("lastTags", tags.joinToString("\n")).putString("lastStage", stage).apply()
                }
                onSave(MemoResult(memo.trim(), audioFile?.takeIf { it.exists() && it.length() > 0 }?.absolutePath, tags, stage))
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = { stopRecording(); audioFile?.delete(); onRetake() }) {
                Text(dismissLabel ?: stringResource(R.string.retake))
            }
        },
    )
}

/** Quick tag chips (most used first), "More…" for the rest, "+ New tag", and the lead stage. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagPicker(
    options: List<String>,
    selected: MutableList<String>,
    stage: String,
    onStage: (String) -> Unit,
) {
    // Tags already on the card but not among the options are shown first.
    val all = remember(options) { mutableStateListOf<String>().apply { addAll(selected.filter { it !in options }); addAll(options) } }
    var showStageMenu by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var newTag by remember { mutableStateOf("") }

    fun toggle(t: String) { if (t in selected) selected.remove(t) else selected.add(t) }
    fun addNew() {
        val t = newTag.trim()
        if (t.isNotEmpty()) {
            if (all.none { it.equals(t, ignoreCase = true) }) all.add(0, t)
            val existing = all.first { it.equals(t, ignoreCase = true) }
            if (existing !in selected) selected.add(existing)
        }
        newTag = ""; adding = false
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.col_tags), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Box {
            OutlinedButton(onClick = { showStageMenu = true }) {
                Text(LeadStage.of(stage)?.let { stringResource(stageLabel(it)) } ?: stringResource(R.string.col_stage))
                Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp))
            }
            DropdownMenu(expanded = showStageMenu, onDismissRequest = { showStageMenu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.stage_none)) }, onClick = { onStage(""); showStageMenu = false })
                LeadStage.entries.forEach { st ->
                    DropdownMenuItem(
                        text = { Text(stringResource(stageLabel(st))) },
                        trailingIcon = { if (stage == st.name) Icon(Icons.Filled.Check, null) },
                        onClick = { onStage(st.name); showStageMenu = false },
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    val quick = all.take(QUICK_TAGS)
    val rest = all.drop(QUICK_TAGS)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        quick.forEach { t ->
            FilterChip(selected = t in selected, onClick = { toggle(t) }, label = { Text(t) })
        }
        if (rest.isNotEmpty()) Box {
            AssistChip(
                onClick = { showMore = true },
                label = { Text(stringResource(R.string.tag_more)) },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp)) },
            )
            DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                rest.forEach { t ->
                    DropdownMenuItem(
                        text = { Text(t) },
                        leadingIcon = { Checkbox(checked = t in selected, onCheckedChange = null) },
                        onClick = { toggle(t) },
                    )
                }
            }
        }
        if (!adding) AssistChip(
            onClick = { adding = true },
            label = { Text(stringResource(R.string.tag_new)) },
            leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)) },
        )
    }
    if (adding) {
        OutlinedTextField(
            value = newTag,
            onValueChange = { newTag = it },
            singleLine = true,
            placeholder = { Text(stringResource(R.string.add_tag_hint)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { addNew() }),
            trailingIcon = { TextButton(onClick = ::addNew) { Text(stringResource(R.string.ok)) } },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ExtractedSummary(card: CardEntity, readMillis: Long, doubtful: Set<String> = emptySet()) {
    // Rows to check (corrected or doubtful) are marked; tap the card later to fix them.
    val rows = buildList {
        card.phones.forEach { add("${it.label}: ${it.number}" to ("phones" in doubtful)) }
        card.emails.forEach { add(it to ("emails" in doubtful)) }
        card.websites.forEach { add(it to false) }
        if (card.companyGroup.isNotBlank()) add(card.companyGroup to false)
        card.qrCodes.forEach { add(("QR: " + if (it.length > 60) it.take(60) + "…" else it) to false) }
    }
    Column {
        rows.forEach { (t, check) ->
            Text(
                if (check) "⚠ $t" else t, style = MaterialTheme.typography.bodySmall,
                color = if (check) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color.Unspecified,
            )
        }
        if (doubtful.isNotEmpty()) Text(stringResource(R.string.scan_check_marked), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        val counts = remember(card.id, card.rawText, card.phones, card.emails, card.websites) {
            com.maxility.cards.scan.CardParser.countCheck(card.rawText, card.phones.map { it.number }, card.emails, card.websites)
        }
        counts.forEach { c ->
            Text(
                "⚠ " + when (c.field) {
                    "phones" -> stringResource(R.string.review_count_phones, c.seen, c.read)
                    "emails" -> stringResource(R.string.review_count_emails, c.seen, c.read)
                    else -> stringResource(R.string.review_count_websites, c.seen, c.read)
                },
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error,
            )
        }
        if (rows.isEmpty()) Text(stringResource(R.string.no_details_found), style = MaterialTheme.typography.bodySmall)
        Text(
            stringResource(R.string.read_in, "%.1f".format(readMillis / 1000.0)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Tags used on saved cards, most used first; defaults (Hot, Warm, Cold) when there are none yet. */
fun tagSuggestions(cards: List<CardEntity>, defaults: List<String>): List<String> {
    val counts = cards.flatMap { it.tags }.groupingBy { it }.eachCount()
    val used = counts.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase() }).map { it.key }
    return (used + defaults.filter { d -> used.none { it.equals(d, ignoreCase = true) } })
}
