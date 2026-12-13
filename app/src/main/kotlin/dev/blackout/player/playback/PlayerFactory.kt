package dev.blackout.player.playback

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import dev.blackout.player.data.settings.DecoderMode

/** Builds the single ExoPlayer used by `PlaybackService` (CLAUDE.md §5.4). */
object PlayerFactory {

    fun build(context: Context, mode: DecoderMode, preferredAudioLang: String? = null): ExoPlayer {
        val extensionMode = when (mode) {
            // MediaCodec first; FFmpeg only when no MediaCodec decoder can handle the stream (e.g. 10-bit HEVC on a Main-only SoC).
            DecoderMode.HARDWARE_FIRST -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            // FFmpeg decoders are tried before MediaCodec ones.
            DecoderMode.SOFTWARE_PREFERRED -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        }
        // NextLib adds FFmpeg audio decoders and software video decoders (H.264, HEVC incl. 10-bit, VP8/VP9, MPEG-2).
        val renderersFactory = NextRenderersFactory(context)
            .setExtensionRendererMode(extensionMode)
            .setEnableDecoderFallback(true)
            .setMediaCodecSelector(
                if (mode == DecoderMode.SOFTWARE_PREFERRED) softwareFirstSelector else MediaCodecSelector.DEFAULT,
            )

        // A truncated MKV would fail outright; play what exists instead (see TruncationAwareExtractorsFactory).
        val mediaSourceFactory = DefaultMediaSourceFactory(context, TruncationAwareExtractorsFactory(PartialFileProbe(context.contentResolver)))

        return ExoPlayer.Builder(context, renderersFactory, mediaSourceFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .build()
            .also { player ->
                if (preferredAudioLang != null) {
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .setPreferredAudioLanguages(preferredAudioLang)
                        .build()
                }
            }
    }

    /** Video only: prefer software-implemented MediaCodec decoders; audio MIME types are untouched. */
    private val softwareFirstSelector = MediaCodecSelector { mimeType, requiresSecure, requiresTunneling ->
        val infos = MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, requiresSecure, requiresTunneling)
        if (MimeTypes.isVideo(mimeType)) infos.sortedBy { !it.softwareOnly } else infos
    }

    const val SEEK_INCREMENT_MS = 10_000L
}
