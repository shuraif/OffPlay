package dev.blackout.player.feature.player.gesture

import kotlin.math.roundToLong

/** Horizontal scrub mapping (CLAUDE.md §5.2.4). Pure so it can be unit-tested. */
object ScrubMath {
    const val MIN_SPAN_MS = 30_000L
    const val MAX_SPAN_MS = 180_000L

    /** A full-width drag moves this far: `clamp(duration * 0.5, 30 s, 180 s)`. */
    fun spanMs(durationMs: Long): Long = (durationMs / 2).coerceIn(MIN_SPAN_MS, MAX_SPAN_MS)

    /** `deltaMs = dx / screenWidth * scrubSpan`. Dragging right is positive. */
    fun deltaMs(dxPx: Float, widthPx: Float, durationMs: Long): Long =
        if (widthPx <= 0f) 0L else (dxPx / widthPx * spanMs(durationMs)).roundToLong()

    /** The seek target, clamped to `[0, duration]`. */
    fun targetMs(startMs: Long, dxPx: Float, widthPx: Float, durationMs: Long): Long =
        (startMs + deltaMs(dxPx, widthPx, durationMs)).coerceIn(0L, durationMs.coerceAtLeast(0L))
}
