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
    /** Which side indicator is visible and its level; `null` while no volume/brightness drag is active. */
    val levelIndicator: LevelIndicatorState? = null,
    /** Non-null while a horizontal scrub is in flight; the target time and its offset from where it began. */
    val scrub: ScrubState? = null,
    /** Brightness (0..1) to apply when the screen opens, or `null` to leave the system's. */
    val restoredBrightness: Float? = null,
    /** True once the user dragged brightness in this session, so the final level is worth remembering. */
    val brightnessChangedByUser: Boolean = false,
)

@Immutable
data class ScrubState(val targetMs: Long, val deltaMs: Long)

@Immutable
data class LevelIndicatorState(val kind: dev.blackout.player.feature.player.gesture.LevelKind, val percent: Int)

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
    data class BrightnessGesture(val fraction: Float) : PlayerAction
    data class VolumeGesture(val fraction: Float) : PlayerAction
    data object LevelGestureEnded : PlayerAction
    data class ScrubChanged(val targetMs: Long, val deltaMs: Long) : PlayerAction
    data class ScrubCommit(val targetMs: Long) : PlayerAction
    data object ScrubCancelled : PlayerAction
    /** The window's final brightness when the player closes, so it can be remembered. */
    data class PersistBrightness(val fraction: Float) : PlayerAction
}

sealed interface PlayerEffect {
    data class Resumed(val positionMs: Long) : PlayerEffect
    data class DecoderChanged(val mode: DecoderMode) : PlayerEffect
}
