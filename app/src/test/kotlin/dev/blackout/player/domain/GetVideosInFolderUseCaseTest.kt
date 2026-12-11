package dev.blackout.player.domain

import dev.blackout.player.domain.model.SortDirection
import dev.blackout.player.domain.model.VideoSort
import dev.blackout.player.domain.model.VideoSortField
import dev.blackout.player.domain.usecase.GetVideosInFolderUseCase
import org.junit.Assert.assertEquals
import org.junit.Test

class GetVideosInFolderUseCaseTest {
    private val useCase = GetVideosInFolderUseCase()

    private val videos = listOf(
        video(1, name = "b.mp4", size = 300, added = 10, duration = 5_000, width = 1280, height = 720, lastPlayedAt = 5),
        video(2, name = "A.mp4", size = 100, added = 30, duration = 9_000, width = 3840, height = 2160, lastPlayedAt = 0),
        video(3, name = "c.mp4", size = 200, added = 20, duration = 1_000, width = 640, height = 480, lastPlayedAt = 9),
        video(4, name = "other.mp4", folderId = 99),
    )

    private fun ids(field: VideoSortField, dir: SortDirection) =
        useCase(videos, folderId = 1, sort = VideoSort(field, dir)).map { it.id }

    @Test fun `only videos from requested folder`() {
        assertEquals(3, useCase(videos, 1, VideoSort()).size)
    }

    @Test fun `name ignores case`() = assertEquals(listOf(2L, 1L, 3L), ids(VideoSortField.NAME, SortDirection.ASC))
    @Test fun `date`() = assertEquals(listOf(2L, 3L, 1L), ids(VideoSortField.DATE, SortDirection.DESC))
    @Test fun `size`() = assertEquals(listOf(1L, 3L, 2L), ids(VideoSortField.SIZE, SortDirection.DESC))
    @Test fun `duration`() = assertEquals(listOf(3L, 1L, 2L), ids(VideoSortField.DURATION, SortDirection.ASC))
    @Test fun `resolution`() = assertEquals(listOf(2L, 1L, 3L), ids(VideoSortField.RESOLUTION, SortDirection.DESC))
    @Test fun `last played`() = assertEquals(listOf(3L, 1L, 2L), ids(VideoSortField.LAST_PLAYED, SortDirection.DESC))
}
