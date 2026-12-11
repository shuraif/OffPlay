package dev.blackout.player.core.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

object MediaPermission {
    const val PERMISSION = Manifest.permission.READ_MEDIA_VIDEO

    /**
     * Android 14+ "selected photos access" is deliberately treated as no access (CLAUDE.md §2): only a full
     * grant of [PERMISSION] counts.
     */
    fun isGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** True when the system will no longer show the permission dialog, so the user must use app settings. */
    fun isPermanentlyDenied(context: Context, hasRequestedBefore: Boolean): Boolean {
        val activity = context.findActivity() ?: return false
        return hasRequestedBefore && !isGranted(context) &&
            !activity.shouldShowRequestPermissionRationale(PERMISSION)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
