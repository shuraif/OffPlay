package com.ei.ownplayer.feature.player.pip

/**
 * The decisions behind picture-in-picture (CLAUDE.md §5.3.4), kept free of Android types so they can be unit-tested.
 */
object PipPolicy {
    /** A shape as width and height, in any unit. */
    data class Ratio(val width: Int, val height: Int)

    /** A rectangle in window pixels. */
    data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int)

    // Android rejects a PiP aspect ratio outside 1:2.39 .. 2.39:1.
    private const val MAX_NUMERATOR = 239
    private const val MAX_DENOMINATOR = 100

    /**
     * The window shape for a video of [width] x [height], squeezed into the range the system accepts, or `null` while the
     * size is not known yet (the system then keeps its default).
     */
    fun aspect(width: Int, height: Int): Ratio? = when {
        width <= 0 || height <= 0 -> null
        width.toLong() * MAX_DENOMINATOR > height.toLong() * MAX_NUMERATOR -> Ratio(MAX_NUMERATOR, MAX_DENOMINATOR)
        height.toLong() * MAX_DENOMINATOR > width.toLong() * MAX_NUMERATOR -> Ratio(MAX_DENOMINATOR, MAX_NUMERATOR)
        else -> Ratio(width, height)
    }

    /**
     * Whether leaving the app should shrink the video into a window: the setting is on, a video is really playing, and
     * nothing is waiting for the user (an error, the resume prompt, the partial-file warning). "Play as audio" has its
     * own way out of the app and never shrinks.
     */
    fun autoEnter(enabled: Boolean, playing: Boolean, hasError: Boolean, promptShowing: Boolean, playAsAudio: Boolean): Boolean =
        enabled && playing && !hasError && !promptShowing && !playAsAudio

    /**
     * Where the picture is on screen, so the system can grow the window out of it. Only an unzoomed picture that fits the
     * screen has a rectangle that matches the window's shape; anything else returns `null` and the system animates
     * from the whole screen.
     */
    fun sourceRect(containerWidth: Int, containerHeight: Int, videoWidth: Int, videoHeight: Int, fitsScreen: Boolean): Box? {
        if (!fitsScreen || containerWidth <= 0 || containerHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return null
        val scale = minOf(containerWidth.toDouble() / videoWidth, containerHeight.toDouble() / videoHeight)
        val shownWidth = Math.round(videoWidth * scale).toInt()
        val shownHeight = Math.round(videoHeight * scale).toInt()
        val left = (containerWidth - shownWidth) / 2
        val top = (containerHeight - shownHeight) / 2
        return Box(left, top, left + shownWidth, top + shownHeight)
    }
}
