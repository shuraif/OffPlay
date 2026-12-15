package dev.blackout.player.playback

import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import dev.blackout.player.data.settings.DecoderMode

/** User-facing playback failures. Raw exception text is never shown (CLAUDE.md §8). */
sealed interface PlayerError {
    /**
     * The chosen video decoder ([used]) could not play the file; [codec] is a friendly name such as `AV1`, when known.
     * The other decoder can be offered with [other]. The choice is mandatory, so this never changes by itself.
     */
    data class DecoderFailed(val codec: String?, val used: DecoderMode) : PlayerError {
        val other: DecoderMode get() = if (used == DecoderMode.HARDWARE_FIRST) DecoderMode.SOFTWARE_PREFERRED else DecoderMode.HARDWARE_FIRST
    }
    data object UnsupportedFormat : PlayerError
    data object FileUnreadable : PlayerError
    data object Generic : PlayerError
}

object PlayerErrors {
    fun fromErrorCode(code: Int, mode: DecoderMode, videoMime: String?): PlayerError = when (code) {
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        -> PlayerError.DecoderFailed(codecLabel(videoMime), mode)

        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        -> PlayerError.UnsupportedFormat

        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        -> PlayerError.FileUnreadable

        else -> PlayerError.Generic
    }

    fun codecLabel(mime: String?): String? = when (mime) {
        MimeTypes.VIDEO_AV1 -> "AV1"
        MimeTypes.VIDEO_H265 -> "HEVC"
        MimeTypes.VIDEO_H264 -> "H.264"
        MimeTypes.VIDEO_VP9 -> "VP9"
        MimeTypes.VIDEO_VP8 -> "VP8"
        MimeTypes.VIDEO_MPEG2 -> "MPEG-2"
        MimeTypes.VIDEO_MP4V -> "MPEG-4"
        MimeTypes.VIDEO_H263 -> "H.263"
        MimeTypes.VIDEO_DOLBY_VISION -> "Dolby Vision"
        else -> null
    }
}
