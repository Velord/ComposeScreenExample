package com.velord.ui.feature.demo.account.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.velord.core.resource.AppString
import com.velord.core.resource.stringResource
import com.velord.core.ui.compose.component.PlatformScreenHeader
import com.velord.core.ui.compose.preview.PreviewCombined
import com.velord.model.auth.GoogleSignInContext
import com.velord.model.billing.PlayCheckoutContext
import com.velord.ui.feature.demo.account.util.rememberGoogleSignInContext
import com.velord.ui.feature.demo.account.util.rememberPlayCheckoutContext
import com.velord.ui.feature.demo.account.viewModel.AccountDemoUiAction
import com.velord.ui.feature.demo.account.viewModel.AccountDemoUiState

@Composable
internal fun Content(
    uiState: State<AccountDemoUiState>,
    signInContext: GoogleSignInContext,
    checkoutContext: PlayCheckoutContext?,
    onAction: (AccountDemoUiAction) -> Unit,
    onBackClick: () -> Unit,
    accountContent: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlatformScreenHeader(
            title = stringResource(AppString.account_billing_demo),
            onBackClick = onBackClick,
        )

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (signInContext.isAvailable().not() && checkoutContext == null) {
                AccountDemoIcon()
                Text(stringResource(AppString.account_android_only))
            } else {
                accountContent()
                if (checkoutContext != null) {
                    val playStatusState = rememberUpdatedState(uiState.value.playSubscriptionStatus)
                    PlaySubscriptionStatusMessage(playStatusState)
                }
                AccountActions(
                    uiState = uiState,
                    signInContext = signInContext,
                    checkoutContext = checkoutContext,
                    onAction = onAction,
                )
            }
        }
    }
}

@PreviewCombined
@Composable
private fun Preview() {
    Content(
        uiState = rememberUpdatedState(AccountDemoUiState.PREVIEW),
        signInContext = rememberGoogleSignInContext(),
        checkoutContext = rememberPlayCheckoutContext(),
        onAction = {},
        onBackClick = {},
    ) {
        AccountStatusCard(rememberUpdatedState(AccountDemoUiState.PREVIEW.authState))
    }
}
