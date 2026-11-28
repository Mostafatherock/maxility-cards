package com.maxility.cards.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.data.Activity
import com.maxility.cards.data.ActivityType
import com.maxility.cards.data.CardEntity

fun activityIcon(t: ActivityType): ImageVector = when (t) {
    ActivityType.Note -> Icons.Filled.StickyNote2
    ActivityType.Call -> Icons.Filled.Call
    ActivityType.Meeting -> Icons.Filled.Groups
    ActivityType.Email -> Icons.Filled.Email
    ActivityType.Deal -> Icons.Filled.Handshake
}

@Composable
fun activityLabel(t: ActivityType): String = stringResource(
    when (t) {
        ActivityType.Note -> R.string.activity_note
        ActivityType.Call -> R.string.activity_call
        ActivityType.Meeting -> R.string.activity_meeting
        ActivityType.Email -> R.string.activity_email
        ActivityType.Deal -> R.string.activity_deal
    }
)

/**
 * The card's history in one timeline, newest first: the upcoming reminder, the user's entries
 * (calls, meetings, emails, deals, notes) and when the card was scanned.
 */
@Composable
fun ActivityTimeline(card: CardEntity, onAdd: (Activity) -> Unit, onDelete: (Activity) -> Unit) {
    val context = LocalContext.current
    var adding by remember { mutableStateOf(false) }
    fun date(at: Long) = DateUtils.formatDateTime(context, at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL)
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(stringResource(R.string.activity_history), Modifier.weight(1f))
        TextButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.activity_add)) }
    }
    SectionBox {
        var first = true
        fun divider(): Boolean { val d = !first; first = false; return d }
        if (card.remindAt > 0) DetailRow(Icons.Filled.Alarm, stringResource(R.string.remind_me) + " · " + date(card.remindAt), card.name.ifBlank { card.company }, divider())
        card.activities.sortedByDescending { it.at }.forEach { a ->
            DetailRow(
                activityIcon(a.type), activityLabel(a.type) + " · " + date(a.at), a.text.ifBlank { null }, divider(), maxLines = 6,
                trailing = { IconButton(onClick = { onDelete(a) }) { Icon(Icons.Filled.Close, stringResource(R.string.delete), Modifier.size(18.dp)) } },
            )
        }
        DetailRow(Icons.Filled.QrCodeScanner, stringResource(R.string.activity_scanned) + " · " + date(card.createdAt), null, divider())
    }
    if (adding) AddActivityDialog(onDismiss = { adding = false }) { onAdd(it); adding = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddActivityDialog(onDismiss: () -> Unit, onAdd: (Activity) -> Unit) {
    var type by remember { mutableStateOf(ActivityType.Call) }
    var text by remember { mutableStateOf("") }
    var daysAgo by remember { mutableStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.activity_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActivityType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(activityLabel(t)) },
                            leadingIcon = { Icon(activityIcon(t), null, Modifier.size(16.dp)) })
                    }
                }
                OutlinedTextField(text, { text = it }, label = { Text(stringResource(R.string.activity_what)) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to R.string.activity_today, 1 to R.string.activity_yesterday).forEach { (d, label) ->
                        FilterChip(selected = daysAgo == d, onClick = { daysAgo = d }, label = { Text(stringResource(label)) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(Activity(type, text.trim(), System.currentTimeMillis() - daysAgo * 86_400_000L)) }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
