package dev.blackout.player.domain.model

enum class StreamKind { VIDEO, AUDIO, SUBTITLE, OTHER }

/** One stream inside a media file, as reported by the platform's `MediaExtractor`. */
data class StreamInfo(
    val kind: StreamKind,
    val mimeType: String?,
    val language: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val bitrate: Int = 0,
    val channels: Int = 0,
    val sampleRate: Int = 0,
)

/** Everything the "View info" dialog shows. Fields that cannot be read stay at their default. */
data class FileInfo(
    val name: String,
    val path: String? = null,
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val mimeType: String? = null,
    val dateAddedSec: Long = 0L,
    val streams: List<StreamInfo> = emptyList(),
)
