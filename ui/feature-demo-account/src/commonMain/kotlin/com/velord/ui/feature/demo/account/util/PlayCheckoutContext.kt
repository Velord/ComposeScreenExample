package com.velord.ui.feature.demo.account.util

import androidx.compose.runtime.Composable
import com.velord.model.billing.PlayCheckoutContext

@Composable
internal expect fun rememberPlayCheckoutContext(): PlayCheckoutContext?
