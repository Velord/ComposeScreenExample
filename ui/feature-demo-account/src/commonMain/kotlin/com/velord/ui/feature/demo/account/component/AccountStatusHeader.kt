package com.velord.ui.feature.demo.account.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.velord.core.resource.AppString
import com.velord.core.resource.stringResource
import com.velord.core.ui.compose.preview.PreviewCombined
import com.velord.model.auth.AuthState
import com.velord.ui.feature.demo.account.previewGuestAuth

@Composable
internal fun AccountStatusHeader(authState: State<AuthState>) {
    val title = when (authState.value) {
        AuthState.Initializing -> AppString.account_auth_initializing
        is AuthState.Guest -> AppString.account_guest
        is AuthState.Registered -> AppString.account_google
        AuthState.Failed -> AppString.account_auth_failed
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AccountDemoIcon()
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@PreviewCombined
@Composable
private fun Preview() {
    AccountStatusHeader(rememberUpdatedState(previewGuestAuth))
}
