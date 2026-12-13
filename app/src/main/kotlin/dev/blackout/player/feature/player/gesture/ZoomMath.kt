package dev.blackout.player.feature.player.gesture

import kotlin.math.abs
import kotlin.math.max

data class ZoomValues(val scale: Float = 1f, val tx: Float = 0f, val ty: Float = 0f)

/** Pinch-zoom and pan maths (CLAUDE.md §5.2.6). Pure so it can be unit-tested. */
object ZoomMath {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 4f
    const val SNAP = 0.05f

    fun clampScale(scale: Float): Float = scale.coerceIn(MIN_SCALE, MAX_SCALE)

    /** `(content * scale - view) / 2`, never negative: for content == view this is the spec's `(scale - 1) * size / 2`. */
    fun maxTranslation(scale: Float, contentPx: Float, viewPx: Float): Float = max(0f, (contentPx * scale - viewPx) / 2f)

    fun clamp(v: ZoomValues, contentW: Float, contentH: Float, viewW: Float, viewH: Float): ZoomValues {
        val mx = maxTranslation(v.scale, contentW, viewW)
        val my = maxTranslation(v.scale, contentH, viewH)
        return v.copy(tx = v.tx.coerceIn(-mx, mx), ty = v.ty.coerceIn(-my, my))
    }

    /**
     * Applies a pinch of [zoomFactor] anchored on the centroid ([cx], [cy], relative to the view centre) plus a pan of
     * ([panX], [panY]). The content point under the centroid stays under it: `t1 = c' - (c - t0) * s1 / s0`.
     */
    @Suppress("LongParameterList")
    fun transform(
        v: ZoomValues,
        zoomFactor: Float,
        cx: Float,
        cy: Float,
        panX: Float,
        panY: Float,
        contentW: Float,
        contentH: Float,
        viewW: Float,
        viewH: Float,
    ): ZoomValues {
        val s1 = clampScale(v.scale * zoomFactor)
        val ratio = s1 / v.scale
        val next = ZoomValues(
            scale = s1,
            tx = (cx + panX) - (cx - v.tx) * ratio,
            ty = (cy + panY) - (cy - v.ty) * ratio,
        )
        return clamp(snap(next), contentW, contentH, viewW, viewH)
    }

    fun pan(v: ZoomValues, dx: Float, dy: Float, contentW: Float, contentH: Float, viewW: Float, viewH: Float): ZoomValues =
        clamp(v.copy(tx = v.tx + dx, ty = v.ty + dy), contentW, contentH, viewW, viewH)

    /** The scale snaps to exactly 1.0 within ±0.05 (and then the translation resets). */
    fun snap(v: ZoomValues): ZoomValues = if (abs(v.scale - 1f) <= SNAP) ZoomValues() else v
}
