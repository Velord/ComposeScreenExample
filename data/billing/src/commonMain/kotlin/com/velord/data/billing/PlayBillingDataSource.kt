package com.velord.data.billing

import com.velord.data.billing.model.PurchaseTokenRoster
import com.velord.model.billing.PlayCheckout
import com.velord.model.billing.PlayCheckoutContext
import com.velord.model.billing.PlaySubscriptionStatus
import kotlinx.coroutines.flow.Flow

interface PlayBillingDataSource {
    suspend fun getSubscriptionStatus(): PlaySubscriptionStatus
    suspend fun launchSubscriptionCheckout(
        context: PlayCheckoutContext,
        checkout: PlayCheckout,
    ): Boolean
    suspend fun openSubscriptionManagement(): Boolean
    fun getSubscriptionTokenRosterFlow(refreshFlow: Flow<*>): Flow<PurchaseTokenRoster>
}
