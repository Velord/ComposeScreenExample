package com.velord.ui.feature.demo.account.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.velord.core.resource.AppString
import com.velord.core.resource.stringResource
import com.velord.core.ui.compose.preview.PreviewCombined
import com.velord.model.auth.AuthState
import com.velord.ui.feature.demo.account.previewGuestAuth

@Composable
fun AccountStatusCard(
    authState: State<AuthState>,
    accountContent: @Composable () -> Unit = {},
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AccountStatusHeader(authState)
            val currentAuth = authState.value
            val firebaseUid = when (currentAuth) {
                is AuthState.Guest -> currentAuth.firebaseUserUid.value
                is AuthState.Registered -> currentAuth.firebaseUserUid.value
                else -> null
            }
            if (firebaseUid != null) {
                AccountId(
                    idState = rememberUpdatedState(firebaseUid),
                    label = stringResource(AppString.account_firebase_uid),
                )
            }
            accountContent()
        }
    }
}

@PreviewCombined
@Composable
private fun Preview() {
    AccountStatusCard(rememberUpdatedState(previewGuestAuth))
}
