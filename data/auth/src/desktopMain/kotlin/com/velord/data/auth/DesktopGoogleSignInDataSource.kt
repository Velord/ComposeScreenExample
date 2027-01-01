package com.velord.data.auth

import com.velord.data.auth.exception.GoogleSignInUnavailableException
import com.velord.data.auth.model.GoogleIdToken
import com.velord.model.auth.GoogleSignInContext
import org.koin.core.annotation.Single

@Single(binds = [GoogleSignInDataSource::class])
internal class DesktopGoogleSignInDataSource : GoogleSignInDataSource {

    override suspend fun getGoogleIdToken(
        context: GoogleSignInContext.Available
    ): GoogleIdToken = failUnavailable()

    private fun failUnavailable(): Nothing = throw GoogleSignInUnavailableException()
}
