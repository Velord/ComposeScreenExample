package com.velord.model.auth

import android.app.Activity
import java.lang.ref.WeakReference

actual sealed class GoogleSignInContext {

    actual class Available(activity: Activity) : GoogleSignInContext() {

        private val reference = WeakReference(activity)
        val activity: Activity? get() = reference.get()
    }

    actual object Unavailable : GoogleSignInContext()

    actual fun isAvailable(): Boolean = this is Available
}
