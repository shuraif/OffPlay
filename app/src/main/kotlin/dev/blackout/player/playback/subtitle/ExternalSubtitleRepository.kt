package dev.blackout.player.playback.subtitle

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.blackout.player.core.common.DispatcherProvider
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** A subtitle file the user added, decoded and stored as UTF-8 in the app cache. */
data class LoadedSubtitle(
    val id: String,
    val displayName: String,
    val format: SubtitleFormat,
    /** UTF-8 copy with no offset; shifted copies are derived from it. */
    val baseFile: File,
)

sealed interface SubtitleLoadResult {
    data class Ok(val subtitle: LoadedSubtitle) : SubtitleLoadResult
    data object Unsupported : SubtitleLoadResult
    data object Failed : SubtitleLoadResult
}

/**
 * Reads external subtitle files (CLAUDE.md §4.4, §5.3.2). Every file is re-encoded to UTF-8 into `cacheDir/subs/`
 * because Media3's parsers assume UTF-8, and delayed copies are written next to it. Nothing leaves the sandbox.
 */
@Singleton
class ExternalSubtitleRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val contentResolver: ContentResolver,
    private val dispatchers: DispatcherProvider,
) {
    private val dir = File(context.cacheDir, "subs")

    suspend fun load(uri: Uri, id: String): SubtitleLoadResult = withContext(dispatchers.io) {
        val name = displayName(uri)
        val format = SubtitleFormat.fromFileName(name) ?: return@withContext SubtitleLoadResult.Unsupported
        val bytes = try {
            contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (_: SecurityException) {
            null
        } catch (_: java.io.IOException) {
            null
        } ?: return@withContext SubtitleLoadResult.Failed
        if (bytes.size > MAX_BYTES) return@withContext SubtitleLoadResult.Failed
        dir.mkdirs()
        val base = File(dir, "${safe(id)}.${format.extensions.first()}")
        base.writeText(SubtitleCharset.decode(bytes), Charsets.UTF_8)
        SubtitleLoadResult.Ok(LoadedSubtitle(id, name ?: "subtitle", format, base))
    }

    /** A copy of [subtitle] with every cue shifted by [offsetMs]; the base file itself for 0. */
    suspend fun shifted(subtitle: LoadedSubtitle, offsetMs: Long): File = withContext(dispatchers.io) {
        if (offsetMs == 0L) return@withContext subtitle.baseFile
        val out = File(dir, "${safe(subtitle.id)}_${offsetMs}.${subtitle.format.extensions.first()}")
        if (!out.exists()) {
            out.writeText(SubtitleShifter.shift(subtitle.baseFile.readText(Charsets.UTF_8), subtitle.format, offsetMs), Charsets.UTF_8)
        }
        out
    }

    /** Clears every cached subtitle; called when a new playback session starts. */
    suspend fun clear() = withContext(dispatchers.io) { dir.listFiles()?.forEach { it.delete() } }

    private fun displayName(uri: Uri): String? = when (uri.scheme?.lowercase()) {
        ContentResolver.SCHEME_CONTENT -> try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: SecurityException) {
            null
        }
        ContentResolver.SCHEME_FILE -> uri.lastPathSegment
        else -> null
    } ?: uri.lastPathSegment

    private fun safe(id: String) = id.replace(Regex("[^A-Za-z0-9_-]"), "_")

    private companion object {
        /** Subtitle files are text; anything this large is not one and is refused. */
        const val MAX_BYTES = 10 * 1024 * 1024
    }
}
