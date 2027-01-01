package com.velord.data.auth

import com.velord.data.auth.model.GoogleIdToken
import com.velord.model.auth.GoogleSignInContext

interface GoogleSignInDataSource {
    suspend fun getGoogleIdToken(context: GoogleSignInContext.Available): GoogleIdToken?
}
