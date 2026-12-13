package dev.blackout.player.feature.player.surface

/**
 * Container rotation that the video decoder did not apply.
 *
 * Phone cameras record portrait clips as landscape pixels plus a rotation flag. `MediaCodec` applies the flag and
 * reports the already-rotated size; the FFmpeg software decoder draws the raw pixels and reports the raw size, so
 * the picture comes out sideways and the player picks landscape. We spot that case by comparing the size the
 * renderer reports with the track's own size: for a 90/270 flag they are equal only when nothing was rotated.
 */
object VideoRotation {

    /**
     * Degrees (90 or 270) the UI has to rotate the picture by, or 0 when nothing is left to apply.
     * A 180 flag can't be detected this way (the size does not change), so it is left alone.
     */
    fun unapplied(
        trackWidth: Int,
        trackHeight: Int,
        rotationDegrees: Int,
        renderedWidth: Int,
        renderedHeight: Int,
    ): Int {
        val rotation = ((rotationDegrees % 360) + 360) % 360
        if (rotation != 90 && rotation != 270) return 0
        if (trackWidth <= 0 || trackHeight <= 0 || renderedWidth <= 0 || renderedHeight <= 0) return 0
        if (trackWidth == trackHeight) return 0
        return if (renderedWidth == trackWidth && renderedHeight == trackHeight) rotation else 0
    }

    /** Size as the viewer sees it once [unappliedRotation] has been applied. */
    fun displayed(width: Int, height: Int, unappliedRotation: Int): Pair<Int, Int> =
        if (unappliedRotation == 90 || unappliedRotation == 270) height to width else width to height
}
