package dev.blackout.player.playback

import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import dev.blackout.player.playback.PlayerError
import dev.blackout.player.playback.PlayerErrors
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerErrorsTest {
    private fun map(code: Int, hw: Boolean = true, mime: String? = null) = PlayerErrors.fromErrorCode(code, hw, mime)

    @Test fun `decoder failures in hardware mode offer software`() {
        listOf(
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        ).forEach {
            assertEquals(PlayerError.DecoderFailed(null, canTrySoftware = true), map(it))
        }
    }

    @Test fun `decoder failures in software mode do not offer software again`() =
        assertEquals(
            PlayerError.DecoderFailed("AV1", canTrySoftware = false),
            map(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, hw = false, mime = MimeTypes.VIDEO_AV1),
        )

    @Test fun `codec label is named`() {
        assertEquals("AV1", PlayerErrors.codecLabel(MimeTypes.VIDEO_AV1))
        assertEquals("HEVC", PlayerErrors.codecLabel(MimeTypes.VIDEO_H265))
        assertEquals(null, PlayerErrors.codecLabel("video/x-unknown"))
        assertEquals(null, PlayerErrors.codecLabel(null))
    }

    @Test fun `container problems are unsupported format`() {
        assertEquals(PlayerError.UnsupportedFormat, map(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED))
        assertEquals(PlayerError.UnsupportedFormat, map(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED))
    }

    @Test fun `io problems are unreadable`() {
        assertEquals(PlayerError.FileUnreadable, map(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND))
        assertEquals(PlayerError.FileUnreadable, map(PlaybackException.ERROR_CODE_IO_NO_PERMISSION))
    }

    @Test fun `unknown codes are generic`() = assertEquals(PlayerError.Generic, map(PlaybackException.ERROR_CODE_UNSPECIFIED))
}
