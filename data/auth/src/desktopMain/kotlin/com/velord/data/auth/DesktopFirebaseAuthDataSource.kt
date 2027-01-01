package com.velord.data.auth

import com.velord.data.auth.exception.FirebaseAuthUnavailableException
import com.velord.data.auth.model.GoogleIdToken
import com.velord.model.auth.FirebaseAppCheckToken
import com.velord.model.auth.GuestFirebaseIdToken
import com.velord.model.auth.GuestFirebaseUid
import com.velord.model.auth.RegisteredFirebaseIdToken
import com.velord.model.auth.RegisteredFirebaseUid
import org.koin.core.annotation.Single

@Single(binds = [FirebaseAuthDataSource::class])
internal class DesktopFirebaseAuthDataSource : FirebaseAuthDataSource {

    override suspend fun getRegisteredUserUid(): RegisteredFirebaseUid? = null

    override suspend fun signInRegisteredOrThrow(
        googleIdToken: GoogleIdToken,
    ): RegisteredFirebaseUid = failUnavailable()

    override fun signOutGuestUser(): Unit = failUnavailable()

    override fun signOutRegisteredUser(): Unit = failUnavailable()

    override suspend fun clearCredentialSelection(): Unit = failUnavailable()

    override suspend fun getOrCreateGuestUserUid(): GuestFirebaseUid = failUnavailable()

    override suspend fun getGuestIdToken(refresh: Boolean): GuestFirebaseIdToken = failUnavailable()

    override suspend fun getRegisteredUserIdToken(refresh: Boolean): RegisteredFirebaseIdToken =
        failUnavailable()

    override suspend fun getAppCheckToken(
        limitedUse: Boolean,
    ): FirebaseAppCheckToken = failUnavailable()

    private fun failUnavailable(): Nothing = throw FirebaseAuthUnavailableException()
}
