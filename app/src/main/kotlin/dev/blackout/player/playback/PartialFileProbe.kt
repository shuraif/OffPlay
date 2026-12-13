package dev.blackout.player.playback

import android.content.ContentResolver
import android.content.res.AssetFileDescriptor
import android.net.Uri
import dev.blackout.player.domain.model.PartialFile
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Finds out whether a source is a truncated Matroska file by reading its first bytes and its length. Blocking: call it
 * off the main thread. Best effort: anything unreadable counts as "not partial", and playback then reports the real error.
 * Shared by the extractor factory (so a partial file can play) and the player screen (so the user is told).
 */
class PartialFileProbe(private val resolver: ContentResolver) {

    fun probe(uri: Uri): PartialFile? = try {
        when (uri.scheme?.lowercase()) {
            ContentResolver.SCHEME_CONTENT -> resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                val size = afd.length.takeIf { it != AssetFileDescriptor.UNKNOWN_LENGTH } ?: afd.parcelFileDescriptor.statSize
                MatroskaProbe.partialFile(afd.createInputStream().use(::readHead), size)
            }
            ContentResolver.SCHEME_FILE -> uri.path?.let(::File)?.takeIf { it.isFile }?.let { file ->
                MatroskaProbe.partialFile(FileInputStream(file).use(::readHead), file.length())
            }
            else -> null
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun readHead(input: InputStream): ByteArray {
        val buf = ByteArray(MatroskaProbe.HEAD_BYTES)
        var n = 0
        while (n < buf.size) {
            val r = input.read(buf, n, buf.size - n)
            if (r < 0) break
            n += r
        }
        return buf.copyOf(n)
    }
}
