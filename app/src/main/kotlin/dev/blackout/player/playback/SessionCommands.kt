package dev.blackout.player.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand
import dev.blackout.player.data.settings.DecoderMode

/** Custom commands for things the standard `Player` API lacks (CLAUDE.md §1.2). */
/** CLOSEST_SYNC while a scrub is in flight (fast), EXACT on release (frame-accurate), DEFAULT otherwise. */
enum class SeekMode { DEFAULT, CLOSEST_SYNC, EXACT }

object SessionCommands {
    private const val ACTION_SET_DECODER_MODE = "dev.blackout.player.SET_DECODER_MODE"
    private const val KEY_MODE = "mode"

    private const val ACTION_SET_SEEK_MODE = "dev.blackout.player.SET_SEEK_MODE"
    private const val KEY_SEEK_MODE = "seekMode"

    val SET_DECODER_MODE = SessionCommand(ACTION_SET_DECODER_MODE, Bundle.EMPTY)

    /** Switches ExoPlayer's `SeekParameters` (§5.2.4); a `MediaController` cannot set them itself. */
    val SET_SEEK_MODE = SessionCommand(ACTION_SET_SEEK_MODE, Bundle.EMPTY)

    fun seekModeArgs(mode: SeekMode): Bundle = Bundle().apply { putString(KEY_SEEK_MODE, mode.name) }

    fun readSeekMode(args: Bundle): SeekMode? =
        args.getString(KEY_SEEK_MODE)?.let { raw -> SeekMode.entries.firstOrNull { it.name == raw } }

    fun decoderModeArgs(mode: DecoderMode): Bundle = Bundle().apply { putString(KEY_MODE, mode.name) }

    fun readDecoderMode(args: Bundle): DecoderMode? =
        args.getString(KEY_MODE)?.let { raw -> DecoderMode.entries.firstOrNull { it.name == raw } }
}
