package dev.blackout.player.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playback_progress", indices = [Index("lastPlayedAt")])
data class PlaybackProgressEntity(
    /** `"ms:<mediaStoreId>"` or `"uri:<sha256>:<size>:<name>"`. */
    @PrimaryKey val mediaKey: String,
    val positionMs: Long,
    val durationMs: Long,
    val watched: Boolean,
    /** Persisted selection (language + index). */
    val audioTrackId: String?,
    val subtitleTrackId: String?,
    val subtitleDelayMs: Long,
    val lastPlayedAt: Long,
    val firstOpenedAt: Long,
) {
    companion object {
        fun keyForMediaStoreId(id: Long): String = "ms:$id"
    }
}
