package dev.blackout.player.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand
import dev.blackout.player.data.settings.DecoderMode

/** Custom commands for things the standard `Player` API lacks (CLAUDE.md §1.2). */
object SessionCommands {
    private const val ACTION_SET_DECODER_MODE = "dev.blackout.player.SET_DECODER_MODE"
    private const val KEY_MODE = "mode"

    val SET_DECODER_MODE = SessionCommand(ACTION_SET_DECODER_MODE, Bundle.EMPTY)

    fun decoderModeArgs(mode: DecoderMode): Bundle = Bundle().apply { putString(KEY_MODE, mode.name) }

    fun readDecoderMode(args: Bundle): DecoderMode? =
        args.getString(KEY_MODE)?.let { raw -> DecoderMode.entries.firstOrNull { it.name == raw } }
}
