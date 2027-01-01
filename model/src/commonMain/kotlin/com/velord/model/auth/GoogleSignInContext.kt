package com.velord.model.auth

expect sealed class GoogleSignInContext {
    fun isAvailable(): Boolean

    class Available : GoogleSignInContext
    object Unavailable : GoogleSignInContext
}
