package com.velord.ui.feature.demo.account.viewModel

import com.velord.model.auth.GoogleSignInContext
import com.velord.model.billing.PlayCheckoutContext

sealed interface AccountDemoUiAction {
    data object Refresh : AccountDemoUiAction
    data class SignIn(val context: GoogleSignInContext.Available) : AccountDemoUiAction
    data object SignOut : AccountDemoUiAction
    data class Subscribe(val context: PlayCheckoutContext) : AccountDemoUiAction
    data object ManageSubscription : AccountDemoUiAction
}
