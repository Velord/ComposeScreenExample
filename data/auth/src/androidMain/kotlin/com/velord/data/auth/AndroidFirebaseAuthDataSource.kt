package com.velord.data.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.ClearCredentialException
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.velord.data.auth.exception.GoogleSignInRequiredException
import com.velord.data.auth.exception.GuestRecoveryRequiredException
import com.velord.data.auth.model.GoogleIdToken
import com.velord.infrastructure.config.BuildConfigResolver
import com.velord.model.auth.FirebaseAppCheckToken
import com.velord.model.auth.GuestFirebaseIdToken
import com.velord.model.auth.GuestFirebaseUid
import com.velord.model.auth.RegisteredFirebaseIdToken
import com.velord.model.auth.RegisteredFirebaseUid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.tasks.await
import org.koin.core.annotation.Provided
import org.koin.core.annotation.Single

private const val REGISTERED_APP_NAME = "registered-auth"
private const val USER_DISABLED = "ERROR_USER_DISABLED"
private const val USER_NOT_FOUND = "ERROR_USER_NOT_FOUND"
private const val USER_TOKEN_EXPIRED = "ERROR_USER_TOKEN_EXPIRED"

@Single(binds = [FirebaseAuthDataSource::class])
internal class AndroidFirebaseAuthDataSource(
    context: Context,
    @Provided
    private val buildConfigResolver: BuildConfigResolver,
) : FirebaseAuthDataSource {

    private val appCheckProviderFactory by lazy {
        if (buildConfigResolver.isDevelopDebug()) {
            DebugAppCheckProviderFactory.getInstance()
        } else {
            PlayIntegrityAppCheckProviderFactory.getInstance()
        }
    }

    private val guestApp by lazy {
        val app = FirebaseApp.getInstance()
        FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(appCheckProviderFactory)
        app
    }

    private val registeredApp by lazy {
        val app = FirebaseApp.getApps(context)
            .firstOrNull { it.name == REGISTERED_APP_NAME }
            ?: FirebaseApp.initializeApp(context, guestApp.options, REGISTERED_APP_NAME)
        check(app.options == guestApp.options)
        FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(appCheckProviderFactory)
        app
    }

    private val appCheck by lazy { FirebaseAppCheck.getInstance(guestApp) }
    private val guestAuth by lazy { FirebaseAuth.getInstance(guestApp) }
    private val registeredAuth by lazy { FirebaseAuth.getInstance(registeredApp) }
    private val guestAuthReady by lazy { guestAuth.observeInitialAuthState() }
    private val registeredAuthReady by lazy { registeredAuth.observeInitialAuthState() }
    private val credentials by lazy { CredentialManager.create(context) }

    override suspend fun getRegisteredUserUid(): RegisteredFirebaseUid? {
        registeredAuthReady.await()
        val user = registeredAuth.currentUser ?: return null
        if (user.isAnonymous) throw GoogleSignInRequiredException()

        return RegisteredFirebaseUid(user.uid)
    }

    override suspend fun getOrCreateGuestUserUid(): GuestFirebaseUid {
        guestAuthReady.await()
        val user = guestAuth.currentUser ?: checkNotNull(guestAuth.signInAnonymously().await().user)
        if (user.isAnonymous.not()) throw GuestRecoveryRequiredException()

        return GuestFirebaseUid(user.uid)
    }

    override suspend fun signInRegisteredOrThrow(
        googleIdToken: GoogleIdToken,
    ): RegisteredFirebaseUid {
        val credential = GoogleAuthProvider.getCredential(googleIdToken.value, null)
        val user = checkNotNull(registeredAuth.signInWithCredential(credential).await().user)
        if (user.isAnonymous) throw GoogleSignInRequiredException()

        return RegisteredFirebaseUid(user.uid)
    }

    override fun signOutGuestUser() = guestAuth.signOut()

    override fun signOutRegisteredUser() = registeredAuth.signOut()

    override suspend fun clearCredentialSelection() {
        try {
            credentials.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: ClearCredentialException) {
            // Firebase sign-out does not depend on clearing Credential Manager's state.
        }
    }

    override suspend fun getGuestIdToken(refresh: Boolean): GuestFirebaseIdToken {
        guestAuthReady.await()
        val user = guestAuth.currentUser?.takeIf { it.isAnonymous }
            ?: throw GuestRecoveryRequiredException()

        return GuestFirebaseIdToken(user.readIdToken(refresh))
    }

    override suspend fun getRegisteredUserIdToken(refresh: Boolean): RegisteredFirebaseIdToken =
        RegisteredFirebaseIdToken(requireRegisteredUser().readIdToken(refresh))

    private suspend fun requireRegisteredUser(): FirebaseUser {
        registeredAuthReady.await()
        return registeredAuth.currentUser?.takeIf { it.isAnonymous.not() }
            ?: throw GoogleSignInRequiredException()
    }

    private fun FirebaseAuth.observeInitialAuthState(): Deferred<Unit> {
        val ready = CompletableDeferred<Unit>()
        addAuthStateListener(object : FirebaseAuth.AuthStateListener {

            override fun onAuthStateChanged(auth: FirebaseAuth) {
                auth.removeAuthStateListener(this)
                ready.complete(Unit)
            }
        })
        return ready
    }

    private suspend fun FirebaseUser.readIdToken(refresh: Boolean = false): String = try {
        checkNotNull(getIdToken(refresh).await().token)
    } catch (error: FirebaseAuthInvalidUserException) {
        when (error.errorCode) {
            USER_DISABLED, USER_NOT_FOUND, USER_TOKEN_EXPIRED -> {
                if (isAnonymous) throw GuestRecoveryRequiredException()

                throw GoogleSignInRequiredException()
            }
            else -> throw error
        }
    }

    override suspend fun getAppCheckToken(limitedUse: Boolean): FirebaseAppCheckToken {
        val token = if (limitedUse) {
            appCheck.limitedUseAppCheckToken.await().token
        } else {
            appCheck.getAppCheckToken(false).await().token
        }

        return FirebaseAppCheckToken(token)
    }
}
