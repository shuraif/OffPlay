package com.ei.ownplayer.feature.player.pip

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.ei.ownplayer.R

/** What the picture-in-picture window's buttons can ask the player to do. */
enum class PipCommand { PREVIOUS, PLAY_PAUSE, NEXT }

/** Everything the window needs to know about the video right now. Position is left out on purpose: it changes every second. */
data class PipInfo(
    val title: String,
    val playing: Boolean,
    val hasPrevious: Boolean,
    val hasNext: Boolean,
    val videoWidth: Int,
    val videoHeight: Int,
    /** True when leaving the app should shrink the video by itself (see [PipPolicy.autoEnter]). */
    val autoEnter: Boolean,
    /** Where the picture sits on screen, so the window can grow out of it; `null` when unknown or not a plain fit. */
    val sourceRect: PipPolicy.Box?,
)

/**
 * Builds the picture-in-picture parameters for the activity (CLAUDE.md §5.3.4) and enters the mode on request. The
 * choices are made in [PipPolicy]; this class only turns them into Android objects.
 */
class PipController(private val activity: Activity) {

    private var last: PipInfo? = null

    /** False on a device without picture-in-picture (the button is then not shown). */
    val supported: Boolean = activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    /** Tells the system the current state, so it can enter by itself and shows the right buttons. */
    fun refresh(info: PipInfo) {
        last = info
        if (!supported) return
        runCatching { activity.setPictureInPictureParams(build(info)) }
    }

    /** Stops the system entering by itself, for the rest of this stay on the player screen (the sound goes on in the background instead). */
    fun suppressAutoEnter() {
        last?.let { refresh(it.copy(autoEnter = false)) }
    }

    /** The button: shrink the video now. Returns false when the system refuses (the user can switch PiP off per app). */
    fun enter(): Boolean {
        val info = last ?: return false
        if (!supported) return false
        return runCatching { activity.enterPictureInPictureMode(build(info)) }.getOrDefault(false)
    }

    /** Leaving the player: no automatic entry from the library screens, and no leftover buttons. */
    fun release() {
        last = null
        if (!supported) return
        runCatching { activity.setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(false).build()) }
    }

    private fun build(info: PipInfo): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAutoEnterEnabled(info.autoEnter)
            .setSeamlessResizeEnabled(true)
            .setActions(actions(info))
        // setTitle needs Android 13; below that the window simply has no title.
        if (Build.VERSION.SDK_INT >= 33 && info.title.isNotBlank()) builder.setTitle(info.title)
        val shape = PipPolicy.aspect(info.videoWidth, info.videoHeight)
        if (shape != null) builder.setAspectRatio(Rational(shape.width, shape.height))
        info.sourceRect?.let { builder.setSourceRectHint(Rect(it.left, it.top, it.right, it.bottom)) }
        return builder.build()
    }

    private fun actions(info: PipInfo): List<RemoteAction> = listOf(
        action(PipCommand.PREVIOUS, R.drawable.ic_pip_previous, R.string.player_previous, info.hasPrevious),
        if (info.playing) {
            action(PipCommand.PLAY_PAUSE, R.drawable.ic_pip_pause, R.string.player_pause, true)
        } else {
            action(PipCommand.PLAY_PAUSE, R.drawable.ic_pip_play, R.string.player_play, true)
        },
        action(PipCommand.NEXT, R.drawable.ic_pip_next, R.string.player_next, info.hasNext),
    )

    private fun action(command: PipCommand, @DrawableRes icon: Int, @StringRes label: Int, enabled: Boolean): RemoteAction {
        // An explicit broadcast to this app only; the request code keeps the three buttons apart.
        val intent = Intent(ACTION).setPackage(activity.packageName).putExtra(EXTRA_COMMAND, command.ordinal)
        val pending = PendingIntent.getBroadcast(
            activity,
            command.ordinal,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = activity.getString(label)
        return RemoteAction(Icon.createWithResource(activity, icon), text, text, pending).apply { isEnabled = enabled }
    }

    companion object {
        const val ACTION = "com.ei.ownplayer.PIP_COMMAND"
        const val EXTRA_COMMAND = "command"

        /** The command in a received broadcast, or `null` for anything that is not one of ours. */
        fun commandOf(intent: Intent?): PipCommand? {
            if (intent?.action != ACTION) return null
            return PipCommand.entries.getOrNull(intent.getIntExtra(EXTRA_COMMAND, -1))
        }
    }
}
