package com.velord.ui.feature.demo.account.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.velord.core.resource.AppString
import com.velord.core.resource.stringResource
import com.velord.core.ui.compose.preview.PreviewCombined
import com.velord.model.auth.GoogleSignInContext
import com.velord.model.billing.PlayCheckoutContext
import com.velord.ui.feature.demo.account.util.rememberGoogleSignInContext
import com.velord.ui.feature.demo.account.util.rememberPlayCheckoutContext
import com.velord.ui.feature.demo.account.viewModel.AccountDemoUiAction
import com.velord.ui.feature.demo.account.viewModel.AccountDemoUiState

@Composable
internal fun AccountActions(
    uiState: State<AccountDemoUiState>,
    signInContext: GoogleSignInContext,
    checkoutContext: PlayCheckoutContext?,
    onAction: (AccountDemoUiAction) -> Unit,
) {
    val state = uiState.value
    val isRegistered = state.authState.isRegistered()
    if (signInContext is GoogleSignInContext.Available &&
        (isRegistered || state.authState.isGuest())
    ) {
        val canSignOut = isRegistered && state.canSignOutWhileBusy
        Button(
            onClick = {
                if (isRegistered) onAction(AccountDemoUiAction.SignOut)
                else onAction(AccountDemoUiAction.SignIn(signInContext))
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = (canSignOut || state.isAccountBusy.not()) && state.isCheckoutInProgress.not(),
        ) {
            val label = if (isRegistered) AppString.account_sign_out else AppString.account_sign_in
            Text(stringResource(label))
        }
    }
    if (checkoutContext != null) {
        SubscriptionActions(
            uiState = uiState,
            checkoutContext = checkoutContext,
            onAction = onAction,
        )
    }
    OutlinedButton(
        onClick = { onAction(AccountDemoUiAction.Refresh) },
        modifier = Modifier.fillMaxWidth(),
        enabled = state.isAccountBusy.not(),
    ) {
        Text(stringResource(state.refreshLabel))
    }
}

@Composable
private fun SubscriptionActions(
    uiState: State<AccountDemoUiState>,
    checkoutContext: PlayCheckoutContext,
    onAction: (AccountDemoUiAction) -> Unit,
) {
    val state = uiState.value
    SubscribeButton(
        uiState = uiState,
        checkoutContext = checkoutContext,
        onAction = onAction,
    )
    OutlinedButton(
        onClick = { onAction(AccountDemoUiAction.ManageSubscription) },
        modifier = Modifier.fillMaxWidth(),
        enabled = state.isCheckoutInProgress.not(),
    ) {
        Text(stringResource(AppString.account_manage_subscription))
    }
    if (state.hasBillingActionFailed) {
        Text(
            text = stringResource(AppString.account_open_billing_failed),
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun SubscribeButton(
    uiState: State<AccountDemoUiState>,
    checkoutContext: PlayCheckoutContext,
    onAction: (AccountDemoUiAction) -> Unit,
) {
    val state = uiState.value
    if (state.isSubscriptionCheckoutAvailable.not()) return

    Button(
        onClick = { onAction(AccountDemoUiAction.Subscribe(checkoutContext)) },
        modifier = Modifier.fillMaxWidth(),
        enabled = state.canSubscribe,
    ) {
        Text(stringResource(state.subscribeLabel))
    }
}

@PreviewCombined
@Composable
private fun Preview() {
    Column {
        AccountActions(
            uiState = rememberUpdatedState(AccountDemoUiState.PREVIEW),
            signInContext = rememberGoogleSignInContext(),
            checkoutContext = rememberPlayCheckoutContext(),
            onAction = {},
        )
    }
}
