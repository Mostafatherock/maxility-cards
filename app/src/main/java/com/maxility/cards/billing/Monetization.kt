package com.maxility.cards.billing

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.maxility.cards.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What the user has paid for. */
enum class Plan { Free, EventPass, Yearly, Lifetime }

/**
 * The products as set up in Google Play Console:
 * - Event Pass: a subscription with a *prepaid* base plan (30 days, does not auto-renew)
 * - Pro Yearly: an auto-renewing yearly subscription
 * - Lifetime: a one-time purchase
 */
enum class Product(val id: String, val type: String, val plan: Plan, val fallbackPrice: String) {
    EVENT_PASS("event_pass", ProductType.SUBS, Plan.EventPass, "$1.99"),
    YEARLY("pro_yearly", ProductType.SUBS, Plan.Yearly, "$9.99"),
    LIFETIME("lifetime", ProductType.INAPP, Plan.Lifetime, "$25"),
}

/** Free plan: 25 new cards in the first month, then 20 per month. */
class ScanQuota(context: Context) {
    private val prefs = context.getSharedPreferences("quota", Context.MODE_PRIVATE)
    private val firstMonth: String = prefs.getString("firstMonth", null)
        ?: monthKey().also { prefs.edit().putString("firstMonth", it).apply() }

    var used by mutableStateOf(prefs.getInt("used_" + monthKey(), 0))
        private set

    val limit: Int get() = if (monthKey() == firstMonth) FIRST_MONTH_LIMIT else MONTHLY_LIMIT

    /** Re-reads the counter, e.g. when a new month starts while the app is open. */
    fun refresh() { used = prefs.getInt("used_" + monthKey(), 0) }

    fun record() {
        refresh()
        used += 1
        prefs.edit().putInt("used_" + monthKey(), used).apply()
    }

    private fun monthKey() = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    companion object {
        const val FIRST_MONTH_LIMIT = 25
        const val MONTHLY_LIMIT = 20
        /** The counter turns red when this many free cards (or fewer) are left. */
        const val LOW_WARNING = 5
    }
}

/**
 * Pricing rules for the app. The personal edition is always unlimited; the store edition checks
 * purchases with Google Play (works offline: Play keeps purchases on the phone).
 */
class Monetization(context: Context) {
    val storeEdition: Boolean = BuildConfig.STORE_EDITION
    val quota = ScanQuota(context)
    val billing: PlayBilling? = if (storeEdition) PlayBilling(context).also { it.start() } else null

    private val prefs = context.getSharedPreferences("billing", Context.MODE_PRIVATE)

    /** Promo codes: the Event Pass features for a number of days, without paying. */
    val promo = PromoCodes(context)

    /** Plans can be bought (off until the trade licence is issued: the buttons say "Coming soon"). */
    val paymentsOpen: Boolean get() = BuildConfig.PAYMENTS_ENABLED

    /**
     * Signed in with an admin account (server setting `admins`): every paid feature is unlocked without buying.
     * Remembered so it also works offline; cleared on sign-out.
     */
    var admin by mutableStateOf(prefs.getBoolean("admin", false))
        private set

    fun updateAdmin(value: Boolean) {
        if (admin == value) return
        admin = value
        prefs.edit().putBoolean("admin", value).apply()
    }

    val plan: Plan get() {
        if (!storeEdition || admin) return Plan.Lifetime
        val bought = billing?.plan ?: Plan.Free
        return if (bought == Plan.Free && promo.active) Plan.EventPass else bought
    }

    /** The plan comes from a promo code (shown with its end date). */
    val onPromo: Boolean get() = storeEdition && !admin && (billing?.plan ?: Plan.Free) == Plan.Free && promo.active

    /** Unlimited cards + export + full sharing. */
    val unlimited: Boolean get() = plan != Plan.Free

    /** One "grace" card past the limit, so a card being handed over is never refused. */
    fun canStartScan(): Boolean = unlimited || quota.used <= quota.limit

    /** After saving a card: time to show the upgrade offer? */
    fun shouldOfferUpgrade(): Boolean = !unlimited && quota.used >= quota.limit

    val runningLow: Boolean get() = !unlimited && quota.limit - quota.used <= ScanQuota.LOW_WARNING

    fun recordScan() { if (!unlimited) quota.record() }
}

/** Talks to Google Play Billing. */
class PlayBilling(context: Context) : PurchasesUpdatedListener {
    private val prefs = context.getSharedPreferences("billing", Context.MODE_PRIVATE)

    /** Last known plan, so the app is unlocked straight away on start-up (and offline). */
    var plan by mutableStateOf(Plan.entries.firstOrNull { it.name == prefs.getString("plan", null) } ?: Plan.Free)
        private set

    /** Localised prices from Google Play, e.g. "€1,99". */
    var prices by mutableStateOf<Map<Product, String>>(emptyMap())
        private set

    private val details = mutableMapOf<Product, ProductDetails>()

    /** AI Pack products "ai_pack_1" … "ai_pack_10" (1–10 packs, priced 1–10 × $4.99) and their prices. */
    private val aiDetails = mutableMapOf<Int, ProductDetails>()
    var aiPrices by mutableStateOf<Map<Int, String>>(emptyMap())
        private set

    /** Called with each paid AI Pack purchase until the server has confirmed (and consumed) it. */
    var onAiPackPurchase: ((Purchase) -> Unit)? = null
    /** Called with each owned plan purchase (productId, token), for the AI starter allowance. */
    var onPlanPurchase: ((String, String) -> Unit)? = null
    private val owned = mutableMapOf<String, Set<Plan>>() // per product type

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().enablePrepaidPlans().build())
        .enableAutoServiceReconnection()
        .build()

    fun start() {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh()
            }

            override fun onBillingServiceDisconnected() {}
        })
    }

    /** Re-checks what the user owns and loads prices. */
    fun refresh() {
        if (!client.isReady) return
        for (type in listOf(ProductType.SUBS, ProductType.INAPP)) {
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    owned[type] = handle(purchases)
                    updatePlan()
                }
            }
        }
        for (type in listOf(ProductType.SUBS, ProductType.INAPP)) {
            val products = Product.entries.filter { it.type == type }.map {
                QueryProductDetailsParams.Product.newBuilder().setProductId(it.id).setProductType(type).build()
            }
            client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(products).build()) { result, list ->
                if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryProductDetailsAsync
                for (pd in list.productDetailsList) {
                    val product = Product.entries.firstOrNull { it.id == pd.productId } ?: continue
                    details[product] = pd
                }
                prices = details.mapValues { (_, pd) -> priceOf(pd) }.filterValues { it.isNotEmpty() }
            }
        }
        val aiProducts = (1..AI_MAX_PACKS).map {
            QueryProductDetailsParams.Product.newBuilder().setProductId(AI_PACK_PREFIX + it).setProductType(ProductType.INAPP).build()
        }
        client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(aiProducts).build()) { result, list ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryProductDetailsAsync
            for (pd in list.productDetailsList) pd.productId.removePrefix(AI_PACK_PREFIX).toIntOrNull()?.let { aiDetails[it] = pd }
            aiPrices = aiDetails.mapValues { (_, pd) -> priceOf(pd) }.filterValues { it.isNotEmpty() }
        }
    }

    /** Opens Google Play's sheet for [packs] AI Packs; [orderId] ties the payment to the slider choice on the server. */
    fun purchaseAiPack(activity: Activity, packs: Int, orderId: String): Boolean {
        val pd = aiDetails[packs] ?: run { refresh(); return false }
        val params = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(pd)
            .apply { pd.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken?.let { setOfferToken(it) } }
            .build()
        client.launchBillingFlow(
            activity,
            BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params)).setObfuscatedProfileId(orderId).build(),
        )
        return true
    }

    /** Opens Google Play's purchase sheet. */
    fun purchase(activity: Activity, product: Product) {
        val pd = details[product] ?: run { refresh(); return }
        val offerToken = when (product.type) {
            ProductType.SUBS -> pd.subscriptionOfferDetails?.firstOrNull()?.offerToken
            else -> pd.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
        }
        val params = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(pd)
            .apply { offerToken?.let { setOfferToken(it) } }
            .build()
        client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params)).build())
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            handle(purchases)
            refresh() // re-read the full picture from Play
        }
    }

    /** Acknowledges new purchases (required, or Google refunds them) and returns the plans they give. */
    private fun handle(purchases: List<Purchase>): Set<Plan> {
        val plans = mutableSetOf<Plan>()
        for (p in purchases) {
            if (p.purchaseState != Purchase.PurchaseState.PURCHASED) continue
            if (p.products.any { it.startsWith(AI_PACK_PREFIX) }) {
                // The server checks, grants and consumes AI Packs; until it has, this is offered again on each refresh.
                onAiPackPurchase?.invoke(p)
                continue
            }
            p.products.firstOrNull()?.let { id -> if (Product.entries.any { it.id == id }) onPlanPurchase?.invoke(id, p.purchaseToken) }
            if (!p.isAcknowledged) {
                client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) {}
            }
            p.products.mapNotNullTo(plans) { id -> Product.entries.firstOrNull { it.id == id }?.plan }
        }
        return plans
    }

    private fun updatePlan() {
        val all = owned.values.flatten().toSet()
        plan = listOf(Plan.Lifetime, Plan.Yearly, Plan.EventPass).firstOrNull { it in all } ?: Plan.Free
        prefs.edit().putString("plan", plan.name).apply()
    }

    companion object {
        const val AI_PACK_PREFIX = "ai_pack_"
        const val AI_MAX_PACKS = 10
    }

    private fun priceOf(pd: ProductDetails): String =
        pd.subscriptionOfferDetails?.firstOrNull()?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice
            ?: pd.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice
            ?: pd.oneTimePurchaseOfferDetails?.formattedPrice
            ?: ""
}
