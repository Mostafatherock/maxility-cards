package com.maxility.cards.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.billing.PlayBilling
import com.maxility.cards.ui.SectionBox
import com.maxility.cards.ui.InfoButton
import com.maxility.cards.ui.SmallChip
import com.maxility.cards.ui.findActivity
import kotlinx.coroutines.launch
import kotlin.math.ceil

// ---------- sign-in ----------

/** "Sign in for AI features": email link (main way) or Google (optional). */
@Composable
fun AiSignInDialog(ai: AiService, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(ai.signedIn) { if (ai.signedIn) onDismiss() }
    val sentTo = ai.linkSentTo

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_sign_in_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (sentTo != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Email, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.ai_link_sent, sentTo))
                    }
                    TextButton(onClick = { ai.cancelLink() }) { Text(stringResource(R.string.ai_use_other_email)) }
                } else {
                    Text(stringResource(R.string.ai_sign_in_text), style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = email, onValueChange = { email = it; error = null },
                        label = { Text(stringResource(R.string.ai_email)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            busy = true
                            scope.launch {
                                runCatching { ai.sendSignInLink(email) }.onFailure { error = it.message }
                                busy = false
                            }
                        },
                        enabled = !busy && email.contains("@") && email.contains("."),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.ai_send_link)) }
                    OutlinedButton(
                        onClick = {
                            val activity = context.findActivity() ?: return@OutlinedButton
                            busy = true
                            scope.launch {
                                runCatching { ai.signInWithGoogle(activity) }.onFailure { e -> if (e is AiException) error = e.message }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.ai_continue_google)) }
                }
                if (busy) CircularProgressIndicator(Modifier.size(24.dp).align(Alignment.CenterHorizontally))
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Shown when a sign-in link is opened: finishes sign-in, asking for the email if it was opened on another phone. */
@Composable
fun AiCompleteSignIn(ai: AiService, link: Uri, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var needEmail by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(link) {
        runCatching { ai.completeSignIn(link) }
            .onSuccess { onDone() }
            .onFailure { e -> if (e is AiException && e.code == "needs-email") needEmail = true else { error = e.message; needEmail = true } }
    }
    if (needEmail) AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.ai_sign_in_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.ai_enter_email_for_link))
                OutlinedTextField(
                    value = email, onValueChange = { email = it }, singleLine = true,
                    label = { Text(stringResource(R.string.ai_email)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch { runCatching { ai.completeSignIn(link, email) }.onSuccess { onDone() }.onFailure { error = it.message } }
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.cancel)) } },
    )
}

// ---------- AI Pack ----------

private const val PER_PACK_R = 30
private const val VOICE_PER_R = 5
private const val MAX_PACKS = 10

/**
 * Buy researches and voice notes: two sliders (0–100 each), rule 1 research = 5 voice notes, a pack holds
 * 30 researches or 150 voice notes. The price goes up in whole packs; room left in the last pack is added as
 * voice notes. The server checks the same rules (server/functions/src/ledger.ts).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiPackScreen(ai: AiService, billing: PlayBilling?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var researches by remember { mutableIntStateOf(20) }
    var voice by remember { mutableIntStateOf(50) }
    var signIn by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val before = remember { ai.balance }
    LaunchedEffect(Unit) { ai.refreshBalance() }
    LaunchedEffect(ai.balance) {
        val b = ai.balance; val old = before
        if (b != null && old != null && (b.researches > old.researches || b.voiceNotes > old.voiceNotes)) {
            Toast.makeText(context, R.string.ai_pack_added, Toast.LENGTH_LONG).show()
        }
    }

    val units = researches * VOICE_PER_R + voice
    val perPack = PER_PACK_R * VOICE_PER_R
    val packs = maxOf(1, ceil(units / perPack.toDouble()).toInt())
    val extraVoice = packs * perPack - units
    val price = billing?.aiPrices?.get(packs) ?: "$" + "%.2f".format(4.99 * packs)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ai_pack_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ai.balance?.let { b ->
                SectionBox {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.ai_balance_title), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.ai_balance, b.researches, b.voiceNotes), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Text(stringResource(R.string.ai_pack_detail), style = MaterialTheme.typography.bodyLarge)
            SectionBox {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.ai_pack_researches), style = MaterialTheme.typography.titleSmall)
                        InfoButton(stringResource(R.string.ai_pack_researches), stringResource(R.string.info_research))
                        Spacer(Modifier.weight(1f))
                        Text("$researches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Slider(value = researches.toFloat(), onValueChange = { researches = it.toInt() }, valueRange = 0f..100f, steps = 99)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.ai_pack_voice), style = MaterialTheme.typography.titleSmall)
                        InfoButton(stringResource(R.string.ai_pack_voice), stringResource(R.string.info_voice))
                        Spacer(Modifier.weight(1f))
                        Text("$voice", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Slider(value = voice.toFloat(), onValueChange = { voice = it.toInt() }, valueRange = 0f..100f, steps = 99)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.ai_pack_rule), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        InfoButton(stringResource(R.string.ai_pack_title), stringResource(R.string.info_pack_rule))
                    }
                    TextButton(onClick = { researches = 20; voice = 50 }) { Text(stringResource(R.string.ai_pack_reset)) }
                }
            }
            SectionBox {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.ai_pack_packs, packs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.ai_balance, researches, voice + extraVoice), style = MaterialTheme.typography.titleMedium)
                    if (extraVoice > 0) Text(stringResource(R.string.ai_pack_extra, extraVoice), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.ai_pack_expiry), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        InfoButton(stringResource(R.string.ai_pack_expiry), stringResource(R.string.info_expiry))
                    }
                }
            }
            Button(
                onClick = {
                    if (!ai.signedIn) { signIn = true; return@Button }
                    val activity = context.findActivity() ?: return@Button
                    busy = true; error = null
                    scope.launch {
                        runCatching { ai.buyAiPack(activity, researches, voice) }.onFailure { error = it.message }
                        busy = false
                    }
                },
                enabled = !busy && (researches > 0 || voice > 0) && packs <= MAX_PACKS,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(stringResource(R.string.ai_pack_buy_for, price)) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text(stringResource(R.string.plans_prices_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (signIn) AiSignInDialog(ai) { signIn = false }
}

// ---------- results ----------

/** The research profile, with Save to card, Copy message, sources and a LinkedIn search link. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ResearchSheet(r: Research, onSave: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.research_note_header), style = MaterialTheme.typography.titleLarge)
            if (r.confidence == "low" || r.uncertainNote.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.HelpOutline, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text(r.uncertainNote.ifBlank { stringResource(R.string.research_unsure) }, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Block(stringResource(R.string.research_person), listOf(listOf(r.role, r.seniority, r.location).filter { it.isNotBlank() }.joinToString(" · "), r.bio))
            Block(stringResource(R.string.research_company), listOf(r.about, listOf(r.industry, r.size, r.headquarters, r.founded).filter { it.isNotBlank() }.joinToString(" · "), r.funding) + r.news.map { "• $it" })
            Block(stringResource(R.string.research_why), listOf(r.whyTheyMatter))
            if (r.talkingPoints.isNotEmpty()) Block(stringResource(R.string.research_talking), r.talkingPoints.map { "– $it" })
            if (r.tag.isNotBlank()) {
                Column {
                    Text(stringResource(R.string.research_tag), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SmallChip(r.tag.replaceFirstChar { it.uppercase() })
                        Spacer(Modifier.width(8.dp))
                        Text(r.tagReason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (r.followUpMessage.isNotBlank()) {
                Block(stringResource(R.string.research_message), listOf(r.followUpMessage))
                TextButton(onClick = { copy(context, r.followUpMessage) }) { Text(stringResource(R.string.research_copy)) }
            }
            HorizontalDivider()
            Text(stringResource(R.string.research_sources), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            r.sources.forEach { (title, url) ->
                Text(
                    title.ifBlank { url }, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.clickable { open(context, url) }.padding(vertical = 4.dp),
                )
            }
            if (r.linkedinSearch.startsWith("https://")) {
                TextButton(onClick = { open(context, r.linkedinSearch) }) { Text(stringResource(R.string.research_linkedin)) }
            }
            Button(onClick = { onSave(); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.research_save)) }
        }
    }
}

@Composable
private fun Block(title: String, lines: List<String>) {
    val shown = lines.filter { it.isNotBlank() }
    if (shown.isEmpty()) return
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        shown.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
    }
}

/** Transcript + summary + suggestions; "Add to memo" saves them on the card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TranscriptDialog(t: AiService.Transcript, stageLabel: String?, onSave: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.transcribe_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(t.transcript, style = MaterialTheme.typography.bodyLarge)
                if (t.summary.isNotBlank()) {
                    Text(stringResource(R.string.transcribe_summary), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(t.summary, style = MaterialTheme.typography.bodyMedium)
                }
                if (t.tags.isNotEmpty() || stageLabel != null || t.followUpDate.isNotBlank()) {
                    Text(stringResource(R.string.transcribe_suggested), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        stageLabel?.let { SmallChip(it, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) }
                        t.tags.forEach { SmallChip(it) }
                    }
                    if (t.followUpDate.isNotBlank()) Text(stringResource(R.string.transcribe_followup, t.followUpDate), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(); onDismiss() }) { Text(stringResource(R.string.transcribe_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Free check: email domain accepts mail, website loads. */
@Composable
fun CardCheckDialog(c: CardCheck, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.check_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                c.email?.let { CheckRow(Icons.Filled.Email, it, R.string.check_ok_email, R.string.check_bad_email) }
                c.website?.let { CheckRow(Icons.Filled.Language, it, R.string.check_ok_site, R.string.check_bad_site) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}

@Composable
private fun CheckRow(icon: androidx.compose.ui.graphics.vector.ImageVector, p: CardCheck.Part, ok: Int, bad: Int) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.value, style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(when (p.ok) { true -> ok; false -> bad; null -> R.string.check_unknown }),
                style = MaterialTheme.typography.bodyMedium,
                color = when (p.ok) { true -> MaterialTheme.colorScheme.primary; false -> MaterialTheme.colorScheme.error; null -> MaterialTheme.colorScheme.onSurfaceVariant },
            )
        }
        Icon(
            when (p.ok) { true -> Icons.Filled.CheckCircle; false -> Icons.Filled.ErrorOutline; null -> Icons.Filled.HelpOutline },
            null,
            tint = when (p.ok) { true -> MaterialTheme.colorScheme.primary; false -> MaterialTheme.colorScheme.error; null -> MaterialTheme.colorScheme.onSurfaceVariant },
        )
    }
}

private fun copy(context: Context, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText("message", text))
    Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
}

private fun open(context: Context, url: String) {
    if (!url.startsWith("https://")) return
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}
