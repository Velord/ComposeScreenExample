package com.velord.ui.feature.demo.account.util

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.velord.model.auth.GoogleSignInContext

@Composable
internal actual fun rememberGoogleSignInContext(): GoogleSignInContext {
    val activity = LocalActivity.current ?: return GoogleSignInContext.Unavailable

    return remember(activity) { GoogleSignInContext.Available(activity) }
}
