package dev.blackout.player.domain

import dev.blackout.player.domain.usecase.SearchVideosUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchVideosUseCaseTest {
    private val useCase = SearchVideosUseCase()
    private val videos = listOf(
        video(1, name = "Holiday Trip 2024.mp4", folderId = 1),
        video(2, name = "holiday_beach.mkv", folderId = 2),
        video(3, name = "Lecture 01.mp4", folderId = 3),
    )

    @Test fun `matches across folders ignoring case`() {
        assertEquals(setOf(1L, 2L), useCase(videos, "HOLIDAY").map { it.id }.toSet())
    }

    @Test fun `matches substring in the middle`() {
        assertEquals(listOf(3L), useCase(videos, "ture 0").map { it.id })
    }

    @Test fun `blank query returns nothing`() {
        assertTrue(useCase(videos, "   ").isEmpty())
        assertTrue(useCase(videos, "").isEmpty())
    }

    @Test fun `no match returns empty`() {
        assertTrue(useCase(videos, "zzz").isEmpty())
    }

    @Test fun `query is trimmed`() {
        assertEquals(1, useCase(videos, "  lecture ").size)
    }

    @Test fun `filter keeps the incoming order instead of sorting by name`() {
        val inOrder = listOf(
            video(1, name = "Zebra holiday.mp4"),
            video(2, name = "Alpha holiday.mp4"),
            video(3, name = "Middle holiday.mp4"),
        )
        assertEquals(listOf(1L, 2L, 3L), useCase.filter(inOrder, "holiday").map { it.id })
        // the all-folders search, by contrast, sorts by name
        assertEquals(listOf(2L, 3L, 1L), useCase(inOrder, "holiday").map { it.id })
    }

    @Test fun `filter with a blank query keeps every video`() {
        assertEquals(videos, useCase.filter(videos, ""))
        assertEquals(videos, useCase.filter(videos, "   "))
    }

    @Test fun `filter hides what does not match and ignores case and padding`() {
        assertEquals(listOf(3L), useCase.filter(videos, "  LECTURE ").map { it.id })
        assertTrue(useCase.filter(videos, "zzz").isEmpty())
    }

    @Test fun `filter with a needle longer than the name does not crash`() {
        assertTrue(useCase.filter(videos, "x".repeat(200)).isEmpty())
    }

    @Test fun `needle longer than name does not crash`() {
        assertTrue(useCase(videos, "x".repeat(200)).isEmpty())
    }
}
