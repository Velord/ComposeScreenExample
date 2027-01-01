package com.velord.ui.feature.demo.account.viewModel

import com.velord.core.resource.AppString
import com.velord.core.resource.AppStringResource
import com.velord.model.auth.AuthState
import com.velord.model.billing.PlaySubscriptionStatus
import com.velord.ui.feature.demo.account.previewGuestAuth

data class AccountDemoUiState(
    val authState: AuthState,
    val playSubscriptionStatus: PlaySubscriptionStatus?,
    val isAccountBusy: Boolean,
    val isCheckoutInProgress: Boolean,
    val hasBillingActionFailed: Boolean,
    val isSubscriptionCheckoutAvailable: Boolean,
    val canSubscribe: Boolean,
    val subscribeLabel: AppStringResource,
    val refreshLabel: AppStringResource,
    val canSignOutWhileBusy: Boolean = false,
) {

    companion object {
        val DEFAULT = AccountDemoUiState(
            authState = AuthState.Initializing,
            playSubscriptionStatus = null,
            isAccountBusy = false,
            isCheckoutInProgress = false,
            hasBillingActionFailed = false,
            isSubscriptionCheckoutAvailable = false,
            canSubscribe = false,
            subscribeLabel = AppString.account_sign_in_to_subscribe,
            refreshLabel = AppString.account_check_billing,
        )

        internal val PREVIEW = DEFAULT.copy(
            authState = previewGuestAuth,
            playSubscriptionStatus = PlaySubscriptionStatus.None,
        )
    }
}
