package dev.blackout.player.domain.model

data class QueueEntry(
    val mediaKey: String,
    val uri: String,
    val title: String,
    val durationMs: Long,
    /** MediaStore `RELATIVE_PATH` and file name, used to find same-name subtitle files next to the video. */
    val relativePath: String? = null,
    val fileName: String? = null,
)

/** What the player should play: an ordered queue and which entry starts. */
data class PlaybackRequest(
    val queue: List<QueueEntry>,
    val startIndex: Int,
) {
    val start: QueueEntry get() = queue[startIndex]
}

object PlaybackRequests {
    /** Queue = the (already sorted) folder contents, starting at [startVideoId]. */
    fun fromLibrary(sortedFolderVideos: List<VideoItem>, startVideoId: Long): PlaybackRequest? {
        val index = sortedFolderVideos.indexOfFirst { it.id == startVideoId }
        if (index < 0) return null
        return PlaybackRequest(sortedFolderVideos.map { it.toEntry() }, index)
    }

    /**
     * External `ACTION_VIEW` (§5.1.5): the queue is the single item, plus "play next in folder" siblings
     * when the URI resolves to a MediaStore row and [siblings] (sorted) could be read.
     */
    fun fromExternal(
        launch: ExternalLaunch,
        displayName: String,
        sizeBytes: Long,
        siblings: List<VideoItem>,
    ): PlaybackRequest {
        val mediaStoreId = MediaKeys.mediaStoreVideoId(launch.uri)
        val index = if (mediaStoreId == null) -1 else siblings.indexOfFirst { it.id == mediaStoreId }
        if (index >= 0) {
            val queue = siblings.map { it.toEntry() }.toMutableList()
            launch.title?.let { queue[index] = queue[index].copy(title = it) }
            return PlaybackRequest(queue, index)
        }
        val title = launch.title ?: displayName.ifBlank { launch.uri.substringAfterLast('/') }
        val entry = QueueEntry(
            mediaKey = MediaKeys.forExternal(launch.uri, sizeBytes, displayName),
            uri = launch.uri,
            title = title,
            durationMs = 0L,
            fileName = displayName.ifBlank { null },
        )
        return PlaybackRequest(listOf(entry), 0)
    }

    private fun VideoItem.toEntry() = QueueEntry(MediaKeys.forMediaStoreId(id), uri, name, durationMs, folderPath, name)
}
