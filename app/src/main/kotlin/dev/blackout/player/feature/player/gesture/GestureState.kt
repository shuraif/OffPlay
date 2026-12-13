package dev.blackout.player.feature.player.gesture

/** Pointer position in px. A plain type so the reducer is unit-testable without Compose. */
data class Point(val x: Float, val y: Float)

data class GestureConfig(
    val widthPx: Float,
    val heightPx: Float,
    val touchSlopPx: Float,
    /** Highest volume level: 1 (100%), or 2 (200%) when the software boost is available. */
    val volumeMax: Float = 1f,
)

/** States of the axis-locked gesture state machine (CLAUDE.md §5.2.1). */
sealed interface GestureState {
    data object Idle : GestureState

    /** Finger down, slop not crossed yet. Carries what a drag from here would start from. */
    data class Pending(
        val start: Point,
        val brightness: Float,
        val volume: Float,
        val positionMs: Long,
        val durationMs: Long,
        /** Zoomed in: a one-finger drag pans the picture instead of seeking or changing levels (§5.2.6). */
        val zoomed: Boolean = false,
    ) : GestureState

    data class Brightness(val start: Point, val startValue: Float) : GestureState

    data class Volume(val start: Point, val startValue: Float) : GestureState

    /** Horizontal scrub; [targetMs] follows the finger and is committed on release. */
    data class Seek(
        val start: Point,
        val startPositionMs: Long,
        val durationMs: Long,
        val targetMs: Long,
    ) : GestureState

    /** Locked to the horizontal axis but the duration is unknown, so there is nothing to scrub. */
    data object Horizontal : GestureState

    /** One-finger pan of a zoomed picture; [last] is where the previous move ended. */
    data class Pan(val last: Point) : GestureState

    /** Two or more fingers: pinch-zoom and two-finger pan, locked until every finger lifts. */
    data object Zoom : GestureState

    /** Ignored until every pointer lifts (the touch started in an edge dead-zone). */
    data object Cancelled : GestureState
}

sealed interface GestureEvent {
    data class Down(
        val position: Point,
        val inDeadZone: Boolean,
        /** Current brightness (0..1) and volume (0..volumeMax), used as the starting level of a drag. */
        val brightness: Float,
        val volume: Float,
        /** Current playback position and duration, used as the start of a horizontal scrub. */
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
        val zoomed: Boolean = false,
    ) : GestureEvent

    data class Move(val position: Point) : GestureEvent

    data object SecondPointerDown : GestureEvent

    data object AllUp : GestureEvent
}

/** What the overlay reports. Levels are 0..1 for brightness and 0..volumeMax for volume. */
sealed interface GestureEffect {
    /** A finger lifted without moving: resolved into [SingleTap] / [DoubleTap] by `TapResolver`. */
    data class Tap(val position: Point) : GestureEffect
    data object SingleTap : GestureEffect
    data class DoubleTap(val zone: TapZone, val count: Int) : GestureEffect

    data class BrightnessChanged(val value: Float) : GestureEffect
    data class VolumeChanged(val value: Float) : GestureEffect
    data object LevelGestureEnded : GestureEffect

    /** The scrub target moved; [deltaMs] is the effective offset from where the drag started. */
    data class SeekChanged(val targetMs: Long, val deltaMs: Long) : GestureEffect

    /** Finger lifted on a non-zero scrub: seek to [targetMs]. */
    data class SeekCommit(val targetMs: Long) : GestureEffect

    /** Scrub abandoned (a second finger went down, or released where it started): do not seek. */
    data object SeekCancelled : GestureEffect

    data class Panned(val dx: Float, val dy: Float) : GestureEffect
    data object ZoomStarted : GestureEffect
    data object ZoomEnded : GestureEffect
}

data class Transition(val state: GestureState, val effects: List<GestureEffect> = emptyList()) {
    constructor(state: GestureState, effect: GestureEffect?) : this(state, listOfNotNull(effect))

    /** The first effect, for the common single-effect case. */
    val effect: GestureEffect? get() = effects.firstOrNull()
}
