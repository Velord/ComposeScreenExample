package com.velord.ui.feature.demo.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velord.core.ui.compose.preview.PreviewCombined
import com.velord.model.auth.AuthState
import com.velord.model.auth.GuestFirebaseUid
import com.velord.ui.feature.demo.account.component.AccountStatusCard
import com.velord.ui.feature.demo.account.component.Content
import com.velord.ui.feature.demo.account.util.rememberGoogleSignInContext
import com.velord.ui.feature.demo.account.util.rememberPlayCheckoutContext
import com.velord.ui.feature.demo.account.viewModel.AccountDemoUiAction
import com.velord.ui.feature.demo.account.viewModel.AccountDemoUiState
import com.velord.ui.feature.demo.account.viewModel.AccountDemoVM

@Composable
fun AccountDemoScreen(
    viewModel: AccountDemoVM,
    onBackClick: () -> Unit,
) {
    val uiState = viewModel.uiStateFlow.collectAsStateWithLifecycle()

    AccountDemoScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
    ) {
        AccountStatusCard(rememberUpdatedState(uiState.value.authState))
    }
}

@Composable
fun AccountDemoScreen(
    uiState: State<AccountDemoUiState>,
    onAction: (AccountDemoUiAction) -> Unit,
    onBackClick: () -> Unit,
    accountContent: @Composable () -> Unit,
) {
    val signInContext = rememberGoogleSignInContext()
    val checkoutContext = rememberPlayCheckoutContext()

    if (signInContext.isAvailable() || checkoutContext != null) {
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            onAction(AccountDemoUiAction.Refresh)
        }
    }

    Content(
        uiState = uiState,
        signInContext = signInContext,
        checkoutContext = checkoutContext,
        onAction = onAction,
        onBackClick = onBackClick,
        accountContent = accountContent,
    )
}

internal val previewGuestAuth = AuthState.Guest(GuestFirebaseUid("preview-firebase-guest"))

@PreviewCombined
@Composable
private fun Preview() {
    AccountDemoScreen(
        uiState = rememberUpdatedState(AccountDemoUiState.PREVIEW),
        onAction = {},
        onBackClick = {},
    ) {
        AccountStatusCard(rememberUpdatedState(AccountDemoUiState.PREVIEW.authState))
    }
}
