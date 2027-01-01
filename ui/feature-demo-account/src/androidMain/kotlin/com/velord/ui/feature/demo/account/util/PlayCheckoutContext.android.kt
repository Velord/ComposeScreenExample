package com.velord.ui.feature.demo.account.util

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.velord.model.billing.PlayCheckoutContext

@Composable
internal actual fun rememberPlayCheckoutContext(): PlayCheckoutContext? {
    val activity = LocalActivity.current ?: return null

    return remember(activity) { PlayCheckoutContext(activity) }
}
