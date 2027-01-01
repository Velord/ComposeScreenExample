package com.velord.data.billing.platform

import com.velord.data.billing.PlayBillingDataSource
import com.velord.data.billing.model.PurchaseTokenRoster
import com.velord.model.billing.PlayCheckout
import com.velord.model.billing.PlayCheckoutContext
import com.velord.model.billing.PlaySubscriptionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.koin.core.annotation.Single

@Single(binds = [PlayBillingDataSource::class])
internal class DesktopPlayBillingDataSource : PlayBillingDataSource {

    override suspend fun getSubscriptionStatus(): PlaySubscriptionStatus =
        PlaySubscriptionStatus.Unavailable

    override suspend fun launchSubscriptionCheckout(
        context: PlayCheckoutContext,
        checkout: PlayCheckout,
    ): Boolean = false

    override suspend fun openSubscriptionManagement(): Boolean = false

    override fun getSubscriptionTokenRosterFlow(
        refreshFlow: Flow<*>,
    ): Flow<PurchaseTokenRoster> = emptyFlow()
}
