package dev.blackout.player.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.MediaItem

/**
 * Carries sideloaded subtitle configurations through `MediaItem.RequestMetadata.extras`. A `MediaController` may drop
 * `MediaItem.localConfiguration` on its way to the session, and the subtitle list lives there, so the UI writes both.
 */
object SubtitleExtras {
    private const val URIS = "dev.blackout.player.sub.uris"
    private const val MIMES = "dev.blackout.player.sub.mimes"
    private const val IDS = "dev.blackout.player.sub.ids"
    private const val LABELS = "dev.blackout.player.sub.labels"

    fun write(into: Bundle, configs: List<MediaItem.SubtitleConfiguration>) {
        into.putStringArrayList(URIS, ArrayList(configs.map { it.uri.toString() }))
        into.putStringArrayList(MIMES, ArrayList(configs.map { it.mimeType.orEmpty() }))
        into.putStringArrayList(IDS, ArrayList(configs.map { it.id.orEmpty() }))
        into.putStringArrayList(LABELS, ArrayList(configs.map { it.label.orEmpty() }))
    }

    fun read(extras: Bundle?): List<MediaItem.SubtitleConfiguration> {
        val uris = extras?.getStringArrayList(URIS) ?: return emptyList()
        val mimes = extras.getStringArrayList(MIMES).orEmpty()
        val ids = extras.getStringArrayList(IDS).orEmpty()
        val labels = extras.getStringArrayList(LABELS).orEmpty()
        return uris.mapIndexed { i, uri ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(uri))
                .setMimeType(mimes.getOrNull(i)?.ifEmpty { null })
                .setId(ids.getOrNull(i)?.ifEmpty { null })
                .setLabel(labels.getOrNull(i)?.ifEmpty { null })
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        }
    }
}
