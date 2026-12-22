package com.ei.ownplayer.feature.player

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.ei.ownplayer.data.settings.AspectButton
import com.ei.ownplayer.data.settings.DecoderMode
import com.ei.ownplayer.data.settings.SubtitleColor
import com.ei.ownplayer.data.settings.SubtitleEdge
import com.ei.ownplayer.data.settings.TimeDisplay
import com.ei.ownplayer.domain.model.PartialFile
import com.ei.ownplayer.domain.model.TrackOption
import com.ei.ownplayer.feature.player.gesture.LevelKind
import com.ei.ownplayer.feature.player.gesture.TapZone
import com.ei.ownplayer.feature.player.gesture.TutorialProgress
import com.ei.ownplayer.feature.player.gesture.ZoomValues
import com.ei.ownplayer.feature.player.surface.AspectMode
import com.ei.ownplayer.playback.PlayerError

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
    /** Rotation (90 or 270) the decoder left unapplied; the picture is turned by the UI. 0 when none. */
    val unappliedRotation: Int = 0,
    val decoderMode: DecoderMode = DecoderMode.HARDWARE_FIRST,
    /** True while the service swaps its player for a decoder change; the video view is detached for that moment. */
    val decoderSwitching: Boolean = false,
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

    // ---- Milestone 3 ----
    /** Double-tap seek ripple: which zone and the accumulated seconds (`±10`, `±20`, ...). */
    val doubleTap: DoubleTapState? = null,
    val seekStepSec: Int = 10,
    val zoom: ZoomValues = ZoomValues(),
    /** True while two fingers are on the screen; drives the `2.3x` pill. */
    val pinching: Boolean = false,
    val aspectMode: AspectMode = AspectMode.FIT,
    /** Which set the aspect button cycles (saved setting): modes or fixed ratios. */
    val aspectButton: AspectButton = AspectButton.MODES,
    /** What the right-hand time on the seek bar shows (saved setting). */
    val timeDisplay: TimeDisplay = TimeDisplay.TOTAL,
    /** Non-null for 1 s after the aspect changes; the string resource of the label to flash. */
    @StringRes val aspectLabel: Int? = null,
    val locked: Boolean = false,
    /** Non-null while the step-by-step gesture tutorial runs; gestures stay on so each step can be practised. */
    val tutorial: TutorialProgress? = null,
    /** True while the floating Unlock button is showing (after any touch while locked; hides after 3 s). */
    val unlockVisible: Boolean = false,
    val unlockOnLongPress: Boolean = false,
    /** 0..2: above 1 the software boost is active. */
    val volumeLevel: Float = 0f,
    /** False when the device refused `LoudnessEnhancer`; volume then stops at 100%. */
    val boostAvailable: Boolean = true,
    val speed: Float = 1f,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val subtitlesOff: Boolean = false,
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    /** Delay applied to the selected *external* subtitle file, in ms (§5.3.2). */
    val subtitleDelayMs: Long = 0L,
    /** False while an embedded track (or none) is selected: Media3 cannot shift those, so the control is disabled. */
    val subtitleDelaySupported: Boolean = false,
    val sheet: PlayerSheet? = null,
    /** Requested orientation override from the rotate button, or `null` to follow the video's aspect ratio. */
    val forcedLandscape: Boolean? = null,
    /** Non-null while the "partial file" warning is showing; playback has not started yet. */
    val partialWarning: PartialFile? = null,

    // ---- Picture-in-picture (Milestone 4) ----
    /** Saved setting: leaving the app while a video plays shrinks it into a window by itself. */
    val autoPip: Boolean = true,
    /** True while the app is shown as the small window: all chrome is hidden. Set by the screen, not the view model. */
    val inPip: Boolean = false,
    /** False on a device without picture-in-picture, so the button is not shown. Set by the screen. */
    val pipAvailable: Boolean = false,
    /** "Play as audio" is on: leaving the app keeps only the sound, so it must not shrink into a window. */
    val playAsAudio: Boolean = false,
)

@Immutable
data class SubtitleStyle(
    /** 0.5..3.0 (50%–300%). */
    val scale: Float = 1f,
    val color: SubtitleColor = SubtitleColor.WHITE,
    val edge: SubtitleEdge = SubtitleEdge.OUTLINE,
    /** 0..1 background opacity behind each line. */
    val background: Float = 0f,
)

enum class PlayerSheet { AUDIO, SUBTITLES, SPEED, DECODER }

@Immutable
data class DoubleTapState(val zone: TapZone, val seconds: Int, val token: Long)

@Immutable
data class ScrubState(val targetMs: Long, val deltaMs: Long)

@Immutable
data class LevelIndicatorState(val kind: LevelKind, val percent: Int)

sealed interface PlayerAction {
    data object TogglePlay : PlayerAction
    data object ToggleControls : PlayerAction
    data object Next : PlayerAction
    data object Previous : PlayerAction
    data class SeekBy(val deltaMs: Long) : PlayerAction
    data class SeekTo(val positionMs: Long) : PlayerAction
    data class Dragging(val active: Boolean) : PlayerAction
    data class SetDecoder(val mode: DecoderMode) : PlayerAction
    data class TryDecoder(val mode: DecoderMode) : PlayerAction
    data object PlayAudioOnly : PlayerAction
    data object StartOver : PlayerAction
    data object ResumeFromPrompt : PlayerAction
    data object DeclineResumePrompt : PlayerAction
    data class BrightnessGesture(val fraction: Float) : PlayerAction
    /** [level] is 0..2 (200% with boost). */
    data class VolumeGesture(val level: Float) : PlayerAction
    data object LevelGestureEnded : PlayerAction
    data class ScrubChanged(val targetMs: Long, val deltaMs: Long) : PlayerAction
    data class ScrubCommit(val targetMs: Long) : PlayerAction
    data object ScrubCancelled : PlayerAction
    /** The window's final brightness when the player closes, so it can be remembered. */
    data class PersistBrightness(val fraction: Float) : PlayerAction

    // ---- Milestone 3 ----
    data class DoubleTap(val zone: TapZone, val count: Int) : PlayerAction
    data class ZoomChanged(val zoom: ZoomValues) : PlayerAction
    data class Pinching(val active: Boolean) : PlayerAction
    data object ResetZoom : PlayerAction
    data object CycleAspect : PlayerAction

    /** Long-press on the aspect button: switch the saved setting between modes and ratios. */
    data object SwitchAspectSet : PlayerAction
    data object Lock : PlayerAction
    data object Unlock : PlayerAction
    data object LockedTouch : PlayerAction
    data object ToggleRotation : PlayerAction
    data class OpenSheet(val sheet: PlayerSheet?) : PlayerAction
    /** Next: pass the current tutorial step without doing it. */
    data object TutorialNext : PlayerAction
    /** Skip tutorial: end it now; it is not shown again (Settings can bring it back). */
    data object TutorialSkip : PlayerAction
    data class SetSpeed(val speed: Float) : PlayerAction
    data class SelectAudio(val option: TrackOption) : PlayerAction
    /** `null` turns subtitles off. */
    data class SelectSubtitle(val option: TrackOption?) : PlayerAction
    data class AddSubtitleFile(val uri: Uri) : PlayerAction
    data class AdjustSubtitleDelay(val deltaMs: Long) : PlayerAction
    data object ResetSubtitleDelay : PlayerAction
    data class SetSubtitleStyle(val style: SubtitleStyle) : PlayerAction
    /** Hardware volume key: +1 / -1 step, continuing into the boost range above 100% (§5.2.3). */
    data class VolumeKey(val up: Boolean) : PlayerAction
    /** The user read the partial-file warning and chose to play anyway. */
    data object PlayPartialAnyway : PlayerAction
    /** More menu → "Play as audio": keep the sound playing and leave the app (§5.3.5). */
    data object PlayAsAudio : PlayerAction
    /** The picture-in-picture button: shrink the video into a window. Handled by the screen, which owns the activity. */
    data object EnterPip : PlayerAction
    /** The activity stopped; [screenOff] tells a screen turning off apart from leaving the app. */
    data class AppBackgrounded(val screenOff: Boolean) : PlayerAction
    data object AppForegrounded : PlayerAction
    /** The top bar's More menu is open, so the controls must not auto-hide under it. */
}

sealed interface PlayerEffect {
    data class Resumed(val positionMs: Long) : PlayerEffect
    data class DecoderChanged(val mode: DecoderMode) : PlayerEffect
    data object BoostUnavailable : PlayerEffect
    data object ScreenLocked : PlayerEffect
    data object SubtitleUnsupported : PlayerEffect
    data object SubtitleLoadFailed : PlayerEffect
    /** Send the app to the background so audio continues (after "Play as audio"). */
    data object MoveToBackground : PlayerEffect
    /** A video ended and the setting says to return to the folder list. */
    data object LeaveAfterEnd : PlayerEffect
}
