package dev.blackout.player.domain

import dev.blackout.player.domain.model.NewVideoPolicy
import dev.blackout.player.domain.model.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewVideoPolicyTest {
    private val now = 100 * DAY

    @Test fun `recent and unplayed is NEW`() =
        assertTrue(NewVideoPolicy.isNew(video(1, added = now - 2 * DAY), now, 7))

    @Test fun `exactly at window boundary is still NEW`() =
        assertTrue(NewVideoPolicy.isNew(video(1, added = now - 7 * DAY), now, 7))

    @Test fun `just outside window is not NEW`() =
        assertFalse(NewVideoPolicy.isNew(video(1, added = now - 7 * DAY - 1), now, 7))

    @Test fun `opened video is never NEW`() =
        assertFalse(NewVideoPolicy.isNew(video(1, added = now - DAY, everPlayed = true), now, 7))

    @Test fun `window is configurable`() {
        val v = video(1, added = now - 20 * DAY)
        assertFalse(NewVideoPolicy.isNew(v, now, 7))
        assertTrue(NewVideoPolicy.isNew(v, now, 30))
        assertFalse(NewVideoPolicy.isNew(v, now, 1))
    }

    @Test fun `allowed windows match the spec`() =
        assertEquals(listOf(1, 3, 7, 30), NewVideoPolicy.ALLOWED_WINDOWS_DAYS)

    @Test fun `resume bar shows only between 0 and 95 percent`() {
        fun bar(progress: Long): Boolean = video(1, duration = 100_000, progressMs = progress).showsResumeBar
        assertFalse(bar(0))
        assertTrue(bar(1_000))
        assertTrue(bar(94_000))
        assertFalse(bar(95_000))
        assertFalse(bar(100_000))
    }

    @Test fun `progress fraction is safe with zero duration`() {
        val v: VideoItem = video(1, duration = 0, progressMs = 500)
        assertEquals(0f, v.progressFraction, 0f)
    }
}
