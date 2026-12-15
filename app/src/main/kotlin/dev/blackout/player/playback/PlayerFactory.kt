package dev.blackout.player.playback

import android.content.Context
import android.os.Handler
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegVideoRenderer
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import dev.blackout.player.data.settings.DecoderMode

/** Builds the single ExoPlayer used by `PlaybackService` (CLAUDE.md §5.4). */
object PlayerFactory {

    /**
     * The decoder choice is mandatory for video, not a preference. **Hardware** plays video only with the phone's own
     * decoders; **Software** plays it only with FFmpeg. A file the chosen decoder cannot play fails with a message and the
     * user can switch to the other one, so nothing changes silently. Audio is the same in both modes: the phone's decoder
     * first, FFmpeg for formats it lacks (E-AC-3, AC-3, DTS, TrueHD), so the sound is never lost.
     */
    fun build(context: Context, mode: DecoderMode, preferredAudioLang: String? = null): ExoPlayer {
        val renderersFactory = SingleVideoDecoderRenderersFactory(context, mode)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true) // only moves between the phone's own decoders for one stream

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

    const val SEEK_INCREMENT_MS = 10_000L
}

/**
 * Media3 chooses a renderer per stream by how well each one rates the format, so a filter on the decoder list cannot stop
 * a clip that the hardware decoder rates "exceeds capabilities" from going to FFmpeg. Removing the other video renderer
 * makes the choice binding: Hardware keeps only the MediaCodec video renderer, Software only the FFmpeg one. Audio
 * renderers are untouched.
 */
private class SingleVideoDecoderRenderersFactory(
    context: Context,
    private val mode: DecoderMode,
) : NextRenderersFactory(context) {
    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        super.buildVideoRenderers(
            context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback,
            eventHandler, eventListener, allowedVideoJoiningTimeMs, out,
        )
        when (mode) {
            DecoderMode.HARDWARE_FIRST -> out.removeAll { it is FfmpegVideoRenderer }
            DecoderMode.SOFTWARE_PREFERRED -> out.removeAll { it is MediaCodecVideoRenderer }
        }
    }
}
