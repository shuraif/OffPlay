package com.ei.ownplayer.feature.player.pip

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
        // Not exported: only this app's own PendingIntents can reach it.
        ContextCompat.registerReceiver(context, receiver, IntentFilter(PipController.ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            context.unregisterReceiver(receiver)
            controller.release()
        }
    }
    LaunchedEffect(controller, info) { controller?.refresh(info) }
}
