package com.velord.model.auth

actual sealed class GoogleSignInContext {
    actual class Available private constructor() : GoogleSignInContext()
    actual object Unavailable : GoogleSignInContext()

    actual fun isAvailable(): Boolean = this is Available
}
