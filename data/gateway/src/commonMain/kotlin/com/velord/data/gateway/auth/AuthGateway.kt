package com.velord.data.gateway.auth

import com.velord.data.appstate.AppStateDataSource
import com.velord.data.auth.FirebaseAuthDataSource
import com.velord.data.auth.GoogleSignInDataSource
import com.velord.data.auth.exception.GoogleSignInRequiredException
import com.velord.data.auth.exception.GuestRecoveryRequiredException
import com.velord.model.auth.AuthState
import com.velord.model.auth.GoogleSignInContext
import com.velord.model.auth.GuestFirebaseUid
import com.velord.model.auth.RegisteredFirebaseUid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import kotlin.concurrent.Volatile

internal class AuthSelection(
    val generation: Long,
    val registeredUid: RegisteredFirebaseUid?
)

// Keep selection state for the application scope.
@Single
class AuthGateway(
    private val appState: AppStateDataSource,
    private val firebaseAuthDataSource: FirebaseAuthDataSource,
    private val googleSignInDatSource: GoogleSignInDataSource,
) {

    private val sessionLock = Mutex()

    @Volatile
    internal var sessionGeneration = 0L
        private set

    fun getAuthStateFlow(): Flow<AuthState> = appState.authStateFlow

    suspend fun refreshSession() {
        refreshSelection()
    }

    internal suspend fun refreshSelection(): AuthSelection = try {
        var selection = getCurrentSelection()
        if (selection.registeredUid == null) {
            publishAuthState(selection, AuthState.Initializing)
        }
        val guestUid = try {
            validateGuest(selection)
        } catch (_: GuestRecoveryRequiredException) {
            selection = recoverGuest(selection)
            validateGuest(selection)
        }

        if (selection.registeredUid != null) {
            try {
                firebaseAuthDataSource.getRegisteredUserIdToken()
            } catch (_: GoogleSignInRequiredException) {
                selection = signOutFromGoogle(selection, AuthState.Guest(guestUid))
            } catch (e: Exception) {
                requireCurrent(selection)
                throw e
            }
        }

        requireCurrent(selection)
        selection
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        failInitialization()
        throw e
    }

    private suspend fun validateGuest(selection: AuthSelection): GuestFirebaseUid = try {
        val guestUid = ensureGuestSession(selection)
        firebaseAuthDataSource.getGuestIdToken()
        requireCurrent(selection)
        guestUid
    } catch (e: GuestRecoveryRequiredException) {
        publishAuthState(selection, AuthState.Initializing)
        throw e
    } catch (e: Exception) {
        requireCurrent(selection)
        throw e
    }

    private suspend fun publishAuthState(selection: AuthSelection, state: AuthState) {
        sessionLock.withLock {
            requireCurrent(selection)
            appState.authStateFlow.value = state
        }
    }

    suspend fun signInWithGoogle(context: GoogleSignInContext.Available): Boolean {
        val startingSelection = refreshSelection()
        if (startingSelection.registeredUid != null) return false
        if (isCurrent(startingSelection).not()) return false

        val googleIdToken = googleSignInDatSource.getGoogleIdToken(context) ?: return false

        return sessionLock.withLock {
            if (isCurrent(startingSelection).not()) return false

            withContext(NonCancellable) {
                val registeredUid = firebaseAuthDataSource.signInRegisteredOrThrow(googleIdToken)
                sessionGeneration += 1
                appState.authStateFlow.value = AuthState.Registered(registeredUid)
                true
            }
        }
    }

    internal suspend fun getCurrentSelection(): AuthSelection = sessionLock.withLock {
        try {
            AuthSelection(sessionGeneration, firebaseAuthDataSource.getRegisteredUserUid())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failInitialization()
            throw e
        }
    }

    internal fun isCurrent(selection: AuthSelection) = selection.generation == sessionGeneration

    suspend fun signOutFromGoogle() {
        signOutFromGoogle(getCurrentSelection())
        refreshSelection()
    }

    internal suspend fun signOutFromGoogle(
        selection: AuthSelection,
        nextState: AuthState = AuthState.Initializing,
    ): AuthSelection = sessionLock.withLock {
        requireCurrent(selection)
        if (selection.registeredUid == null) return@withLock selection

        sessionGeneration += 1
        firebaseAuthDataSource.signOutRegisteredUser()
        appState.authStateFlow.value = nextState
        firebaseAuthDataSource.clearCredentialSelection()

        AuthSelection(sessionGeneration, null)
    }

    // Discard the guest UID only after Firebase or the backend confirms recovery is needed.
    internal suspend fun recoverGuest(
        selection: AuthSelection,
    ): AuthSelection = sessionLock.withLock {
        requireCurrent(selection)
        sessionGeneration += 1
        firebaseAuthDataSource.signOutGuestUser()
        appState.authStateFlow.value = AuthState.Initializing

        AuthSelection(sessionGeneration, selection.registeredUid)
    }

    internal fun requireCurrent(selection: AuthSelection) {
        if (isCurrent(selection).not()) throw CancellationException("Account selection changed")
    }

    internal suspend fun ensureGuestSession(
        selection: AuthSelection,
    ): GuestFirebaseUid = sessionLock.withLock {
        requireCurrent(selection)
        try {
            val guestUid = firebaseAuthDataSource.getOrCreateGuestUserUid()
            val registeredUid = selection.registeredUid
            appState.authStateFlow.value = if (registeredUid == null) {
                AuthState.Guest(guestUid)
            } else {
                AuthState.Registered(registeredUid)
            }
            guestUid
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failInitialization()
            throw e
        }
    }

    private fun failInitialization() {
        if (appState.authStateFlow.value.isInitializing()) {
            appState.authStateFlow.value = AuthState.Failed
        }
    }
}
