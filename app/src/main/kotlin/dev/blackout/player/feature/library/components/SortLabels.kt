package dev.blackout.player.feature.library.components

import androidx.annotation.StringRes
import dev.blackout.player.R
import dev.blackout.player.domain.model.FolderSortField
import dev.blackout.player.domain.model.VideoSortField

@StringRes
fun FolderSortField.labelRes(): Int = when (this) {
    FolderSortField.NAME -> R.string.sort_name
    FolderSortField.DATE_ADDED -> R.string.sort_date_added
    FolderSortField.VIDEO_COUNT -> R.string.sort_video_count
    FolderSortField.TOTAL_SIZE -> R.string.sort_total_size
}

@StringRes
fun VideoSortField.labelRes(): Int = when (this) {
    VideoSortField.NAME -> R.string.sort_name
    VideoSortField.DATE -> R.string.sort_date
    VideoSortField.SIZE -> R.string.sort_size
    VideoSortField.DURATION -> R.string.sort_duration
    VideoSortField.RESOLUTION -> R.string.sort_resolution
    VideoSortField.LAST_PLAYED -> R.string.sort_last_played
}
