package dev.blackout.player.domain.model

data class VideoFolder(
    val id: Long,
    val name: String,
    val path: String,
    val videoCount: Int,
    val newCount: Int,
    val totalSizeBytes: Long,
    /** Newest `dateAddedSec` among the folder's videos; drives the "Date added" folder sort. */
    val newestDateAddedSec: Long,
) {
    val hasNew: Boolean get() = newCount > 0
}
