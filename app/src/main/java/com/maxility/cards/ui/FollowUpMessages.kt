package com.maxility.cards.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maxility.cards.MaxilityApp
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import com.maxility.cards.util.ContactActions
import org.json.JSONArray
import org.json.JSONObject

/** A follow-up message template. Placeholders: {first name}, {name}, {company}, {event}, {my name}, {my company}. */
data class MessageTemplate(val title: String, val text: String)

/** Keeps the user's templates on the phone; the first time, the ready-made ones in the app's language. */
object MessageTemplates {
    private fun prefs(context: Context) = context.getSharedPreferences("templates", Context.MODE_PRIVATE)

    fun defaults(context: Context) = listOf(
        MessageTemplate(context.getString(R.string.tpl_nice_title), context.getString(R.string.tpl_nice_text)),
        MessageTemplate(context.getString(R.string.tpl_info_title), context.getString(R.string.tpl_info_text)),
        MessageTemplate(context.getString(R.string.tpl_meeting_title), context.getString(R.string.tpl_meeting_text)),
    )

    fun load(context: Context): List<MessageTemplate> {
        val raw = prefs(context).getString("list", null) ?: return defaults(context)
        return runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it).let { o -> MessageTemplate(o.optString("title"), o.optString("text")) } }
        }.getOrDefault(defaults(context))
    }

    fun save(context: Context, list: List<MessageTemplate>) {
        prefs(context).edit().putString("list", JSONArray(list.map { JSONObject().put("title", it.title).put("text", it.text) }).toString()).apply()
    }

    fun reset(context: Context) = prefs(context).edit().remove("list").apply()

    /** Fills the placeholders for this card (empty ones are removed neatly). */
    fun fill(text: String, card: CardEntity, event: String?, myName: String, myCompany: String): String {
        val first = card.name.trim().split(Regex("""\s+""")).firstOrNull().orEmpty()
        return text
            .replace("{first name}", first.ifBlank { card.name })
            .replace("{name}", card.name)
            .replace("{company}", card.company)
            .replace("{event}", event.orEmpty())
            .replace("{my name}", myName)
            .replace("{my company}", myCompany)
            .replace(Regex(""" +([,.!?])"""), "$1").replace(Regex(""" {2,}"""), " ").trim()
    }
}

/** On a card: pick a template, edit the filled message, then send by WhatsApp, email or SMS, or copy it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FollowUpMessageSheet(card: CardEntity, event: String?, phoneRegion: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val me = (context.applicationContext as MaxilityApp).myCard.card
    val templates = remember { MessageTemplates.load(context) }
    var chosen by remember { mutableStateOf(0) }
    var text by remember(chosen) { mutableStateOf(templates.getOrNull(chosen)?.let { MessageTemplates.fill(it.text, card, event, me.name, me.company) }.orEmpty()) }
    val phone = card.phones.firstOrNull { it.label in setOf("Mobile", "WhatsApp") }?.number ?: card.phones.firstOrNull { it.number.isNotBlank() }?.number
    val email = card.emails.firstOrNull()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(stringResource(R.string.follow_up_message), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                templates.forEachIndexed { i, t -> FilterChip(selected = i == chosen, onClick = { chosen = i }, label = { Text(t.title) }) }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp))
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (phone != null) OutlinedButton(onClick = { ContactActions.whatsApp(context, phone, phoneRegion, text); onDismiss() }) {
                    Icon(Icons.AutoMirrored.Filled.Chat, null); Spacer(Modifier.width(6.dp)); Text("WhatsApp")
                }
                if (email != null) OutlinedButton(onClick = {
                    ContactActions.email(context, email, templates.getOrNull(chosen)?.title, text); onDismiss()
                }) { Icon(Icons.Filled.Email, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.col_email1)) }
                if (phone != null) OutlinedButton(onClick = { ContactActions.sms(context, phone, text); onDismiss() }) {
                    Icon(Icons.Filled.Sms, null); Spacer(Modifier.width(6.dp)); Text("SMS")
                }
                OutlinedButton(onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("message", text))
                    Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                }) { Icon(Icons.Filled.ContentCopy, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.copy)) }
            }
        }
    }
}

/** Settings → Message templates: edit, add, delete, or go back to the ready-made ones. */
@Composable
fun MessageTemplatesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val list = remember { mutableStateListOf<MessageTemplate>().apply { addAll(MessageTemplates.load(context)) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.message_templates)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.message_templates_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                list.forEachIndexed { i, t ->
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(t.title, { list[i] = t.copy(title = it) }, singleLine = true, modifier = Modifier.weight(1f))
                            IconButton(onClick = { list.removeAt(i) }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
                        }
                        OutlinedTextField(t.text, { list[i] = list[i].copy(text = it) }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    }
                }
                TextButton(onClick = { list.add(MessageTemplate(context.getString(R.string.tpl_new_title), "")) }) { Text(stringResource(R.string.tpl_add)) }
                TextButton(onClick = { MessageTemplates.reset(context); list.clear(); list.addAll(MessageTemplates.defaults(context)) }) {
                    Text(stringResource(R.string.tpl_reset))
                }
            }
        },
        confirmButton = { TextButton(onClick = { MessageTemplates.save(context, list.filter { it.text.isNotBlank() }); onDismiss() }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
