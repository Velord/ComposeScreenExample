package com.velord.usecase.auth

import com.velord.model.auth.GoogleSignInContext

fun interface SignInWithGoogleUC : suspend (GoogleSignInContext.Available) -> Unit
