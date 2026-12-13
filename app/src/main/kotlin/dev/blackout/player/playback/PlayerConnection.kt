package dev.blackout.player.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.blackout.player.core.common.awaitOnMain
import dev.blackout.player.data.settings.DecoderMode
import javax.inject.Inject

/** Wraps the `MediaController` that connects the UI to `PlaybackService`. One instance per player screen. */
class PlayerConnection @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var controller: MediaController? = null

    suspend fun connect(): MediaController {
        controller?.let { return it }
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        return MediaController.Builder(context, token).buildAsync().awaitOnMain(context).also { controller = it }
    }

    /** Asks the service to rebuild its player in [mode]; true on success. */
    suspend fun setDecoderMode(mode: DecoderMode): Boolean {
        val c = controller ?: return false
        val result = c.sendCustomCommand(SessionCommands.SET_DECODER_MODE, SessionCommands.decoderModeArgs(mode))
            .awaitOnMain(context)
        return result.resultCode == SessionResult.RESULT_SUCCESS
    }

    /** Sets the player's seek precision; best effort, a failure only costs scrub accuracy. */
    suspend fun setSeekMode(mode: SeekMode) {
        val c = controller ?: return
        c.sendCustomCommand(SessionCommands.SET_SEEK_MODE, SessionCommands.seekModeArgs(mode)).awaitOnMain(context)
    }

    /** Sets the volume-boost gain; false when the device cannot apply it (the UI then clamps at 100%). */
    suspend fun setAudioBoost(gainMb: Int): Boolean {
        val c = controller ?: return false
        val result = c.sendCustomCommand(SessionCommands.SET_AUDIO_BOOST, SessionCommands.audioBoostArgs(gainMb))
            .awaitOnMain(context)
        return result.resultCode == SessionResult.RESULT_SUCCESS
    }

    /** Stops playback (persisting progress via the service) and disconnects. */
    fun release() {
        controller?.run {
            pause()
            stop()
            clearMediaItems()
            release()
        }
        controller = null
    }
}
