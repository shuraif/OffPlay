package dev.blackout.player.playback

import android.content.ContentResolver
import android.content.res.AssetFileDescriptor
import android.net.Uri
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.SubtitleParser
import java.io.File
import java.io.FileInputStream
import java.io.IOException

/**
 * Lets a truncated MKV play. Such a file (an interrupted download, or one cut at 2 GiB by a FAT32 card or a 32-bit
 * copy tool) still holds playable video, but Media3 normally seeks to the end to read the seek index (`Cues`), which
 * is gone, and the whole playback fails with `IO_READ_POSITION_OUT_OF_RANGE`.
 *
 * For each source, the first bytes are checked with [MatroskaProbe]. A truncated MKV gets
 * `FLAG_DISABLE_SEEK_FOR_CUES`, so it plays up to where the file ends. Without the index it is not seekable; the
 * player reports that and the UI explains it. Complete files use the default extractors unchanged.
 *
 * Runs on ExoPlayer's loading thread, never the main thread, so the small read is fine there.
 */
class TruncationAwareExtractorsFactory(private val resolver: ContentResolver) : ExtractorsFactory {
    private val normal = DefaultExtractorsFactory()
    private val truncated = DefaultExtractorsFactory().setMatroskaExtractorFlags(MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES)

    override fun createExtractors(): Array<Extractor> = normal.createExtractors()

    override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
        if (isTruncatedMatroska(uri)) truncated.createExtractors(uri, responseHeaders) else normal.createExtractors(uri, responseHeaders)

    // DefaultMediaSourceFactory configures text handling through these; both copies must see the same settings.
    override fun setSubtitleParserFactory(subtitleParserFactory: SubtitleParser.Factory): ExtractorsFactory {
        normal.setSubtitleParserFactory(subtitleParserFactory)
        truncated.setSubtitleParserFactory(subtitleParserFactory)
        return this
    }

    @Deprecated("Mirrors the deprecated Media3 API it forwards to")
    override fun experimentalSetTextTrackTranscodingEnabled(textTrackTranscodingEnabled: Boolean): ExtractorsFactory {
        @Suppress("DEPRECATION")
        normal.experimentalSetTextTrackTranscodingEnabled(textTrackTranscodingEnabled)
        @Suppress("DEPRECATION")
        truncated.experimentalSetTextTrackTranscodingEnabled(textTrackTranscodingEnabled)
        return this
    }

    override fun experimentalSetCodecsToParseWithinGopSampleDependencies(codecsToParseWithinGopSampleDependencies: Int): ExtractorsFactory {
        normal.experimentalSetCodecsToParseWithinGopSampleDependencies(codecsToParseWithinGopSampleDependencies)
        truncated.experimentalSetCodecsToParseWithinGopSampleDependencies(codecsToParseWithinGopSampleDependencies)
        return this
    }

    /** Best effort: any failure to read means "not truncated", and normal extraction then reports the real error. */
    private fun isTruncatedMatroska(uri: Uri): Boolean = try {
        when (uri.scheme?.lowercase()) {
            ContentResolver.SCHEME_CONTENT -> resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                val size = afd.length.takeIf { it != AssetFileDescriptor.UNKNOWN_LENGTH } ?: afd.parcelFileDescriptor.statSize
                MatroskaProbe.isTruncated(afd.createInputStream().use(::readHead), size)
            } ?: false
            ContentResolver.SCHEME_FILE -> uri.path?.let(::File)?.takeIf { it.isFile }?.let { file ->
                MatroskaProbe.isTruncated(FileInputStream(file).use(::readHead), file.length())
            } ?: false
            else -> false
        }
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    private fun readHead(input: java.io.InputStream): ByteArray {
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
