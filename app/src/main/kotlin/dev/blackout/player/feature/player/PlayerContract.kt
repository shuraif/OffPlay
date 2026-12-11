package dev.blackout.player.feature.player

import androidx.compose.runtime.Immutable
import dev.blackout.player.data.settings.DecoderMode
import dev.blackout.player.playback.PlayerError

@Immutable
data class PlayerUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val isPlaying: Boolean = false,
    val isEnded: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val controlsVisible: Boolean = true,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val decoderMode: DecoderMode = DecoderMode.HARDWARE_FIRST,
    val error: PlayerError? = null,
    val audioOnlyAvailable: Boolean = false,
    /** Non-null while the "Ask" resume prompt is showing; the position to offer. */
    val resumePromptMs: Long? = null,
)

sealed interface PlayerAction {
    data object TogglePlay : PlayerAction
    data object ToggleControls : PlayerAction
    data object Next : PlayerAction
    data object Previous : PlayerAction
    data class SeekBy(val deltaMs: Long) : PlayerAction
    data class SeekTo(val positionMs: Long) : PlayerAction
    data class Dragging(val active: Boolean) : PlayerAction
    data class SheetOpen(val open: Boolean) : PlayerAction
    data class SetDecoder(val mode: DecoderMode) : PlayerAction
    data object TrySoftwareDecoder : PlayerAction
    data object PlayAudioOnly : PlayerAction
    data object StartOver : PlayerAction
    data object ResumeFromPrompt : PlayerAction
    data object DeclineResumePrompt : PlayerAction
}

sealed interface PlayerEffect {
    data class Resumed(val positionMs: Long) : PlayerEffect
    data class DecoderChanged(val mode: DecoderMode) : PlayerEffect
}
