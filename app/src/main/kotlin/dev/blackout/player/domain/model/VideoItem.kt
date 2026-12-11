package dev.blackout.player.domain.model

/**
 * A single video file. MediaStore is the source of truth for the file itself;
 * the progress fields are joined in memory from Room.
 *
 * Deviation from CLAUDE.md §5.1.2: [uri] is a `String` (the content URI) so the domain layer stays free of
 * Android imports. UI/data layers parse it with `Uri.parse`.
 */
data class VideoItem(
    val id: Long,
    val uri: String,
    val name: String,
    val folderId: Long,
    val folderName: String,
    val folderPath: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val mimeType: String,
    // joined from Room:
    val progressMs: Long = 0L,
    val watched: Boolean = false,
    val everPlayed: Boolean = false,
    val lastPlayedAt: Long = 0L,
) {
    /** Fraction in 0..1 of how far the user has watched; 0 when never played or already watched. */
    val progressFraction: Float
        get() = if (durationMs <= 0L) 0f else (progressMs.toFloat() / durationMs).coerceIn(0f, 1f)

    /** Resume bar is shown when `0 < progress < 95%` (§5.1.4). */
    val showsResumeBar: Boolean
        get() = progressFraction > 0f && progressFraction < WATCHED_THRESHOLD

    companion object {
        const val WATCHED_THRESHOLD = 0.95f
    }
}
