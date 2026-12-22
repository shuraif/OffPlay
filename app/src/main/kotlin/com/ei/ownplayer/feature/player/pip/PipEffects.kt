package com.ei.ownplayer.feature.player.pip

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.app.OnPictureInPictureModeChangedProvider
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer

/** True while the activity is shown as the small picture-in-picture window. */
@Composable
fun rememberInPipMode(activity: Activity?): Boolean {
    var inPip by remember(activity) { mutableStateOf(activity?.isInPictureInPictureMode == true) }
    DisposableEffect(activity) {
        val provider = activity as? OnPictureInPictureModeChangedProvider
        val listener = Consumer<PictureInPictureModeChangedInfo> { inPip = it.isInPictureInPictureMode }
        provider?.addOnPictureInPictureModeChangedListener(listener)
        onDispose { provider?.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return inPip
}

/**
 * Keeps the system's picture-in-picture parameters in step with the player while the player screen is shown, passes the
 * window's button presses on as [PipCommand]s, and clears everything when the screen is left.
 */
@Composable
fun PipSession(controller: PipController?, info: PipInfo, onCommand: (PipCommand) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val currentOnCommand by rememberUpdatedState(onCommand)
    DisposableEffect(controller) {
        if (controller == null) return@DisposableEffect onDispose { }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                PipController.commandOf(intent)?.let(currentOnCommand)
            }
        }
        val filter = IntentFilter(PipController.ACTION)
        // Android 13+ takes the "not exported" flag, so only this app's own PendingIntents can reach the receiver. Android 12
        // would require a permission this app does not declare (AndroidX's workaround is removed in the manifest), so there
        // the plain registration is used: the intent is still sent only to this package.
        if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            context.unregisterReceiver(receiver)
            controller.release()
        }
    }
    LaunchedEffect(controller, info) { controller?.refresh(info) }
}
