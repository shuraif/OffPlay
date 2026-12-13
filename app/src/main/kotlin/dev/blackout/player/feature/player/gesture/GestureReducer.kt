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
                GestureState.Pending(
                    event.position, event.brightness, event.volume, event.positionMs, event.durationMs, event.zoomed,
                ),
            )
        }
        is GestureEvent.Move -> onMove(state, event.position, config)
        GestureEvent.SecondPointerDown -> onSecondPointer(state)
        GestureEvent.AllUp -> Transition(
            GestureState.Idle,
            when (state) {
                is GestureState.Pending -> GestureEffect.Tap(state.start)
                is GestureState.Brightness, is GestureState.Volume -> GestureEffect.LevelGestureEnded
                // Releasing exactly where the scrub started is "no seek": playback carried on meanwhile.
                is GestureState.Seek ->
                    if (state.targetMs == state.startPositionMs) GestureEffect.SeekCancelled else GestureEffect.SeekCommit(state.targetMs)
                GestureState.Zoom -> GestureEffect.ZoomEnded
                else -> null
            },
        )
    }

    /** A second finger cancels whatever one-finger gesture was running and starts a pinch (§5.2.1). */
    private fun onSecondPointer(state: GestureState): Transition = when (state) {
        GestureState.Idle, GestureState.Cancelled, GestureState.Zoom -> Transition(state)
        is GestureState.Brightness, is GestureState.Volume ->
            Transition(GestureState.Zoom, listOf(GestureEffect.LevelGestureEnded, GestureEffect.ZoomStarted))
        is GestureState.Seek -> Transition(GestureState.Zoom, listOf(GestureEffect.SeekCancelled, GestureEffect.ZoomStarted))
        else -> Transition(GestureState.Zoom, GestureEffect.ZoomStarted)
    }

    private fun onMove(state: GestureState, p: Point, config: GestureConfig): Transition = when (state) {
        is GestureState.Pending -> onPendingMove(state, p, config)
        is GestureState.Brightness ->
            Transition(state, GestureEffect.BrightnessChanged(levelAt(state.startValue, state.start, p, config, 1f)))
        is GestureState.Volume ->
            Transition(state, GestureEffect.VolumeChanged(levelAt(state.startValue, state.start, p, config, config.volumeMax)))
        is GestureState.Seek -> seekTransition(state, p, config)
        is GestureState.Pan -> Transition(GestureState.Pan(p), GestureEffect.Panned(p.x - state.last.x, p.y - state.last.y))
        else -> Transition(state)
    }

    private fun onPendingMove(state: GestureState.Pending, p: Point, config: GestureConfig): Transition {
        val dx = p.x - state.start.x
        val dy = p.y - state.start.y
        return when {
            hypot(dx, dy) <= config.touchSlopPx -> Transition(state)
            state.zoomed -> Transition(GestureState.Pan(p), GestureEffect.Panned(dx, dy))
            abs(dx) > abs(dy) * AXIS_RATIO ->
                if (state.durationMs <= 0L) {
                    Transition(GestureState.Horizontal)
                } else {
                    seekTransition(GestureState.Seek(state.start, state.positionMs, state.durationMs, state.positionMs), p, config)
                }
            // Brightness vs volume is decided by the *starting* x: < 50% width is brightness (§5.2.1).
            state.start.x < config.widthPx / 2f -> {
                val locked = GestureState.Brightness(state.start, state.brightness)
                Transition(locked, GestureEffect.BrightnessChanged(levelAt(locked.startValue, locked.start, p, config, 1f)))
            }
            else -> {
                val locked = GestureState.Volume(state.start, state.volume)
                Transition(
                    locked,
                    GestureEffect.VolumeChanged(levelAt(locked.startValue, locked.start, p, config, config.volumeMax)),
                )
            }
        }
    }

    private fun seekTransition(seek: GestureState.Seek, p: Point, config: GestureConfig): Transition {
        val target = ScrubMath.targetMs(seek.startPositionMs, p.x - seek.start.x, config.widthPx, seek.durationMs)
        return Transition(seek.copy(targetMs = target), GestureEffect.SeekChanged(target, target - seek.startPositionMs))
    }

    /** Dragging the full height of the view moves the level by 100%; up is louder/brighter. Clamped to 0..[max]. */
    fun levelAt(startValue: Float, start: Point, p: Point, config: GestureConfig, max: Float = 1f): Float =
        (startValue + (start.y - p.y) / config.heightPx).coerceIn(0f, max)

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
}
