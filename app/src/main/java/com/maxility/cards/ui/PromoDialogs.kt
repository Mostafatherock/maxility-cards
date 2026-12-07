package com.maxility.cards.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.billing.Feedback
import com.maxility.cards.billing.Monetization
import com.maxility.cards.billing.PromoResult
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** End date of a promo period in the phone's own date style. */
fun promoDate(ms: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))

/** "Enter promo code": no account needed; a code unlocks the Event Pass features for its number of days. */
@Composable
fun PromoCodeDialog(monetization: Monetization, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PromoResult?>(null) }
    val ok = result as? PromoResult.Ok
    fun redeem() {
        if (busy || code.isBlank()) return
        busy = true
        scope.launch {
            result = monetization.promo.redeem(code)
            busy = false
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.promo_enter)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (ok != null) {
                    Text(stringResource(R.string.promo_ok, promoDate(ok.until)), style = MaterialTheme.typography.bodyLarge)
                } else {
                    Text(stringResource(R.string.promo_help), style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = code, onValueChange = { code = it.take(40); result = null },
                        label = { Text(stringResource(R.string.promo_hint)) }, singleLine = true, enabled = !busy,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { redeem() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (busy) CircularProgressIndicator()
                    result?.let { r ->
                        Text(
                            stringResource(
                                when (r) {
                                    PromoResult.NotFound -> R.string.promo_not_found
                                    PromoResult.UsedUp -> R.string.promo_used_up
                                    PromoResult.Expired -> R.string.promo_expired
                                    PromoResult.AlreadyUsed -> R.string.promo_already
                                    PromoResult.Offline -> R.string.promo_offline
                                    PromoResult.Unavailable -> R.string.promo_unavailable
                                    is PromoResult.CheckFailed -> R.string.promo_offline
                                    is PromoResult.Ok -> R.string.ok
                                } ) + ((r as? PromoResult.CheckFailed)?.let { " (${it.reason})" } ?: ""),
                            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (ok != null) TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
            else TextButton(onClick = { redeem() }, enabled = !busy && code.isNotBlank()) { Text(stringResource(R.string.promo_redeem)) }
        },
        dismissButton = { if (ok == null) TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Settings → Information → Send feedback: a message and an optional reply address, saved for the team. */
@Composable
fun FeedbackDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf<Feedback.Result?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.feedback_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (sent == Feedback.Result.Sent) {
                    Text(stringResource(R.string.feedback_sent), style = MaterialTheme.typography.bodyLarge)
                } else {
                    OutlinedTextField(
                        value = message, onValueChange = { message = it.take(5000); sent = null },
                        label = { Text(stringResource(R.string.feedback_message)) }, enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                    OutlinedTextField(
                        value = email, onValueChange = { email = it.take(200) },
                        label = { Text(stringResource(R.string.feedback_email)) }, singleLine = true, enabled = !busy,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(R.string.feedback_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (busy) CircularProgressIndicator()
                    if (sent == Feedback.Result.Offline) Text(stringResource(R.string.feedback_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    if (sent == Feedback.Result.Unavailable) Text(stringResource(R.string.feedback_unavailable), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            if (sent == Feedback.Result.Sent) TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            else TextButton(
                enabled = !busy && message.isNotBlank(),
                onClick = {
                    busy = true
                    scope.launch {
                        sent = Feedback.send(context, message, email)
                        busy = false
                    }
                },
            ) { Text(stringResource(R.string.feedback_send)) }
        },
        dismissButton = { if (sent != Feedback.Result.Sent) TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.cancel)) } },
    )
}
