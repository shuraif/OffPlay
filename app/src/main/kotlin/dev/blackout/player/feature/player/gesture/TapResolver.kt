package dev.blackout.player.feature.player.gesture

import kotlin.math.hypot

enum class TapZone {
    LEFT, CENTER, RIGHT;

    companion object {
        /** Left 35%, centre 30%, right 35% (CLAUDE.md §5.2.5). */
        fun of(x: Float, widthPx: Float): TapZone = when {
            x < widthPx * 0.35f -> LEFT
            x > widthPx * 0.65f -> RIGHT
            else -> CENTER
        }
    }
}

sealed interface TapResult {
    /** First tap: wait for a possible second one, then call [TapResolver.expire] with [token]. */
    data class Pending(val token: Int) : TapResult

    data object SingleTap : TapResult

    /** [count] is 1 for a plain double tap and grows while taps keep landing in the same zone within 600 ms. */
    data class DoubleTap(val zone: TapZone, val count: Int) : TapResult
}

/**
 * Resolves taps into single / double taps with accumulation (§5.2.5). Pure and clock-free: the caller passes `nowMs`.
 *
 * - Double-tap window 300 ms and `slopPx` (100 dp) apart at most.
 * - After a double tap, further taps in the same zone within 600 ms keep accumulating (`-20s`, `-30s`, ...).
 */
class TapResolver(
    private val slopPx: Float,
    private val doubleTapWindowMs: Long = DOUBLE_TAP_WINDOW_MS,
    private val accumulateWindowMs: Long = ACCUMULATE_WINDOW_MS,
) {
    private var pendingAtMs: Long? = null
    private var pendingPoint: Point? = null
    private var accumulateAtMs: Long? = null
    private var accumulateZone: TapZone? = null
    private var accumulateCount = 0
    private var token = 0

    fun onTap(point: Point, widthPx: Float, nowMs: Long): TapResult {
        val zone = TapZone.of(point.x, widthPx)

        val accAt = accumulateAtMs
        if (accAt != null && nowMs - accAt <= accumulateWindowMs && zone == accumulateZone) {
            accumulateCount++
            accumulateAtMs = nowMs
            clearPending()
            return TapResult.DoubleTap(zone, accumulateCount)
        }

        val pendingAt = pendingAtMs
        val pendingAtPoint = pendingPoint
        if (pendingAt != null && pendingAtPoint != null &&
            nowMs - pendingAt <= doubleTapWindowMs &&
            hypot(point.x - pendingAtPoint.x, point.y - pendingAtPoint.y) <= slopPx
        ) {
            clearPending()
            accumulateZone = zone
            accumulateAtMs = nowMs
            accumulateCount = 1
            return TapResult.DoubleTap(zone, 1)
        }

        accumulateAtMs = null
        pendingAtMs = nowMs
        pendingPoint = point
        token++
        return TapResult.Pending(token)
    }

    /** Called once the double-tap window has passed: yields the single tap if nothing superseded it. */
    fun expire(forToken: Int): TapResult.SingleTap? {
        if (forToken != token || pendingAtMs == null) return null
        clearPending()
        return TapResult.SingleTap
    }

    private fun clearPending() {
        pendingAtMs = null
        pendingPoint = null
        token++
    }

    companion object {
        const val DOUBLE_TAP_WINDOW_MS = 300L
        const val ACCUMULATE_WINDOW_MS = 600L
    }
}
