package dev.blackout.player.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatroskaProbeTest {
    /** First 64 bytes of the real Bouma MKV: EBML header (35 bytes) then Segment with an 8-byte size of 2,723,692,159. */
    private val bouma = hex(
        "1a45dfa3a34286810142f7810142f2810442f381084282886d6174726f736b614287810442858102" +
            "1853806701000000a2583e7f114d9b74cf4dbb8c53ab8415",
    )

    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    @Test fun `reads the segment end of the real file`() = assertEquals(2_723_692_211L, MatroskaProbe.segmentEnd(bouma))

    @Test fun `the 2 GiB copy is truncated`() = assertTrue(MatroskaProbe.isTruncated(bouma, 2_147_479_552L))

    @Test fun `the complete copy is not truncated`() = assertFalse(MatroskaProbe.isTruncated(bouma, 2_723_692_211L))

    @Test fun `a larger file is not truncated`() = assertFalse(MatroskaProbe.isTruncated(bouma, 3_000_000_000L))

    @Test fun `unknown file size is never reported truncated`() {
        assertFalse(MatroskaProbe.isTruncated(bouma, 0L))
        assertFalse(MatroskaProbe.isTruncated(bouma, -1L))
    }

    @Test fun `mp4 and other containers are ignored`() {
        val mp4 = hex("0000001c667479706973736f6d0000020069736f6d69736f32617663316d703431")
        assertNull(MatroskaProbe.segmentEnd(mp4))
        assertFalse(MatroskaProbe.isTruncated(mp4, 10L))
    }

    @Test fun `unknown size segment cannot be checked`() {
        // Same header, Segment size written as the 8-byte "unknown" value 01 FF FF FF FF FF FF FF.
        val live = bouma.copyOf().also { b ->
            val at = 35 + 4 // after the EBML header and the Segment id
            b[at] = 0x01
            for (k in 1..7) b[at + k] = 0xFF.toByte()
        }
        assertNull(MatroskaProbe.segmentEnd(live))
        assertFalse(MatroskaProbe.isTruncated(live, 10L))
    }

    @Test fun `short or empty input does not crash`() {
        assertNull(MatroskaProbe.segmentEnd(ByteArray(0)))
        assertNull(MatroskaProbe.segmentEnd(bouma.copyOf(10)))
        assertNull(MatroskaProbe.segmentEnd(ByteArray(64)))
        assertFalse(MatroskaProbe.isTruncated(bouma.copyOf(20), 5L))
    }
}
