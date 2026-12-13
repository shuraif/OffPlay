package dev.blackout.player.feature.library.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.blackout.player.data.settings.LibraryViewMode
import dev.blackout.player.domain.model.VideoItem

/** Shared list/grid body used by the folder-videos and search screens. */
@Composable
fun VideoCollection(
    videos: List<VideoItem>,
    newIds: Set<Long>,
    viewMode: LibraryViewMode,
    onVideoClick: (VideoItem) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onVideoLongClick: ((VideoItem) -> Unit)? = null,
    /** Selected ids while selecting, or `null` when not in selection mode. */
    selectedIds: Set<Long>? = null,
) {
    when (viewMode) {
        LibraryViewMode.LIST -> LazyColumn(modifier, contentPadding = contentPadding) {
            items(videos, key = { it.id }, contentType = { "video" }) { video ->
                VideoRow(
                    video, isNew = video.id in newIds, onClick = { onVideoClick(video) },
                    onLongClick = onVideoLongClick?.let { { it(video) } }, selected = selectedIds?.let { video.id in it },
                )
            }
        }
        LibraryViewMode.GRID -> LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = modifier,
            contentPadding = contentPadding,
        ) {
            gridItems(videos, key = { it.id }, contentType = { "video" }) { video ->
                VideoGridCell(
                    video, isNew = video.id in newIds, onClick = { onVideoClick(video) },
                    onLongClick = onVideoLongClick?.let { { it(video) } }, selected = selectedIds?.let { video.id in it },
                )
            }
        }
    }
}
