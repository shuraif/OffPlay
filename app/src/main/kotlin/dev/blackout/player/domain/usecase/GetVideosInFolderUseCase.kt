package dev.blackout.player.domain.usecase

import dev.blackout.player.domain.model.SortDirection
import dev.blackout.player.domain.model.VideoItem
import dev.blackout.player.domain.model.VideoSort
import dev.blackout.player.domain.model.VideoSortField
import javax.inject.Inject

class GetVideosInFolderUseCase @Inject constructor() {

    operator fun invoke(videos: List<VideoItem>, folderId: Long, sort: VideoSort): List<VideoItem> =
        videos.filter { it.folderId == folderId }.sortedWith(videoComparator(sort))
}

internal fun videoComparator(sort: VideoSort): Comparator<VideoItem> {
    val collator = nameCollator()
    val byName = Comparator<VideoItem> { a, b -> collator.compare(a.name, b.name) }
    val base: Comparator<VideoItem> = when (sort.field) {
        VideoSortField.NAME -> byName
        VideoSortField.DATE -> compareBy<VideoItem> { it.dateAddedSec }.then(byName)
        VideoSortField.SIZE -> compareBy<VideoItem> { it.sizeBytes }.then(byName)
        VideoSortField.DURATION -> compareBy<VideoItem> { it.durationMs }.then(byName)
        VideoSortField.RESOLUTION ->
            compareBy<VideoItem> { minOf(it.width, it.height) }.thenBy { maxOf(it.width, it.height) }.then(byName)
        VideoSortField.LAST_PLAYED -> compareBy<VideoItem> { it.lastPlayedAt }.then(byName)
    }
    return if (sort.direction == SortDirection.ASC) base else base.reversed()
}
