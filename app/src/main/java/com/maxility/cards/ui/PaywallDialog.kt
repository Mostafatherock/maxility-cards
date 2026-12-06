package com.maxility.cards.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.billing.Monetization
import com.maxility.cards.billing.Product

/** Why the upgrade offer is shown; changes the headline. */
enum class PaywallReason { Limit, Export, NewProject, Counter }

/** Event Pass · Pro Yearly (best value) · Lifetime. */
@Composable
fun PaywallDialog(monetization: Monetization, reason: PaywallReason, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val billing = monetization.billing
    val quota = monetization.quota
    val open = monetization.paymentsOpen
    var promoOpen by remember { mutableStateOf(false) }
    if (promoOpen) { PromoCodeDialog(monetization) { promoOpen = false; if (monetization.unlimited) onDismiss() }; return }
    val headline = when (reason) {
        PaywallReason.Limit -> stringResource(R.string.paywall_limit_title)
        PaywallReason.Export -> stringResource(R.string.paywall_export_title)
        PaywallReason.NewProject -> stringResource(R.string.paywall_project_title)
        PaywallReason.Counter -> stringResource(R.string.paywall_counter_title, quota.limit - quota.used.coerceAtMost(quota.limit))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(headline) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.paywall_subtitle), style = MaterialTheme.typography.bodyMedium)
                PlanOption(
                    title = stringResource(R.string.plan_event_pass),
                    detail = stringResource(R.string.plan_event_pass_detail),
                    price = billing?.prices?.get(Product.EVENT_PASS) ?: Product.EVENT_PASS.fallbackPrice,
                    highlighted = false, enabled = open,
                ) { context.findActivity()?.let { billing?.purchase(it, Product.EVENT_PASS) }; onDismiss() }
                PlanOption(
                    title = stringResource(R.string.plan_yearly),
                    detail = stringResource(R.string.plan_yearly_detail),
                    price = billing?.prices?.get(Product.YEARLY) ?: Product.YEARLY.fallbackPrice,
                    highlighted = true, enabled = open,
                ) { context.findActivity()?.let { billing?.purchase(it, Product.YEARLY) }; onDismiss() }
                PlanOption(
                    title = stringResource(R.string.plan_lifetime),
                    detail = stringResource(R.string.plan_lifetime_detail),
                    price = billing?.prices?.get(Product.LIFETIME) ?: Product.LIFETIME.fallbackPrice,
                    highlighted = false, enabled = open,
                ) { context.findActivity()?.let { billing?.purchase(it, Product.LIFETIME) }; onDismiss() }
                if (!open) Text(stringResource(R.string.payments_soon_note), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.paywall_note),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                )
            }
        },
        confirmButton = { if (monetization.storeEdition && com.maxility.cards.MaxilityApp.instance.remote.promoCodesEnabled) TextButton(onClick = { promoOpen = true }) { Text(stringResource(R.string.promo_enter)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.not_now)) } },
    )
}

@Composable
private fun PlanOption(title: String, detail: String, price: String, highlighted: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        border = if (highlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        colors = if (highlighted) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        else CardDefaults.cardColors(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontWeight = FontWeight.Bold)
                    if (highlighted) {
                        Text(
                            "  " + stringResource(R.string.best_value),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(detail, style = MaterialTheme.typography.bodySmall)
            }
            Text(price, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** "12 / 20 cards" on the camera screen; turns red with a warning when running low. Tap to upgrade. */
@Composable
fun CardCounter(monetization: Monetization, onClick: () -> Unit) {
    if (monetization.unlimited) return
    val quota = monetization.quota
    val low = monetization.runningLow
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                stringResource(R.string.counter, quota.used.coerceAtMost(quota.limit), quota.limit),
                fontWeight = if (low) FontWeight.Bold else FontWeight.Normal,
            )
        },
        leadingIcon = if (low) ({ Icon(Icons.Filled.Warning, stringResource(R.string.running_low), Modifier.size(18.dp)) }) else null,
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (low) MaterialTheme.colorScheme.error.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.55f),
            labelColor = Color.White, leadingIconContentColor = Color.White,
        ),
        border = null,
    )
}

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
