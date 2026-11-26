package com.toolbox.utilities.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.toolbox.utilities.data.AppPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Google Play Billing for Toolbox Pro.
 *
 * Create these in Play Console (ids must match):
 *  - Subscription  [Plan.MONTHLY].productId  — add a free-trial offer (e.g. 3 days) and it is shown automatically
 *  - Subscription  [Plan.YEARLY].productId   — optional
 *  - One-time product [Plan.LIFETIME].productId — optional
 * Plans that aren't configured simply don't appear on the paywall.
 */
class BillingManager(context: Context) : PurchasesUpdatedListener {

    enum class Plan(val productId: String, val type: String) {
        MONTHLY("toolbox_pro_monthly", BillingClient.ProductType.SUBS),
        YEARLY("toolbox_pro_yearly", BillingClient.ProductType.SUBS),
        LIFETIME("toolbox_pro_lifetime", BillingClient.ProductType.INAPP),
    }

    data class PlanInfo(
        val plan: Plan,
        val price: String,
        val micros: Long,
        /** e.g. "3-day" when the base plan has a free-trial offer, otherwise null */
        val trial: String?,
        internal val details: ProductDetails,
        internal val offerToken: String?,
    )

    private val prefs = AppPrefs.get(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val loaded = HashMap<Plan, PlanInfo>()
    private val _plans = MutableStateFlow<List<PlanInfo>>(emptyList())
    val plans: StateFlow<List<PlanInfo>> = _plans
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private var reconnectAttempts = 0

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .build()

    fun start() {
        if (client.isReady) return
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    reconnectAttempts = 0
                    queryProducts(); refreshPurchases()
                }
            }
            override fun onBillingServiceDisconnected() {
                // Exponential backoff: 1s, 2s, 4s, 8s, 16s — then wait for the next explicit start().
                if (reconnectAttempts >= 5) return
                val wait = 1000L shl reconnectAttempts
                reconnectAttempts++
                scope.launch { delay(wait); start() }
            }
        })
    }

    fun stop() = runCatching { client.endConnection() }

    private fun isoPeriodLabel(iso: String): String? {
        val m = Regex("P(\\d+)([DWMY])").matchEntire(iso) ?: return null
        val n = m.groupValues[1].toInt()
        return when (m.groupValues[2]) {
            "D" -> "$n-day"
            "W" -> "${n * 7}-day"
            "M" -> "$n-month"
            else -> "$n-year"
        }
    }

    private fun queryProducts() {
        Plan.values().groupBy { it.type }.forEach { (type, plans) ->
            val params = QueryProductDetailsParams.newBuilder().setProductList(
                plans.map { QueryProductDetailsParams.Product.newBuilder().setProductId(it.productId).setProductType(type).build() }
            ).build()
            client.queryProductDetailsAsync(params) { result, queryResult ->
                if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryProductDetailsAsync
                queryResult.productDetailsList.forEach { d ->
                    val plan = Plan.values().firstOrNull { it.productId == d.productId } ?: return@forEach
                    val info = if (plan.type == BillingClient.ProductType.SUBS) {
                        val offers = d.subscriptionOfferDetails.orEmpty()
                        val trialOffer = offers.firstOrNull { o -> o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } }
                        val offer = trialOffer ?: offers.firstOrNull() ?: return@forEach
                        val phases = offer.pricingPhases.pricingPhaseList
                        val recurring = phases.lastOrNull() ?: return@forEach
                        val trialPhase = phases.firstOrNull { it.priceAmountMicros == 0L }
                        PlanInfo(plan, recurring.formattedPrice, recurring.priceAmountMicros, trialPhase?.let { isoPeriodLabel(it.billingPeriod) }, d, offer.offerToken)
                    } else {
                        @Suppress("DEPRECATION")
                        val o = d.oneTimePurchaseOfferDetails ?: return@forEach
                        PlanInfo(plan, o.formattedPrice, o.priceAmountMicros, null, d, null)
                    }
                    synchronized(loaded) { loaded[plan] = info; _plans.value = loaded.values.sortedBy { it.plan.ordinal } }
                }
            }
        }
    }

    /** Re-reads what the user owns (subscriptions + lifetime) and updates the Pro flag. */
    fun refreshPurchases() {
        if (!client.isReady) { start(); return }
        val subsParams = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        val inappParams = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        client.queryPurchasesAsync(subsParams) { subsResult, subs ->
            client.queryPurchasesAsync(inappParams) { inappResult, inapps ->
                val bothOk = subsResult.responseCode == BillingClient.BillingResponseCode.OK && inappResult.responseCode == BillingClient.BillingResponseCode.OK
                // Only downgrade when both queries really succeeded (a network blip must not remove Pro).
                if (bothOk) handlePurchases(subs + inapps, authoritative = true, announce = false)
                else if (subsResult.responseCode == BillingClient.BillingResponseCode.OK) handlePurchases(subs, authoritative = false, announce = false)
            }
        }
    }

    fun launchPurchase(activity: Activity, plan: Plan) {
        val info = synchronized(loaded) { loaded[plan] }
        if (info == null) { _message.value = "Store not available yet. Please try again in a moment."; start(); return }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(info.details)
            .apply { info.offerToken?.let { setOfferToken(it) } }.build()
        val result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(productParams)).build())
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _message.value = when (result.responseCode) {
                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> { refreshPurchases(); "You already own this — restoring your purchase…" }
                BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> "This plan isn't available right now. Please try another plan."
                BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE, BillingClient.BillingResponseCode.SERVICE_DISCONNECTED -> "Google Play isn't reachable. Check your connection and try again."
                BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> "Google Play billing isn't available on this device."
                else -> "Couldn't open checkout (code ${result.responseCode}). Please try again."
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases?.let { handlePurchases(it, authoritative = false, announce = true) }
            BillingClient.BillingResponseCode.USER_CANCELED -> _message.value = null
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refreshPurchases()
            else -> _message.value = "Purchase failed (${result.debugMessage})"
        }
    }

    /** Google refunds purchases that aren't acknowledged within 3 days, so retry a failed acknowledgement with backoff. */
    private fun acknowledge(token: String, attempt: Int = 0) {
        client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build()) { result ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK && attempt < 4) {
                scope.launch { delay(2000L shl attempt); acknowledge(token, attempt + 1) }
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>, authoritative: Boolean, announce: Boolean) {
        val known = Plan.values().map { it.productId }.toSet()
        val mine = purchases.filter { p -> p.products.any { it in known } }
        val active = mine.any { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        val pending = mine.any { it.purchaseState == Purchase.PurchaseState.PENDING }

        mine.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isAcknowledged }.forEach { p -> acknowledge(p.purchaseToken) }

        scope.launch {
            val wasPro = prefs.isPro.first()
            if (active) prefs.setPro(true) else if (authoritative) prefs.setPro(false)
            // Thank the user right after a purchase (or when a pending one completes) — never on every app resume.
            when {
                active && (announce || !wasPro) -> _message.value = "Toolbox Pro unlocked. Thank you!"
                pending && announce -> _message.value = "Payment pending — Pro unlocks automatically once it's confirmed."
            }
        }
    }

    fun clearMessage() { _message.value = null }
}
