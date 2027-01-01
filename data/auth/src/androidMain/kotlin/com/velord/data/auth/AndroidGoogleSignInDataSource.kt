package com.velord.data.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.velord.data.auth.model.GoogleIdToken
import com.velord.infrastructure.config.BuildConfigResolver
import com.velord.model.auth.GoogleSignInContext
import com.velord.model.auth.exception.MissingGoogleWebClientIdException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Provided
import org.koin.core.annotation.Single

@Single(binds = [GoogleSignInDataSource::class])
internal class AndroidGoogleSignInDataSource(
    context: Context,
    @Provided private val buildConfigResolver: BuildConfigResolver,
) : GoogleSignInDataSource {

    private val credentials by lazy { CredentialManager.create(context) }

    override suspend fun getGoogleIdToken(
        context: GoogleSignInContext.Available,
    ): GoogleIdToken? = withContext(Dispatchers.Main) {
        val activity = context.activity ?: return@withContext null
        if (activity.isFinishing || activity.isDestroyed) return@withContext null

        val webClientId = buildConfigResolver.getGoogleWebClientId()
        if (webClientId.isBlank()) throw MissingGoogleWebClientIdException()

        val option = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        // We do not need specifically activity, try to use context we provide in params.
        // this will be easier a lot !!!
        val credential = try {
            credentials.getCredential(activity, request).credential
        } catch (_: GetCredentialCancellationException) {
            // The account has not changed when the user dismisses the picker.
            return@withContext null
        }
        check(credential is CustomCredential)
        check(credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)

        GoogleIdToken(GoogleIdTokenCredential.createFrom(credential.data).idToken)
    }
}
