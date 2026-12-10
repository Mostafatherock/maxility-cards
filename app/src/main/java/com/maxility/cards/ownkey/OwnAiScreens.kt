package com.maxility.cards.ownkey

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import kotlinx.coroutines.launch

/** Settings → AI key: provider, key (hidden), model, Test, Save, Remove, and the automatic option. */
@Composable
fun OwnAiKeyDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved = remember { OwnAi.load(context) }
    val claudeOnly = OwnAi.claudeOnly
    var provider by remember { mutableStateOf(saved?.provider ?: if (claudeOnly) OwnAiProvider.Claude else OwnAiProvider.Gemini) }
    var key by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(if (claudeOnly) OwnAi.GITEX_MODEL else saved?.model ?: provider.defaultModel) }
    // Google Play edition: Claude reads every scan once a key is added (owner 7 Dec).
    var auto by remember { mutableStateOf(saved?.auto ?: claudeOnly) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun current(): OwnAiConfig? {
        val k = key.trim().ifEmpty { saved?.takeIf { it.provider == provider }?.key.orEmpty() }
        if (k.isEmpty()) return null
        val always = saved?.always ?: false
        if (claudeOnly) return OwnAiConfig(OwnAiProvider.Claude, k, OwnAi.GITEX_MODEL, auto, always)
        return OwnAiConfig(provider, k, model.trim().ifEmpty { provider.defaultModel }, auto, always)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.own_ai_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(if (claudeOnly) R.string.own_ai_help_claude else R.string.own_ai_help), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                if (!claudeOnly) OwnAiProvider.entries.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().selectable(selected = provider == p, onClick = {
                            if (provider != p) { provider = p; model = p.defaultModel; status = null }
                        }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = provider == p, onClick = null)
                        Text(p.label, Modifier.padding(start = 8.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = key, onValueChange = { key = it; status = null }, singleLine = true,
                    label = { Text(stringResource(R.string.own_ai_key)) },
                    placeholder = { if (saved?.provider == provider) Text(stringResource(R.string.own_ai_key_saved)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth(),
                )
                // Paste: testers get the key in a message.
                TextButton(onClick = {
                    clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let { key = it; status = null }
                }) { Text(stringResource(R.string.own_ai_paste)) }
                if (!claudeOnly) OutlinedTextField(
                    value = model, onValueChange = { model = it }, singleLine = true,
                    label = { Text(stringResource(R.string.own_ai_model)) }, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(if (claudeOnly) R.string.own_ai_auto_every else R.string.own_ai_auto), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = auto, onCheckedChange = { auto = it })
                }
                Text(stringResource(R.string.own_ai_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(enabled = !busy && current() != null, onClick = {
                        val c = current() ?: return@OutlinedButton
                        busy = true; status = null
                        scope.launch {
                            status = runCatching { OwnAi.test(c) }.fold(
                                { context.getString(R.string.own_ai_test_ok) },
                                { context.getString(R.string.own_ai_test_failed, it.message.orEmpty()) },
                            )
                            busy = false
                        }
                    }) { Text(stringResource(R.string.own_ai_test)) }
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    if (saved != null) TextButton(onClick = { OwnAi.remove(context); onDismiss() }) {
                        Text(stringResource(R.string.own_ai_remove), color = MaterialTheme.colorScheme.error)
                    }
                }
                status?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
            }
        },
        confirmButton = {
            TextButton(enabled = current() != null, onClick = { current()?.let { OwnAi.save(context, it) }; onDismiss() }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * Runs "Read with AI" on [card] and shows what would change (old → new). [onApply] gets the updated card.
 * [onClose] is called when it ends either way.
 */
@Composable
fun ReadWithAiDialog(card: CardEntity, region: String, onApply: (CardEntity) -> Unit, onClose: () -> Unit, autoApply: Boolean = false) {
    val context = LocalContext.current
    var result by remember { mutableStateOf<CardEntity?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(card.id) {
        val config = OwnAi.load(context)
        if (config == null) { error = context.getString(R.string.own_ai_no_key); return@LaunchedEffect }
        runCatching { OwnAi.apply(card, OwnAi.readCard(config, card, region)) }
            .onSuccess { result = it }
            .onFailure { error = context.getString(R.string.own_ai_failed, it.message.orEmpty()) }
    }
    val r = result
    val changes = r?.let { changesOf(card, it) }.orEmpty()
    // "Read every card with AI": apply the reading straight away and close, no button to press.
    LaunchedEffect(r) {
        if (autoApply && r != null) {
            if (changes.isNotEmpty()) onApply(r)
            onClose()
        }
    }
    if (autoApply && r != null) return
    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.Filled.AutoAwesome, null) },
        title = { Text(stringResource(R.string.own_ai_read)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when {
                    error != null -> Text(error!!)
                    r == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.own_ai_reading), Modifier.padding(start = 12.dp))
                    }
                    changes.isEmpty() -> Text(stringResource(R.string.own_ai_no_changes))
                    else -> changes.forEach { (label, old, new) ->
                        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        if (old.isNotEmpty()) Text(old, style = MaterialTheme.typography.bodySmall, textDecoration = TextDecoration.LineThrough,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(new, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = {
            if (r != null && changes.isNotEmpty()) TextButton(onClick = { onApply(r); onClose() }) { Text(stringResource(R.string.own_ai_apply)) }
            else TextButton(onClick = onClose) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { if (r != null && changes.isNotEmpty()) TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun changesOf(old: CardEntity, new: CardEntity): List<Triple<String, String, String>> {
    val rows = listOf(
        Triple(stringResource(R.string.col_name), old.name, new.name),
        Triple(stringResource(R.string.col_title), old.title, new.title),
        Triple(stringResource(R.string.col_company), old.company, new.company),
        Triple(stringResource(R.string.col_group), old.companyGroup, new.companyGroup),
        Triple(stringResource(R.string.phones_header), old.phones.joinToString("\n") { "${it.label}: ${it.number}" }, new.phones.joinToString("\n") { "${it.label}: ${it.number}" }),
        Triple(stringResource(R.string.col_email1), old.emails.joinToString("\n"), new.emails.joinToString("\n")),
        Triple(stringResource(R.string.col_websites), old.websites.joinToString("\n"), new.websites.joinToString("\n")),
        Triple(stringResource(R.string.col_address), old.address, new.address),
        Triple(stringResource(R.string.col_social), old.social.joinToString("\n"), new.social.joinToString("\n")),
        Triple(stringResource(R.string.col_other_info), old.otherInfo, new.otherInfo),
    )
    return rows.filter { it.second != it.third }
}
