package com.maxility.cards.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.HorizontalDivider
import com.maxility.cards.BuildConfig
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.billing.Monetization
import com.maxility.cards.billing.Plan
import com.maxility.cards.billing.Product

/**
 * Plans screen (opened from the PRO button, Settings → Plan and the upgrade offers): what each plan includes,
 * with the price Google Play shows in the user's currency. [onAiPack] opens the AI Pack screen when AI is available.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansScreen(monetization: Monetization, onBack: () -> Unit, onAiPack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val billing = monetization.billing
    val current = monetization.plan
    fun price(p: Product) = billing?.prices?.get(p) ?: p.fallbackPrice
    fun buy(p: Product) { context.findActivity()?.let { billing?.purchase(it, p) } }
    val open = monetization.paymentsOpen
    var promoOpen by remember { mutableStateOf(false) }
    if (promoOpen) PromoCodeDialog(monetization) { promoOpen = false }

    val paidFeatures = listOf(
        Feature(stringResource(R.string.feat_cards_unlimited), true, stringResource(R.string.info_cards_unlimited)),
        Feature(stringResource(R.string.feat_export), true, stringResource(R.string.info_export)),
        Feature(stringResource(R.string.feat_share_full), true, stringResource(R.string.info_share)),
        Feature(stringResource(R.string.feat_gallery_full), true, stringResource(R.string.info_gallery)),
        aiPerk(),
    )
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.plans_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.paywall_subtitle), style = MaterialTheme.typography.bodyLarge)
            if (monetization.storeEdition) PromoBox(monetization) { promoOpen = true }
            PlanCard(
                title = stringResource(R.string.plan_free), price = "$0", detail = null,
                features = listOf(
                    Feature(stringResource(R.string.feat_cards_free), true, stringResource(R.string.info_cards_free)),
                    Feature(stringResource(R.string.feat_export), false, stringResource(R.string.info_export)),
                    Feature(stringResource(R.string.feat_share_basic), true, stringResource(R.string.info_share)),
                    Feature(stringResource(R.string.feat_gallery_basic), true, stringResource(R.string.info_gallery)),
                ),
                isCurrent = current == Plan.Free, highlighted = false, onBuy = null, soon = false,
            )
            PlanCard(
                title = stringResource(R.string.plan_event_pass), price = price(Product.EVENT_PASS),
                detail = stringResource(R.string.plan_event_pass_detail), features = paidFeatures,
                isCurrent = current == Plan.EventPass, highlighted = false,
                onBuy = if (current == Plan.Free) ({ buy(Product.EVENT_PASS) }) else null, soon = !open && current == Plan.Free,
            )
            PlanCard(
                title = stringResource(R.string.plan_yearly), price = price(Product.YEARLY),
                detail = stringResource(R.string.plan_yearly_detail), features = paidFeatures,
                isCurrent = current == Plan.Yearly, highlighted = true,
                onBuy = if (current == Plan.Free || current == Plan.EventPass) ({ buy(Product.YEARLY) }) else null,
                soon = !open && (current == Plan.Free || current == Plan.EventPass),
            )
            PlanCard(
                title = stringResource(R.string.plan_lifetime), price = price(Product.LIFETIME),
                detail = stringResource(R.string.plan_lifetime_detail), features = paidFeatures,
                isCurrent = current == Plan.Lifetime, highlighted = false,
                onBuy = if (current != Plan.Lifetime) ({ buy(Product.LIFETIME) }) else null, soon = !open && current != Plan.Lifetime,
            )
            if (onAiPack != null) {
                SectionBox {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.ai_pack_title), style = MaterialTheme.typography.titleMedium)
                                InfoButton(stringResource(R.string.ai_pack_title), stringResource(R.string.info_pack_rule))
                            }
                            Text(stringResource(R.string.ai_pack_detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = onAiPack) { Text(stringResource(R.string.plans_choose)) }
                    }
                }
            }
            Text(
                stringResource(R.string.plans_prices_note) + " " + stringResource(R.string.paywall_note),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** One line of a plan: its text, whether the plan includes it, the (?) explanation, and "Coming soon" (red X). */
private data class Feature(val text: String, val included: Boolean, val info: String? = null, val soon: Boolean = false)

/** The AI starter perk: included once the AI update is out; until then a red X with "Coming soon". */
@Composable
private fun aiPerk(): Feature =
    if (BuildConfig.AI_ENABLED) Feature(stringResource(R.string.feat_ai_starter), true, stringResource(R.string.info_ai_starter))
    else Feature(stringResource(R.string.feat_ai_starter), false, stringResource(R.string.info_ai_soon), soon = true)

@Composable
private fun PlanCard(
    title: String,
    price: String,
    detail: String?,
    features: List<Feature>,
    isCurrent: Boolean,
    highlighted: Boolean,
    onBuy: (() -> Unit)?,
    /** Payments aren't open yet: a greyed-out "Coming soon" button instead of "Choose". */
    soon: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = when {
            isCurrent -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            highlighted -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            else -> null
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        if (highlighted && !isCurrent) {
                            Spacer(Modifier.width(8.dp))
                            SmallChip(stringResource(R.string.best_value), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        if (isCurrent) {
                            Spacer(Modifier.width(8.dp))
                            SmallChip(stringResource(R.string.plans_current), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                    if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(price, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            features.forEach { (text, included, info, featureSoon) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        when { included -> Icons.Filled.Check; featureSoon -> Icons.Filled.Close; else -> Icons.Filled.Remove }, null, Modifier.size(18.dp),
                        tint = when { included -> MaterialTheme.colorScheme.primary; featureSoon -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.outline },
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text, style = MaterialTheme.typography.bodyMedium,
                            color = if (included) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                        )
                        if (featureSoon) Text(stringResource(R.string.coming_soon), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (info != null) InfoButton(text, info)
                }
            }
            if (soon) {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.coming_soon)) }
            } else if (onBuy != null) {
                Spacer(Modifier.height(4.dp))
                if (highlighted) Button(onClick = onBuy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.plans_choose)) }
                else OutlinedButton(onClick = onBuy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.plans_choose)) }
            }
        }
    }
}

/** One cell of the Pricing table. */
private sealed interface Cell {
    data object Yes : Cell
    data object No : Cell
    data object Soon : Cell
    data class Words(val text: String, val bold: Boolean = false) : Cell
}

/**
 * Settings → Information → Pricing: the plans side by side (Free · Event Pass · Yearly · Lifetime). Uses the same
 * texts and prices as the plans screen. Prices come from Google Play; without Play (APK copies) none are shown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PricingScreen(monetization: Monetization, onBack: () -> Unit, onPlans: () -> Unit) {
    val prices = monetization.billing?.prices.orEmpty()
    // Same prices as the plans screen: Google Play's price in the user's currency, else the standard price.
    fun price(p: Product): Cell = Cell.Words(prices[p] ?: p.fallbackPrice, bold = true)
    var promoOpen by remember { mutableStateOf(false) }
    if (promoOpen) PromoCodeDialog(monetization) { promoOpen = false }
    val ai = aiPerk()
    val unlimited = Cell.Words(stringResource(R.string.pricing_unlimited))
    val rows: List<Triple<String, String?, List<Cell>>> = listOf(
        Triple(stringResource(R.string.pricing_price), null, listOf(Cell.Words("$0", bold = true), price(Product.EVENT_PASS), price(Product.YEARLY), price(Product.LIFETIME))),
        Triple(stringResource(R.string.pricing_length), null, listOf(Cell.Words("—"), Cell.Words(stringResource(R.string.pricing_30_days)), Cell.Words(stringResource(R.string.pricing_1_year)), Cell.Words(stringResource(R.string.pricing_forever)))),
        Triple(stringResource(R.string.pricing_cards), stringResource(R.string.info_cards_free), listOf(Cell.Words(stringResource(R.string.pricing_cards_free)), unlimited, unlimited, unlimited)),
        Triple(stringResource(R.string.feat_export), stringResource(R.string.info_export), listOf(Cell.No, Cell.Yes, Cell.Yes, Cell.Yes)),
        Triple(stringResource(R.string.feat_share_full), stringResource(R.string.info_share), listOf(Cell.No, Cell.Yes, Cell.Yes, Cell.Yes)),
        Triple(stringResource(R.string.feat_gallery_full), stringResource(R.string.info_gallery), listOf(Cell.No, Cell.Yes, Cell.Yes, Cell.Yes)),
        Triple(ai.text, ai.info, listOf(Cell.No) + List(3) { if (ai.soon) Cell.Soon else Cell.Yes }),
    )
    val plans = listOf(R.string.plan_free, R.string.plan_event_pass, R.string.plan_yearly, R.string.plan_lifetime)
    val currentColumn = when (monetization.plan) { Plan.Free -> 0; Plan.EventPass -> 1; Plan.Yearly -> 2; Plan.Lifetime -> 3 }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.pricing_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.paywall_subtitle), style = MaterialTheme.typography.bodyLarge)
            SectionBox {
                Column(Modifier.padding(vertical = 8.dp)) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.Bottom) {
                        Spacer(Modifier.weight(1.5f))
                        plans.forEachIndexed { i, plan ->
                            Text(
                                stringResource(plan), Modifier.weight(1f), textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                                color = if (i == currentColumn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    rows.forEach { (label, info, cells) ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Row(Modifier.weight(1.5f), verticalAlignment = Alignment.CenterVertically) {
                                Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f, fill = false))
                                if (info != null) InfoButton(label, info, Modifier.size(32.dp))
                            }
                            cells.forEach { cell -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { PricingCell(cell) } }
                        }
                    }
                }
            }
            Text(stringResource(if (prices.isEmpty()) R.string.pricing_usd else R.string.plans_prices_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.paywall_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (monetization.storeEdition && !monetization.paymentsOpen) {
                PromoBox(monetization) { promoOpen = true }
                OutlinedButton(onClick = onPlans, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.pricing_see_plans)) }
            } else {
                Button(onClick = onPlans, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (monetization.plan == Plan.Lifetime) R.string.pricing_see_plans else R.string.plans_choose))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Promo code box: while payments aren't open, "Enter promo code" is the main button; on a promo it shows the end date.
 * Shown on the plans screen and the Pricing page.
 */
@Composable
fun PromoBox(monetization: Monetization, onEnter: () -> Unit) {
    val open = monetization.paymentsOpen
    // Remote Config promo_codes_enabled = false hides the button (an active promo still shows its end date).
    val codes = com.maxility.cards.MaxilityApp.instance.remote.promoCodesEnabled
    if (open && !monetization.onPromo) {
        if (!codes) return
        TextButton(onClick = onEnter, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.promo_enter)) }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (monetization.onPromo) {
            Text(
                stringResource(R.string.promo_until, promoDate(monetization.promo.until)),
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
            )
        } else if (!open) {
            Text(stringResource(R.string.payments_soon_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!codes) Unit
        else if (open) TextButton(onClick = onEnter, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.promo_enter)) }
        else Button(onClick = onEnter, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.promo_enter)) }
    }
}

@Composable
private fun PricingCell(cell: Cell) {
    when (cell) {
        Cell.Yes -> Icon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Cell.No -> Icon(Icons.Filled.Remove, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.outline)
        Cell.Soon -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.Close, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
            Text(stringResource(R.string.coming_soon), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
        is Cell.Words -> Text(
            cell.text, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            fontWeight = if (cell.bold) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

/** Small PRO button for top bars; on a paid plan it shows the plan name instead. */
@Composable
fun ProButton(monetization: Monetization, onClick: () -> Unit) {
    val paid = monetization.plan != Plan.Free
    TextButton(onClick = onClick) {
        Icon(Icons.Filled.WorkspacePremium, null, Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            when {
                monetization.admin -> stringResource(R.string.plan_admin)
                paid -> stringResource(planLabel(monetization.plan))
                else -> stringResource(R.string.pro_button)
            },
            fontWeight = FontWeight.Bold,
        )
    }
}
