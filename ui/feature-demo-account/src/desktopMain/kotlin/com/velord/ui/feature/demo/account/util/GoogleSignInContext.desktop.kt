package com.velord.ui.feature.demo.account.util

import androidx.compose.runtime.Composable
import com.velord.model.auth.GoogleSignInContext

@Composable
internal actual fun rememberGoogleSignInContext(): GoogleSignInContext =
    GoogleSignInContext.Unavailable
