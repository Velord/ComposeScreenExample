package com.velord.data.gateway.billing

import com.velord.data.billing.PlayBillingDataSource
import com.velord.data.billing.model.PurchaseTokenRoster
import com.velord.model.billing.PlayCheckout
import com.velord.model.billing.PlayCheckoutContext
import com.velord.model.billing.PlaySubscriptionStatus
import kotlinx.coroutines.flow.Flow
import org.koin.core.annotation.Single

@Single
class BillingGateway(private val billing: PlayBillingDataSource) {

    suspend fun getSubscriptionStatus(): PlaySubscriptionStatus = billing.getSubscriptionStatus()

    suspend fun openSubscriptionManagement(): Boolean = billing.openSubscriptionManagement()

    suspend fun launchSubscriptionCheckout(
        context: PlayCheckoutContext,
        checkout: PlayCheckout,
    ): Boolean = billing.launchSubscriptionCheckout(context, checkout)

    internal fun getSubscriptionTokenRosterFlow(refreshFlow: Flow<*>): Flow<PurchaseTokenRoster> =
        billing.getSubscriptionTokenRosterFlow(refreshFlow)
}
