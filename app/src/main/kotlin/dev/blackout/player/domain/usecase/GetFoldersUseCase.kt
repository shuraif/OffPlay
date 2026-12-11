package dev.blackout.player.domain.usecase

import dev.blackout.player.domain.model.FolderSort
import dev.blackout.player.domain.model.FolderSortField
import dev.blackout.player.domain.model.NewVideoPolicy
import dev.blackout.player.domain.model.SortDirection
import dev.blackout.player.domain.model.VideoFolder
import dev.blackout.player.domain.model.VideoItem
import java.text.Collator
import javax.inject.Inject

/** Groups videos by `BUCKET_ID` into folders and sorts them. Pure; no I/O. */
class GetFoldersUseCase @Inject constructor() {

    operator fun invoke(
        videos: List<VideoItem>,
        nowSec: Long,
        newWindowDays: Int,
        sort: FolderSort,
    ): List<VideoFolder> {
        val folders = videos.groupBy { it.folderId }.map { (id, items) ->
            val first = items.first()
            VideoFolder(
                id = id,
                name = first.folderName,
                path = first.folderPath,
                videoCount = items.size,
                newCount = items.count { NewVideoPolicy.isNew(it, nowSec, newWindowDays) },
                totalSizeBytes = items.sumOf { it.sizeBytes },
                newestDateAddedSec = items.maxOf { it.dateAddedSec },
            )
        }
        return folders.sortedWith(comparatorFor(sort))
    }

    private fun comparatorFor(sort: FolderSort): Comparator<VideoFolder> {
        val collator = nameCollator()
        val byName = Comparator<VideoFolder> { a, b -> collator.compare(a.name, b.name) }
        val base: Comparator<VideoFolder> = when (sort.field) {
            FolderSortField.NAME -> byName
            FolderSortField.DATE_ADDED -> compareBy<VideoFolder> { it.newestDateAddedSec }.then(byName)
            FolderSortField.VIDEO_COUNT -> compareBy<VideoFolder> { it.videoCount }.then(byName)
            FolderSortField.TOTAL_SIZE -> compareBy<VideoFolder> { it.totalSizeBytes }.then(byName)
        }
        return if (sort.direction == SortDirection.ASC) base else base.reversed()
    }
}

/** Case-insensitive, locale-aware collator (§5.1.3). SECONDARY strength ignores case but keeps accents. */
internal fun nameCollator(): Collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
