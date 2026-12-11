package dev.blackout.player.domain

import dev.blackout.player.domain.model.VideoItem

internal const val DAY = 86_400L

internal fun video(
    id: Long,
    name: String = "v$id.mp4",
    folderId: Long = 1,
    folderName: String = "Movies",
    size: Long = 1_000,
    added: Long = 0,
    duration: Long = 60_000,
    width: Int = 1920,
    height: Int = 1080,
    everPlayed: Boolean = false,
    progressMs: Long = 0,
    watched: Boolean = false,
    lastPlayedAt: Long = 0,
) = VideoItem(
    id = id, uri = "content://media/external/video/media/$id", name = name,
    folderId = folderId, folderName = folderName, folderPath = "Movies/",
    durationMs = duration, width = width, height = height, sizeBytes = size,
    dateAddedSec = added, mimeType = "video/mp4",
    progressMs = progressMs, watched = watched, everPlayed = everPlayed, lastPlayedAt = lastPlayedAt,
)
