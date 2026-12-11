package dev.blackout.player.domain

import dev.blackout.player.domain.model.FolderSort
import dev.blackout.player.domain.model.FolderSortField
import dev.blackout.player.domain.model.SortDirection
import dev.blackout.player.domain.usecase.GetFoldersUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GetFoldersUseCaseTest {
    private val useCase = GetFoldersUseCase()
    private val now = 100 * DAY

    private val videos = listOf(
        video(1, folderId = 10, folderName = "Camera", size = 500, added = now - 1 * DAY),
        video(2, folderId = 10, folderName = "Camera", size = 700, added = now - 50 * DAY),
        video(3, folderId = 20, folderName = "Anime", size = 5_000, added = now - 30 * DAY),
        video(4, folderId = 30, folderName = "movies", size = 100, added = now - 2 * DAY, everPlayed = true),
        video(5, folderId = 30, folderName = "movies", size = 100, added = now - 3 * DAY, everPlayed = true),
        video(6, folderId = 30, folderName = "movies", size = 100, added = now - 3 * DAY, everPlayed = true),
    )

    private fun run(sort: FolderSort, days: Int = 7) = useCase(videos, now, days, sort)

    @Test fun `groups by bucket with accurate counts and sizes`() {
        val byId = run(FolderSort()).associateBy { it.id }
        assertEquals(3, byId.size)
        assertEquals(2, byId.getValue(10).videoCount)
        assertEquals(1_200L, byId.getValue(10).totalSizeBytes)
        assertEquals(1, byId.getValue(20).videoCount)
        assertEquals(3, byId.getValue(30).videoCount)
    }

    @Test fun `NEW count only includes recent never-played videos`() {
        val byId = run(FolderSort()).associateBy { it.id }
        assertEquals(1, byId.getValue(10).newCount)   // only video 1 is within 7d
        assertEquals(0, byId.getValue(20).newCount)   // 30d old
        assertEquals(0, byId.getValue(30).newCount)   // recent but already played
        assertTrue(byId.getValue(10).hasNew)
        assertFalse(byId.getValue(30).hasNew)
    }

    @Test fun `wider NEW window includes older videos`() {
        val byId = run(FolderSort(), days = 30).associateBy { it.id }
        assertEquals(1, byId.getValue(20).newCount)
    }

    @Test fun `name sort is case insensitive`() {
        val names = run(FolderSort(FolderSortField.NAME, SortDirection.ASC)).map { it.name }
        assertEquals(listOf("Anime", "Camera", "movies"), names)
    }

    @Test fun `name sort descending reverses`() {
        val names = run(FolderSort(FolderSortField.NAME, SortDirection.DESC)).map { it.name }
        assertEquals(listOf("movies", "Camera", "Anime"), names)
    }

    @Test fun `date added uses newest video in folder`() {
        val ids = run(FolderSort(FolderSortField.DATE_ADDED, SortDirection.DESC)).map { it.id }
        assertEquals(listOf(10L, 30L, 20L), ids)
    }

    @Test fun `video count sort`() {
        val ids = run(FolderSort(FolderSortField.VIDEO_COUNT, SortDirection.DESC)).map { it.id }
        assertEquals(listOf(30L, 10L, 20L), ids)
    }

    @Test fun `total size sort`() {
        val ids = run(FolderSort(FolderSortField.TOTAL_SIZE, SortDirection.ASC)).map { it.id }
        assertEquals(listOf(30L, 10L, 20L), ids)
    }

    @Test fun `empty library yields no folders`() {
        assertTrue(useCase(emptyList(), now, 7, FolderSort()).isEmpty())
    }
}
