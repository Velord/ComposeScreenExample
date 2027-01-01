package com.velord.usecase.auth

import com.velord.model.auth.AuthState
import kotlinx.coroutines.flow.Flow

fun interface GetAuthStateUC : () -> Flow<AuthState>
