package com.ei.ownplayer.core.permissions

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Which permission lets the app read the device's videos. Android 13 added a video-only permission; Android 12 and
 * 12L only have the storage permission, which also covers photos and audio (CLAUDE.md §2 and §7.4). The strings are
 * literals so this stays a plain Kotlin object that unit tests can call without Android.
 */
object MediaPermissionPolicy {
    const val VIDEO = "android.permission.READ_MEDIA_VIDEO"
    const val LEGACY_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"

    /** First Android release with [VIDEO]. */
    const val VIDEO_SDK = 33

    fun permissionFor(sdkInt: Int): String = if (sdkInt >= VIDEO_SDK) VIDEO else LEGACY_STORAGE
}

object MediaPermission {
    /** The permission this device needs to list videos. */
    fun permission(): String = MediaPermissionPolicy.permissionFor(Build.VERSION.SDK_INT)

    /**
     * Android 14+ "selected photos access" is deliberately treated as no access (CLAUDE.md §2): only a full
     * grant of [permission] counts.
     */
    fun isGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, permission()) == PackageManager.PERMISSION_GRANTED

    /** True when the system will no longer show the permission dialog, so the user must use app settings. */
    fun isPermanentlyDenied(context: Context, hasRequestedBefore: Boolean): Boolean {
        val activity = context.findActivity() ?: return false
        return hasRequestedBefore && !isGranted(context) &&
            !activity.shouldShowRequestPermissionRationale(permission())
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
