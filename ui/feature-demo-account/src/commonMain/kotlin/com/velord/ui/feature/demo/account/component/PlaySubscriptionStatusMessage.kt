package com.velord.ui.feature.demo.account.component

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import com.velord.core.resource.AppString
import com.velord.core.resource.stringResource
import com.velord.core.ui.compose.preview.PreviewCombined
import com.velord.model.billing.PlaySubscriptionStatus

@Composable
internal fun PlaySubscriptionStatusMessage(playStatusState: State<PlaySubscriptionStatus?>) {
    val message = when (playStatusState.value) {
        null -> AppString.account_play_subscription_checking
        PlaySubscriptionStatus.Found -> AppString.account_play_subscription_found
        PlaySubscriptionStatus.Pending -> AppString.account_play_subscription_pending
        PlaySubscriptionStatus.None -> AppString.account_play_subscription_none
        PlaySubscriptionStatus.Unavailable -> AppString.account_play_subscription_unavailable
    }
    Text(stringResource(message))
}

@PreviewCombined
@Composable
private fun Preview() {
    PlaySubscriptionStatusMessage(rememberUpdatedState(PlaySubscriptionStatus.Found))
}
