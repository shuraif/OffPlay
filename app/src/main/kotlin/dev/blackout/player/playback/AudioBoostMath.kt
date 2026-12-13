package dev.blackout.player.playback

import kotlin.math.roundToInt

/**
 * Volume is one continuous level in 0..2 (0–200%) (CLAUDE.md §5.2.3). 0–1 maps to the media stream, 1–2 to a
 * `LoudnessEnhancer` gain with the stream pinned at max.
 */
object AudioBoostMath {
    const val BOOST_MAX_MB = 1500
    const val HARD_CAP_MB = 2000
    const val MAX_LEVEL = 2f

    fun streamFraction(level: Float): Float = level.coerceIn(0f, 1f)

    fun gainMb(level: Float): Int {
        if (level <= 1f) return 0
        return ((level.coerceAtMost(MAX_LEVEL) - 1f) * BOOST_MAX_MB).roundToInt().coerceIn(0, HARD_CAP_MB)
    }

    /** The level the user hears: stream position, plus the boost once the stream is at max. */
    fun levelFor(streamFraction: Float, gainMb: Int): Float =
        if (streamFraction >= 1f) 1f + gainMb.coerceIn(0, HARD_CAP_MB) / BOOST_MAX_MB.toFloat() else streamFraction.coerceIn(0f, 1f)

    fun percent(level: Float): Int = (level.coerceIn(0f, MAX_LEVEL) * 100).roundToInt()
}
