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
    data class Pending(val start: Point, val brightness: Float, val volume: Float) : GestureState

    data class Brightness(val start: Point, val startValue: Float) : GestureState

    data class Volume(val start: Point, val startValue: Float) : GestureState

    /**
     * Locked to the horizontal axis. Horizontal scrubbing is not implemented yet, so the drag does nothing,
     * but the lock still stops a diagonal swipe from changing volume or brightness.
     */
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
}

data class Transition(val state: GestureState, val effect: GestureEffect? = null)
