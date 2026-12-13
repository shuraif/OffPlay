package dev.blackout.player.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import dev.blackout.player.core.common.DispatcherProvider
import dev.blackout.player.playback.subtitle.SubtitleFormat
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Finds same-basename subtitle files next to a video through MediaStore (CLAUDE.md §4.4): `Movie.mkv` →
 * `Movie.srt`, `Movie.en.srt`, ... MediaStore only exposes such files to an app that created them or holds broader
 * storage access, which OffPlay never asks for, so on most devices this returns nothing and the manual
 * "Add subtitle file…" picker is the path that works. It never throws.
 */
@Singleton
class SubtitleSidecarFinder @Inject constructor(
    private val contentResolver: ContentResolver,
    private val dispatchers: DispatcherProvider,
) {
    data class Sidecar(val uri: Uri, val displayName: String)

    suspend fun find(relativePath: String?, videoFileName: String?): List<Sidecar> = withContext(dispatchers.io) {
        if (relativePath.isNullOrBlank() || videoFileName.isNullOrBlank()) return@withContext emptyList()
        val base = videoFileName.substringBeforeLast('.')
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
        val args = arrayOf(relativePath, "${base.replace("%", "\\%").replace("_", "\\_")}%")
        try {
            contentResolver.query(collection, arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME), selection, args, null)
                ?.use { c ->
                    buildList {
                        while (c.moveToNext()) {
                            val name = c.getString(1) ?: continue
                            if (SubtitleFormat.fromFileName(name) == null) continue
                            if (!name.substringBeforeLast('.').startsWith(base)) continue
                            add(Sidecar(ContentUris.withAppendedId(collection, c.getLong(0)), name))
                        }
                    }
                }.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }
}
