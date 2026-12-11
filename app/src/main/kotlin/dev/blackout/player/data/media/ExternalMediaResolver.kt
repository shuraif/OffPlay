package dev.blackout.player.data.media

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import dev.blackout.player.core.common.DispatcherProvider
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class ExternalMediaInfo(val displayName: String, val sizeBytes: Long)

/** Reads display name and size of an externally supplied URI. Never throws. */
@Singleton
class ExternalMediaResolver @Inject constructor(
    private val contentResolver: ContentResolver,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun resolve(uriString: String): ExternalMediaInfo = withContext(dispatchers.io) {
        val uri = Uri.parse(uriString)
        val fallbackName = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
        when (uri.scheme?.lowercase()) {
            "content" -> queryContent(uri, fallbackName)
            "file" -> uri.path?.let(::File)?.let { ExternalMediaInfo(it.name, it.length()) }
            else -> null
        } ?: ExternalMediaInfo(fallbackName, 0L)
    }

    private fun queryContent(uri: Uri, fallbackName: String): ExternalMediaInfo? = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { c ->
                if (!c.moveToFirst()) return@use null
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                ExternalMediaInfo(
                    displayName = (if (nameIdx >= 0) c.getString(nameIdx) else null) ?: fallbackName,
                    sizeBytes = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else 0L,
                )
            }
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
