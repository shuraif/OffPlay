package dev.blackout.player.domain.model

/** One selectable audio or subtitle track as the sheets show it (CLAUDE.md §5.3.1). */
data class TrackOption(
    /** Persistable id (`en#0`) for embedded tracks, `ext:N` for a subtitle file added this session. */
    val id: String,
    val label: String,
    val supported: Boolean,
    val selected: Boolean,
    /** Where to find the track again in `Tracks.groups` (kept as plain ints so the domain stays Android-free). */
    val groupIndex: Int,
    val trackIndex: Int,
    val language: String? = null,
    val external: Boolean = false,
    /** PGS / VobSub / DVB: shown but cannot be restyled. */
    val bitmap: Boolean = false,
)

/** Per-video choices persisted in Room (§5.5). */
data class TrackChoices(
    val audioTrackId: String? = null,
    val subtitleTrackId: String? = null,
    val subtitleDelayMs: Long = 0L,
)
