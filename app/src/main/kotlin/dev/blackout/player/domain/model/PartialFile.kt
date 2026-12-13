package dev.blackout.player.domain.model

/**
 * A media file that holds fewer bytes than its own header declares: an interrupted download, or a copy cut short
 * (for example at 2 GiB by an app that stops after one 32-bit-limited call). It can still play, but not seek.
 */
data class PartialFile(val actualBytes: Long, val expectedBytes: Long) {
    /** Share of the file that exists, 0..99. Never 100: a file that is a few bytes short is still incomplete. */
    val percentSaved: Int
        get() = if (expectedBytes <= 0L) 0 else (actualBytes * 100L / expectedBytes).toInt().coerceIn(0, 99)

    val missingBytes: Long get() = (expectedBytes - actualBytes).coerceAtLeast(0L)
}
