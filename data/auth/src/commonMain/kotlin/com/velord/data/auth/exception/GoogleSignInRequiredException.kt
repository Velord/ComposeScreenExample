package com.velord.data.auth.exception

class GoogleSignInRequiredException : IllegalStateException(
    "Resume Google sign-in or sign out to return to your guest account.",
)
