package dev.blackout.player.core.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/** `POST_NOTIFICATIONS` is requested only when playback first starts, never at launch (§5.1.1). */
object NotificationPermission {
    const val PERMISSION = Manifest.permission.POST_NOTIFICATIONS

    @Volatile private var askedThisProcess = false

    fun isGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** True once per process and only while not granted. */
    fun shouldAsk(context: Context): Boolean {
        if (askedThisProcess || isGranted(context)) return false
        askedThisProcess = true
        return true
    }
}
