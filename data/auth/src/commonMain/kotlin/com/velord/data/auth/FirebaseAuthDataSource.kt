package com.velord.data.auth

import com.velord.data.auth.model.GoogleIdToken
import com.velord.model.auth.FirebaseAppCheckToken
import com.velord.model.auth.GuestFirebaseIdToken
import com.velord.model.auth.GuestFirebaseUid
import com.velord.model.auth.RegisteredFirebaseIdToken
import com.velord.model.auth.RegisteredFirebaseUid

interface FirebaseAuthDataSource {

    suspend fun getRegisteredUserUid(): RegisteredFirebaseUid?
    suspend fun signInRegisteredOrThrow(googleIdToken: GoogleIdToken): RegisteredFirebaseUid
    fun signOutGuestUser()
    fun signOutRegisteredUser()
    suspend fun clearCredentialSelection()
    suspend fun getOrCreateGuestUserUid(): GuestFirebaseUid
    suspend fun getGuestIdToken(refresh: Boolean = false): GuestFirebaseIdToken
    suspend fun getRegisteredUserIdToken(refresh: Boolean = false): RegisteredFirebaseIdToken
    suspend fun getAppCheckToken(limitedUse: Boolean): FirebaseAppCheckToken
}
