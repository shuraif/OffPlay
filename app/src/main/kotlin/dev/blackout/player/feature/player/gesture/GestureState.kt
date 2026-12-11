package dev.blackout.player.feature.player.gesture

/** Pointer position in px. A plain type so the reducer is unit-testable without Compose. */
data class Point(val x: Float, val y: Float)

data class GestureConfig(
    val widthPx: Float,
    val heightPx: Float,
    val touchSlopPx: Float,
)

/** States of the axis-locked gesture state machine (CLAUDE.md §5.2.1). */
sealed interface GestureState {
    data object Idle : GestureState

    /** Finger down, slop not crossed yet. Carries the levels to start from if this becomes a drag. */
    data class Pending(
        val start: Point,
        val brightness: Float,
        val volume: Float,
        val positionMs: Long,
        val durationMs: Long,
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

    /** Ignored until every pointer lifts: started in an edge dead-zone, or a second finger went down. */
    data object Cancelled : GestureState
}

sealed interface GestureEvent {
    data class Down(
        val position: Point,
        val inDeadZone: Boolean,
        /** Current brightness and volume, 0..1, used as the starting level of a drag. */
        val brightness: Float,
        val volume: Float,
        /** Current playback position and duration, used as the start of a horizontal scrub. */
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
    ) : GestureEvent

    data class Move(val position: Point) : GestureEvent

    data object SecondPointerDown : GestureEvent

    data object AllUp : GestureEvent
}

/** What the overlay reports to the ViewModel. Levels are 0..1. */
sealed interface GestureEffect {
    data object Tap : GestureEffect
    data class BrightnessChanged(val value: Float) : GestureEffect
    data class VolumeChanged(val value: Float) : GestureEffect
    data object LevelGestureEnded : GestureEffect

    /** The scrub target moved; [deltaMs] is the effective offset from where the drag started. */
    data class SeekChanged(val targetMs: Long, val deltaMs: Long) : GestureEffect

    /** Finger lifted on a non-zero scrub: seek to [targetMs]. */
    data class SeekCommit(val targetMs: Long) : GestureEffect

    /** Scrub abandoned (second finger, or released where it started): do not seek. */
    data object SeekCancelled : GestureEffect
}

data class Transition(val state: GestureState, val effect: GestureEffect? = null)
