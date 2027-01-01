package com.velord.data.billing.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.Purchase.PurchaseState
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.velord.data.billing.PlayBillingDataSource
import com.velord.data.billing.model.PurchaseTokenRoster
import com.velord.infrastructure.config.BuildConfigResolver
import com.velord.model.billing.PlayCheckout
import com.velord.model.billing.PlayCheckoutContext
import com.velord.model.billing.PlaySubscriptionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.annotation.Provided
import org.koin.core.annotation.Single
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val TAG = "AndroidPlayBillingDataSource"
private const val PLAY_STORE_PACKAGE = "com.android.vending"
private const val PLAY_SUBSCRIPTION_URL = "https://play.google.com/store/account/subscriptions"

@Single(binds = [PlayBillingDataSource::class])
internal class AndroidPlayBillingDataSource(
    private val context: Context,
    @Provided buildConfigResolver: BuildConfigResolver,
) : PlayBillingDataSource {

    private val productId = buildConfigResolver.getPlayProductId()
    private val clientMutex = Mutex()
    private val purchaseUpdateFlow = MutableSharedFlow<PurchaseTokenRoster>(extraBufferCapacity = 1)
    private var billingClient: BillingClient? = null
    private var observerCount = 0

    @Volatile
    private var checkoutResult: CompletableDeferred<Boolean>? = null

    override suspend fun getSubscriptionStatus(): PlaySubscriptionStatus {
        val roster = loadSubscriptionPurchaseRoster() ?: return PlaySubscriptionStatus.Unavailable

        return when {
            roster.any { it.purchaseState == PurchaseState.PURCHASED } ->
                PlaySubscriptionStatus.Found
            roster.any { it.purchaseState == PurchaseState.PENDING } ->
                PlaySubscriptionStatus.Pending
            else -> PlaySubscriptionStatus.None
        }
    }

    override suspend fun launchSubscriptionCheckout(
        context: PlayCheckoutContext,
        checkout: PlayCheckout,
    ): Boolean = withContext(Dispatchers.Main.immediate) {
        if (productId.isBlank() || checkout.product != productId) return@withContext false

        val result = CompletableDeferred<Boolean>()
        try {
            val didLaunch = withReadyBillingClient open@{ client ->
                if (checkoutResult != null) return@open false

                val params = getCheckoutParams(client, checkout) ?: return@open false
                val activity = context.activity ?: return@open false
                if (activity.isFinishing || activity.isDestroyed) return@open false

                checkoutResult = result
                val responseCode = client.launchBillingFlow(activity, params).responseCode
                if (responseCode != BillingClient.BillingResponseCode.OK) {
                    Log.w(TAG, "Unable to open Play checkout: $responseCode")
                }
                responseCode == BillingClient.BillingResponseCode.OK
            }
            didLaunch == true && withTimeoutOrNull(5.minutes) { result.await() } == true
        } finally {
            withContext(NonCancellable) {
                clientMutex.withLock {
                    if (checkoutResult === result) checkoutResult = null
                    closeIdleClient()
                }
            }
        }
    }

    override suspend fun openSubscriptionManagement(): Boolean = withContext(
        Dispatchers.Main.immediate,
    ) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_SUBSCRIPTION_URL))
            .setPackage(PLAY_STORE_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    override fun getSubscriptionTokenRosterFlow(
        refreshFlow: Flow<*>,
    ): Flow<PurchaseTokenRoster> {
        if (productId.isBlank()) return emptyFlow()

        return flow {
            clientMutex.withLock { observerCount++ }
            try {
                val tokenRosterFlow = refreshFlow.mapNotNull {
                    loadSubscriptionPurchaseRoster()?.let(::selectSubscriptionTokenRoster)
                }
                emitAll(merge(purchaseUpdateFlow, tokenRosterFlow))
            } finally {
                withContext(NonCancellable) {
                    clientMutex.withLock {
                        observerCount--
                        closeIdleClient()
                    }
                }
            }
        }
    }

    private suspend fun loadSubscriptionPurchaseRoster() = withReadyBillingClient { client ->
        querySubscriptionPurchaseRoster(client)?.filter(::isMatchingSubscription)
    }

    private suspend fun <T> withReadyBillingClient(
        operation: suspend (BillingClient) -> T,
    ): T? = clientMutex.withLock {
        if (productId.isBlank()) return@withLock null

        try {
            val client = billingClient ?: createBillingClient().also { billingClient = it }
            withTimeoutOrNull(5.seconds) {
                val isReady = when (client.connectionState) {
                    BillingClient.ConnectionState.CONNECTED -> true
                    BillingClient.ConnectionState.DISCONNECTED -> connectBillingClient(client)
                    else -> false
                }
                if (isReady) operation(client) else null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Log.w(TAG, "Play Billing request failed")
            null
        } finally {
            closeIdleClient()
        }
    }

    private fun closeIdleClient() {
        if (observerCount > 0 || checkoutResult != null) return

        billingClient?.endConnection()
        billingClient = null
    }

    private fun createBillingClient() = BillingClient.newBuilder(context.applicationContext)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .setListener { result, purchaseRoster ->
            val responseCode = result.responseCode
            checkoutResult?.complete(
                responseCode == BillingClient.BillingResponseCode.OK ||
                    responseCode == BillingClient.BillingResponseCode.USER_CANCELED,
            )
            if (responseCode == BillingClient.BillingResponseCode.OK &&
                purchaseRoster != null
            ) {
                val matchingPurchaseRoster = purchaseRoster.filter(::isMatchingSubscription)
                purchaseUpdateFlow.tryEmit(selectSubscriptionTokenRoster(matchingPurchaseRoster))
            }
        }
        .build()

    private suspend fun connectBillingClient(
        client: BillingClient,
    ): Boolean = suspendCancellableCoroutine { continuation ->
        client.startConnection(object : BillingClientStateListener {

            override fun onBillingSetupFinished(result: BillingResult) {
                if (continuation.isActive) {
                    continuation.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
                }
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    private suspend fun querySubscriptionPurchaseRoster(client: BillingClient): List<Purchase>? {
        if (client.isReady.not()) return null

        return suspendCancellableCoroutine { callback ->
            val parameters = QueryPurchasesParams
                .newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
            client.queryPurchasesAsync(parameters) { result, purchases ->
                if (callback.isActive.not()) return@queryPurchasesAsync

                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    callback.resume(purchases)
                } else {
                    val failure = IllegalStateException("Play purchases unavailable")
                    callback.resumeWithException(failure)
                }
            }
        }
    }

    private suspend fun getCheckoutParams(
        client: BillingClient,
        checkout: PlayCheckout,
    ): BillingFlowParams? {
        val details = queryProductDetails(client, checkout.product) ?: return null
        val offer = details.subscriptionOfferDetails?.firstOrNull {
            it.basePlanId == checkout.basePlan && it.offerId == null
        } ?: return null

        val plan = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offer.offerToken)
            .build()
        return BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(plan))
            .setObfuscatedAccountId(checkout.accountTag)
            .build()
    }

    private suspend fun queryProductDetails(
        client: BillingClient,
        product: String,
    ): ProductDetails? = suspendCancellableCoroutine { callback ->
        val item = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(product)
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(item)).build()
        client.queryProductDetailsAsync(params) { result, details ->
            if (callback.isActive.not()) return@queryProductDetailsAsync

            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                callback.resume(details.productDetailsList.singleOrNull())
            } else {
                Log.w(TAG, "Play subscription product lookup failed: ${result.responseCode}")
                callback.resume(null)
            }
        }
    }

    private fun isMatchingSubscription(purchase: Purchase): Boolean =
        purchase.productsList.any { it.productId == productId }

    private fun selectSubscriptionTokenRoster(purchaseRoster: List<Purchase>): PurchaseTokenRoster {
        val tokenRoster = purchaseRoster
            .mapNotNull { purchase ->
                when (purchase.purchaseState) {
                    PurchaseState.PURCHASED, PurchaseState.PENDING -> purchase.purchaseToken
                    else -> null
                }
            }
            .distinct()
        return PurchaseTokenRoster(tokenRoster)
    }
}
