package dev.blackout.player.domain.model

data class PlaybackProgress(
    val positionMs: Long,
    val durationMs: Long,
    val watched: Boolean,
)
