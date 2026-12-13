package dev.blackout.player.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import dev.blackout.player.domain.model.TrackOption

/** Turns Media3 `Tracks` into the sheets' [TrackOption]s, and applies a choice back (CLAUDE.md §5.3.1–5.3.2). */
object TrackMapper {
    /** Subtitle groups added from a file carry this prefix in their format id, set via `SubtitleConfiguration.setId`. */
    const val EXTERNAL_ID_PREFIX = "ext:"

    fun audio(tracks: Tracks): List<TrackOption> = options(tracks, C.TRACK_TYPE_AUDIO) { format ->
        TrackLabels.audio(format.language, format.sampleMimeType, format.channelCount, format.bitrate)
    }

    fun subtitles(tracks: Tracks): List<TrackOption> = options(tracks, C.TRACK_TYPE_TEXT) { format ->
        val base = TrackLabels.subtitle(format.language, format.label, format.originalMime())
        if (format.externalId() != null) format.label ?: base else base
    }

    private fun options(tracks: Tracks, type: Int, label: (Format) -> String): List<TrackOption> {
        val entries = ArrayList<Triple<Int, Int, Format>>()
        tracks.groups.forEachIndexed { g, group ->
            if (group.type != type) return@forEachIndexed
            for (t in 0 until group.length) entries += Triple(g, t, group.getTrackFormat(t))
        }
        // Ids count tracks of the same language among the *embedded* ones only, so adding a file never shifts them.
        val embedded = entries.filter { it.third.externalId() == null }
        val languages = embedded.map { it.third.language }
        return entries.map { (g, t, format) ->
            val group = tracks.groups[g]
            val externalId = format.externalId()
            TrackOption(
                id = externalId ?: TrackIds.of(languages, embedded.indexOfFirst { it.first == g && it.second == t }),
                label = label(format),
                supported = group.isTrackSupported(t),
                selected = group.isTrackSelected(t),
                groupIndex = g,
                trackIndex = t,
                language = format.language,
                external = externalId != null,
                bitmap = format.isBitmapSubtitle(),
            )
        }
    }

    /** Selects [option] (or turns the type off when null), replacing any earlier override for that type. */
    fun select(params: TrackSelectionParameters, tracks: Tracks, type: Int, option: TrackOption?): TrackSelectionParameters {
        val builder = params.buildUpon().clearOverridesOfType(type)
        if (option == null) return builder.setTrackTypeDisabled(type, true).build()
        val group = tracks.groups.getOrNull(option.groupIndex) ?: return params
        return builder
            .setTrackTypeDisabled(type, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    /** `ext:N` for a sideloaded file (Media3 may prefix the id, e.g. `1:ext:3`), else `null`. */
    private fun Format.externalId(): String? = id?.let { raw ->
        val i = raw.indexOf(EXTERNAL_ID_PREFIX)
        if (i >= 0) raw.substring(i) else null
    }

    /** Subtitles parsed during extraction report `application/x-media3-cues`; the real format is in `codecs`. */
    private fun Format.originalMime(): String? =
        if (sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) codecs ?: sampleMimeType else sampleMimeType ?: codecs

    private fun Format.isBitmapSubtitle(): Boolean = when (originalMime()) {
        MimeTypes.APPLICATION_PGS, MimeTypes.APPLICATION_VOBSUB, MimeTypes.APPLICATION_DVBSUBS -> true
        else -> false
    }
}
