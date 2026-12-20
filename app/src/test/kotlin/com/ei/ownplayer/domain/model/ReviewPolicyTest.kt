package com.ei.ownplayer.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPolicyTest {
    @Test fun `asks after the second watched video, then the tenth, then never`() {
        assertFalse(ReviewPolicy.isDue(completedPlaybacks = 1, handled = 0))
        assertTrue(ReviewPolicy.isDue(2, 0))
        assertFalse(ReviewPolicy.isDue(9, 1))
        assertTrue(ReviewPolicy.isDue(10, 1))
        assertFalse(ReviewPolicy.isDue(500, 2))
    }

    @Test fun `a prompt handles every milestone already reached`() {
        assertEquals(1, ReviewPolicy.handledAfterPrompt(2))
        assertEquals(1, ReviewPolicy.handledAfterPrompt(9))
        assertEquals(2, ReviewPolicy.handledAfterPrompt(10))
        assertEquals(2, ReviewPolicy.handledAfterPrompt(40))
        assertFalse(ReviewPolicy.isDue(40, ReviewPolicy.handledAfterPrompt(40)))
    }

    @Test fun `a minute of real playing counts, a quick look does not`() {
        assertTrue(PlayCountPolicy.counts(60_000, 7_200_000, ended = false))
        assertFalse(PlayCountPolicy.counts(59_999, 7_200_000, ended = false))
        assertFalse(PlayCountPolicy.counts(5_000, 7_200_000, ended = false))
    }

    @Test fun `a short clip played to the end counts`() {
        assertTrue(PlayCountPolicy.counts(10_000, 30_000, ended = true))
        assertTrue(PlayCountPolicy.counts(3_000, 6_000, ended = true))
        assertFalse(PlayCountPolicy.counts(1_000, 30_000, ended = true))
        assertFalse(PlayCountPolicy.counts(10_000, 30_000, ended = false))
    }
}
