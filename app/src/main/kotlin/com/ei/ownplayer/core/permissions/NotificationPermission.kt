package com.ei.ownplayer.core.permissions

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Pure rule, testable without Android: the notification permission exists at run time from Android 13 on. Below that
 * notifications are allowed by default and there is nothing to ask for.
 */
object NotificationPolicy {
    /** First Android release with a run-time notification permission. */
    const val RUNTIME_SDK = 33

    fun needsRuntimeRequest(sdkInt: Int): Boolean = sdkInt >= RUNTIME_SDK
}

/**
 * `POST_NOTIFICATIONS` is requested only when the user first asks for background audio: picking "Play as audio" in
 * the player, or turning Settings → Background play on. Never at launch or when a video starts (§5.1.1). On Android 12
 * it is never requested at all.
 */
object NotificationPermission {
    // A literal, not Manifest.permission: this name only exists from Android 13, and every use is behind shouldAsk.
    const val PERMISSION = "android.permission.POST_NOTIFICATIONS"

    @Volatile private var askedThisProcess = false

    fun isGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** True once per process, only on Android 13 and later, and only while not granted. */
    fun shouldAsk(context: Context): Boolean {
        if (!NotificationPolicy.needsRuntimeRequest(Build.VERSION.SDK_INT)) return false
        if (askedThisProcess || isGranted(context)) return false
        askedThisProcess = true
        return true
    }
}
