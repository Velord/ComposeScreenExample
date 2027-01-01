package com.velord.model.billing

import android.app.Activity
import java.lang.ref.WeakReference

actual class PlayCheckoutContext(activity: Activity) {

    private val reference = WeakReference(activity)
    val activity: Activity? get() = reference.get()
}
