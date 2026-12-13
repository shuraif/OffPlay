package dev.blackout.player.playback

import android.media.audiofx.LoudnessEnhancer
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * Software volume boost above 100% (CLAUDE.md §5.2.3). Owns a `LoudnessEnhancer` on the player's audio session and
 * re-creates it when the session id changes. Lives in the service because only it knows the audio session.
 */
class AudioBoostController {
    private var player: ExoPlayer? = null
    private var enhancer: LoudnessEnhancer? = null
    private var gainMb = 0

    /** False once an OEM refused to create the effect; the UI then clamps at 100%. */
    var available = true
        private set

    private val listener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) = recreate(audioSessionId)
    }

    fun attach(player: ExoPlayer) {
        detach()
        this.player = player
        player.addListener(listener)
        recreate(player.audioSessionId)
    }

    fun detach() {
        player?.removeListener(listener)
        player = null
        releaseEnhancer()
    }

    /** Applies [mb] (clamped to the hard cap). Returns false when the effect cannot be used on this device. */
    fun setGain(mb: Int): Boolean {
        gainMb = mb.coerceIn(0, AudioBoostMath.HARD_CAP_MB)
        if (enhancer == null) recreate(player?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET)
        return applyGain()
    }

    private fun recreate(sessionId: Int) {
        releaseEnhancer()
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        try {
            enhancer = LoudnessEnhancer(sessionId)
            available = true
            applyGain()
        } catch (_: RuntimeException) {
            // Some OEMs throw (UnsupportedOperationException, IllegalStateException, ...): degrade, never crash.
            enhancer = null
            available = false
        }
    }

    private fun applyGain(): Boolean {
        val e = enhancer ?: return available && gainMb == 0
        return try {
            e.setTargetGain(gainMb)
            e.enabled = gainMb > 0
            true
        } catch (_: RuntimeException) {
            available = false
            false
        }
    }

    private fun releaseEnhancer() {
        try {
            enhancer?.release()
        } catch (_: RuntimeException) {
            // Already released.
        }
        enhancer = null
    }
}
