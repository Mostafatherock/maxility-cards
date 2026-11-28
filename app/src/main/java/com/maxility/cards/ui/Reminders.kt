package com.maxility.cards.ui

import android.Manifest
import android.os.Build
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.data.CardEntity
import com.maxility.cards.notify.Notifications
import java.util.Calendar
import java.util.TimeZone

/** 9:00 in the morning, [days] from today (local time). */
fun morningIn(days: Int): Long = Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, days); set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** "Remind me": tomorrow, in 3 days, next week, or a date; asks for notification permission (Android 13+) here. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderDialog(card: CardEntity, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun choose(at: Long) {
        if (Build.VERSION.SDK_INT >= 33 && Notifications.needsPermission(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        onPick(at)
    }
    if (picking) {
        val state = rememberDatePickerState(initialSelectedDateMillis = morningIn(1))
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utc ->
                        // The picker gives midnight UTC of the chosen day: turn it into 9:00 local time that day.
                        val day = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
                        val local = Calendar.getInstance().apply {
                            set(day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH), 9, 0, 0); set(Calendar.MILLISECOND, 0)
                        }
                        choose(local.timeInMillis)
                    }
                    picking = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Alarm, null) },
        title = { Text(stringResource(R.string.remind_me)) },
        text = {
            Column {
                if (card.remindAt > 0) Text(
                    stringResource(R.string.reminder_set_for, reminderLabel(card.remindAt)),
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp),
                )
                listOf(R.string.remind_tomorrow to 1, R.string.remind_3_days to 3, R.string.remind_next_week to 7).forEach { (label, days) ->
                    Text(stringResource(label), Modifier.fillMaxWidth().clickable { choose(morningIn(days)) }.padding(vertical = 12.dp))
                }
                Text(stringResource(R.string.remind_pick_date), Modifier.fillMaxWidth().clickable { picking = true }.padding(vertical = 12.dp))
                if (card.remindAt > 0) Text(
                    stringResource(R.string.remind_clear), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(0) }.padding(vertical = 12.dp),
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun reminderLabel(at: Long): String {
    val context = LocalContext.current
    return DateUtils.formatDateTime(context, at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL)
}

/** Home: upcoming follow-ups (cards with a reminder), soonest first; tap to open the card. */
@Composable
fun FollowUpsList(cards: List<CardEntity>, onOpen: (Long) -> Unit) {
    if (cards.isEmpty()) return
    SectionTitle(stringResource(R.string.follow_ups))
    SectionBox {
        cards.take(5).forEachIndexed { i, c ->
            if (i > 0) RowDivider(indent = true)
            Row(Modifier.fillMaxWidth().clickable { onOpen(c.id) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Alarm, null, tint = if (c.remindAt < System.currentTimeMillis()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.name.ifBlank { c.company.ifBlank { stringResource(R.string.unnamed_card) } }, style = MaterialTheme.typography.bodyLarge)
                    Text(reminderLabel(c.remindAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
