package dev.blackout.player.domain

import dev.blackout.player.domain.model.VideoSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSelectionTest {
    @Test fun `starts empty and inactive`() {
        assertFalse(VideoSelection().isActive)
        assertEquals(0, VideoSelection().count)
    }

    @Test fun `long press starts a selection`() {
        val s = VideoSelection().longPress(5)
        assertTrue(s.isActive)
        assertEquals(setOf(5L), s.ids)
        assertTrue(5L in s)
    }

    @Test fun `long press while selecting toggles instead of restarting`() {
        val s = VideoSelection().longPress(1).longPress(2)
        assertEquals(setOf(1L, 2L), s.ids)
        assertEquals(setOf(2L), s.longPress(1).ids)
    }

    @Test fun `deselecting the last item leaves selection mode`() {
        val s = VideoSelection().longPress(1).toggle(1)
        assertFalse(s.isActive)
    }

    @Test fun `select all and all selected`() {
        val visible = listOf(1L, 2L, 3L)
        val s = VideoSelection().selectAll(visible)
        assertEquals(3, s.count)
        assertTrue(s.allSelected(visible))
        assertFalse(VideoSelection().longPress(1).allSelected(visible))
        assertFalse(VideoSelection().allSelected(emptyList()))
    }

    @Test fun `pruned drops items that are no longer listed`() {
        val s = VideoSelection(setOf(1, 2, 3))
        assertEquals(setOf(1L, 3L), s.pruned(setOf(1, 3, 9)).ids)
        assertFalse(s.pruned(emptySet()).isActive)
    }

    @Test fun `pruned returns the same instance when nothing changes`() {
        val s = VideoSelection(setOf(1, 2))
        assertSame(s, s.pruned(setOf(1, 2, 3)))
    }

    @Test fun `cleared empties it`() = assertFalse(VideoSelection(setOf(1, 2)).cleared().isActive)
}
