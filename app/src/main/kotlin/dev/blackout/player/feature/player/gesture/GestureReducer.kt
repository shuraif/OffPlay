package dev.blackout.player.feature.player.gesture

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** Pure reducer for the gesture state machine. No Compose, no Android: see `GestureReducerTest`. */
object GestureReducer {
    /** `|dx| > |dy| * 1.2` locks horizontal, otherwise vertical (§5.2.1). */
    const val AXIS_RATIO = 1.2f

    private val DETENTS = intArrayOf(0, 50, 100)

    fun reduce(state: GestureState, event: GestureEvent, config: GestureConfig): Transition = when (event) {
        is GestureEvent.Down -> when {
            state != GestureState.Idle -> Transition(state)
            event.inDeadZone -> Transition(GestureState.Cancelled)
            else -> Transition(
                GestureState.Pending(event.position, event.brightness, event.volume, event.positionMs, event.durationMs),
            )
        }
        is GestureEvent.Move -> onMove(state, event.position, config)
        GestureEvent.SecondPointerDown -> Transition(
            GestureState.Cancelled,
            when {
                state.isLevelDrag() -> GestureEffect.LevelGestureEnded
                state is GestureState.Seek -> GestureEffect.SeekCancelled
                else -> null
            },
        )
        GestureEvent.AllUp -> Transition(
            GestureState.Idle,
            when {
                state is GestureState.Pending -> GestureEffect.Tap
                state.isLevelDrag() -> GestureEffect.LevelGestureEnded
                // Releasing exactly where the scrub started is "no seek": playback carried on meanwhile.
                state is GestureState.Seek ->
                    if (state.targetMs == state.startPositionMs) GestureEffect.SeekCancelled else GestureEffect.SeekCommit(state.targetMs)
                else -> null
            },
        )
    }

    private fun onMove(state: GestureState, p: Point, config: GestureConfig): Transition = when (state) {
        is GestureState.Pending -> {
            val dx = p.x - state.start.x
            val dy = p.y - state.start.y
            when {
                hypot(dx, dy) <= config.touchSlopPx -> Transition(state)
                abs(dx) > abs(dy) * AXIS_RATIO ->
                    if (state.durationMs <= 0L) {
                        Transition(GestureState.Horizontal)
                    } else {
                        seekTransition(GestureState.Seek(state.start, state.positionMs, state.durationMs, state.positionMs), p, config)
                    }
                // Brightness vs volume is decided by the *starting* x: < 50% width is brightness (§5.2.1).
                state.start.x < config.widthPx / 2f -> {
                    val locked = GestureState.Brightness(state.start, state.brightness)
                    Transition(locked, GestureEffect.BrightnessChanged(levelAt(locked.startValue, locked.start, p, config)))
                }
                else -> {
                    val locked = GestureState.Volume(state.start, state.volume)
                    Transition(locked, GestureEffect.VolumeChanged(levelAt(locked.startValue, locked.start, p, config)))
                }
            }
        }
        is GestureState.Brightness ->
            Transition(state, GestureEffect.BrightnessChanged(levelAt(state.startValue, state.start, p, config)))
        is GestureState.Volume ->
            Transition(state, GestureEffect.VolumeChanged(levelAt(state.startValue, state.start, p, config)))
        is GestureState.Seek -> seekTransition(state, p, config)
        else -> Transition(state)
    }

    private fun seekTransition(seek: GestureState.Seek, p: Point, config: GestureConfig): Transition {
        val target = ScrubMath.targetMs(seek.startPositionMs, p.x - seek.start.x, config.widthPx, seek.durationMs)
        return Transition(seek.copy(targetMs = target), GestureEffect.SeekChanged(target, target - seek.startPositionMs))
    }

    /** Dragging the full height of the view moves the level by 100%; up is louder/brighter. */
    fun levelAt(startValue: Float, start: Point, p: Point, config: GestureConfig): Float =
        (startValue + (start.y - p.y) / config.heightPx).coerceIn(0f, 1f)

    /** True when moving from [previous] to [next] percent reaches or crosses 0, 50 or 100: a haptic tick. */
    fun crossedDetent(previous: Int, next: Int): Boolean =
        DETENTS.any { d -> (previous < d && next >= d) || (previous > d && next <= d) }

    /**
     * Touches starting inside the system-gesture insets, or within [edgePx] of the top/bottom, are left to the
     * system so back, home and notification-shade gestures still work (§5.2.1).
     */
    @Suppress("LongParameterList")
    fun isInDeadZone(
        p: Point,
        widthPx: Float,
        heightPx: Float,
        insetLeftPx: Float,
        insetTopPx: Float,
        insetRightPx: Float,
        insetBottomPx: Float,
        edgePx: Float,
    ): Boolean =
        p.x < insetLeftPx ||
            p.x > widthPx - insetRightPx ||
            p.y < max(insetTopPx, edgePx) ||
            p.y > heightPx - max(insetBottomPx, edgePx)

    private fun GestureState.isLevelDrag() = this is GestureState.Brightness || this is GestureState.Volume
}
