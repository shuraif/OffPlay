package dev.blackout.player.playback

import dev.blackout.player.playback.subtitle.SubtitleCharset
import dev.blackout.player.playback.subtitle.SubtitleFormat
import dev.blackout.player.playback.subtitle.SubtitleShifter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleFormatTest {
    @Test fun `detects format by extension case insensitively`() {
        assertEquals(SubtitleFormat.SRT, SubtitleFormat.fromFileName("Movie.EN.srt"))
        assertEquals(SubtitleFormat.VTT, SubtitleFormat.fromFileName("a.vtt"))
        assertEquals(SubtitleFormat.ASS, SubtitleFormat.fromFileName("a.ass"))
        assertEquals(SubtitleFormat.ASS, SubtitleFormat.fromFileName("a.SSA"))
        assertEquals(null, SubtitleFormat.fromFileName("a.txt"))
        assertEquals(null, SubtitleFormat.fromFileName(null))
        assertEquals(null, SubtitleFormat.fromFileName("srt"))
    }

    @Test fun `mime types match the spec`() {
        assertEquals("application/x-subrip", SubtitleFormat.SRT.mimeType)
        assertEquals("text/vtt", SubtitleFormat.VTT.mimeType)
        assertEquals("text/x-ssa", SubtitleFormat.ASS.mimeType)
    }
}

class SubtitleCharsetTest {
    @Test fun `utf8 bom is stripped`() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "héllo".toByteArray(Charsets.UTF_8)
        assertEquals("héllo", SubtitleCharset.decode(bytes))
    }

    @Test fun `utf16 le and be boms`() {
        val le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "hi ☃".toByteArray(Charsets.UTF_16LE)
        val be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + "hi ☃".toByteArray(Charsets.UTF_16BE)
        assertEquals("hi ☃", SubtitleCharset.decode(le))
        assertEquals("hi ☃", SubtitleCharset.decode(be))
    }

    @Test fun `valid utf8 without bom`() = assertEquals("naïve café", SubtitleCharset.decode("naïve café".toByteArray(Charsets.UTF_8)))

    @Test fun `falls back to windows 1252`() {
        // 0xE9 = é in Windows-1252 but an invalid UTF-8 start byte here.
        assertEquals("café", SubtitleCharset.decode(byteArrayOf('c'.code.toByte(), 'a'.code.toByte(), 'f'.code.toByte(), 0xE9.toByte())))
    }

    @Test fun `empty input`() = assertEquals("", SubtitleCharset.decode(ByteArray(0)))
}

class SubtitleShifterTest {
    private val srt = """
        1
        00:00:01,000 --> 00:00:03,500
        Hello

        2
        00:01:00,250 --> 00:01:02,000
        World
        two lines
    """.trimIndent()

    @Test fun `zero offset leaves the text untouched`() = assertEquals(srt, SubtitleShifter.shift(srt, SubtitleFormat.SRT, 0))

    @Test fun `srt shifts later by exactly the offset`() {
        val out = SubtitleShifter.shift(srt, SubtitleFormat.SRT, 300)
        assertTrue(out, "00:00:01,300 --> 00:00:03,800" in out)
        assertTrue(out, "00:01:00,550 --> 00:01:02,300" in out)
        assertTrue("World\ntwo lines" in out)
        assertTrue("\n1\n" in "\n$out" || out.startsWith("1\n"))
    }

    @Test fun `srt shifts earlier and carries across seconds`() {
        val out = SubtitleShifter.shift(srt, SubtitleFormat.SRT, -750)
        assertTrue(out, "00:00:00,250 --> 00:00:02,750" in out)
        assertTrue(out, "00:00:59,500 --> 00:01:01,250" in out)
    }

    @Test fun `cues ending before zero are dropped and early starts clamp`() {
        val out = SubtitleShifter.shift(srt, SubtitleFormat.SRT, -3_000)
        assertTrue(out, "00:00:00,000 --> 00:00:00,500" in out) // started before 0 -> clamped, still ends after 0
        val dropped = SubtitleShifter.shift(srt, SubtitleFormat.SRT, -3_500)
        assertFalse(dropped, "Hello" in dropped)
        assertTrue("World" in dropped)
    }

    @Test fun `crlf line endings are accepted`() {
        val out = SubtitleShifter.shift(srt.replace("\n", "\r\n"), SubtitleFormat.SRT, 1_000)
        assertTrue(out, "00:00:02,000 --> 00:00:04,500" in out)
    }

    @Test fun `shifting by plus then minus restores the timings`() {
        val round = SubtitleShifter.shift(SubtitleShifter.shift(srt, SubtitleFormat.SRT, 4_321), SubtitleFormat.SRT, -4_321)
        assertTrue(round, "00:00:01,000 --> 00:00:03,500" in round)
        assertTrue(round, "00:01:00,250 --> 00:01:02,000" in round)
    }

    @Test fun `vtt keeps the header and cue settings and handles hour less times`() {
        val vtt = "WEBVTT\n\nNOTE a comment\n\n00:01.000 --> 00:02.500 align:start\nHi\n\n01:00:00.000 --> 01:00:01.000\nLater"
        val out = SubtitleShifter.shift(vtt, SubtitleFormat.VTT, 500)
        assertTrue(out, out.startsWith("WEBVTT"))
        assertTrue(out, "NOTE a comment" in out)
        assertTrue(out, "00:00:01.500 --> 00:00:03.000 align:start" in out)
        assertTrue(out, "01:00:00.500 --> 01:00:01.500" in out)
    }

    @Test fun `ass shifts dialogue lines by centiseconds and leaves other lines`() {
        val ass = """
            [Script Info]
            Title: x

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:03.50,Default,,0,0,0,,Hello, {\i1}world{\i0}
            Comment: 0,0:00:01.00,0:00:03.50,Default,,0,0,0,,note
        """.trimIndent()
        val out = SubtitleShifter.shift(ass, SubtitleFormat.ASS, 1_250)
        assertTrue(out, "Dialogue: 0,0:00:02.25,0:00:04.75,Default,,0,0,0,,Hello, {\\i1}world{\\i0}" in out)
        assertTrue("[Script Info]" in out)
        assertTrue("Comment: 0,0:00:01.00,0:00:03.50" in out) // comments are not cues
    }

    @Test fun `ass cue ending before zero is dropped`() {
        val ass = "[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\nDialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,Gone"
        assertFalse("Gone" in SubtitleShifter.shift(ass, SubtitleFormat.ASS, -5_000))
    }

    @Test fun `garbage input does not crash`() {
        SubtitleShifter.shift("not a subtitle at all\n-->\n", SubtitleFormat.SRT, 100)
        SubtitleShifter.shift("", SubtitleFormat.VTT, 100)
        SubtitleShifter.shift("Dialogue: bad", SubtitleFormat.ASS, 100)
    }
}

class TrackLabelsTest {
    @Test fun `audio label has language codec channels bitrate`() =
        assertEquals("English · E-AC-3 · 5.1 · 640 kbps", TrackLabels.audio("en", "audio/eac3", 6, 640_000, java.util.Locale.ENGLISH))

    @Test fun `missing parts are skipped`() {
        assertEquals("Unknown · AAC · Stereo", TrackLabels.audio(null, "audio/mp4a-latm", 2, 0, java.util.Locale.ENGLISH))
        assertEquals("Unknown · AAC · Stereo", TrackLabels.audio("und", "audio/mp4a-latm", 2, -1, java.util.Locale.ENGLISH))
    }

    @Test fun `channel names`() {
        assertEquals("Mono", TrackLabels.channels(1))
        assertEquals("7.1", TrackLabels.channels(8))
        assertEquals("3ch", TrackLabels.channels(3))
        assertEquals(null, TrackLabels.channels(0))
    }

    @Test fun `codec names`() {
        assertEquals("DTS", TrackLabels.codecName("audio/vnd.dts"))
        assertEquals("TrueHD", TrackLabels.codecName("audio/true-hd"))
        assertEquals("PGS", TrackLabels.codecName("application/pgs"))
        assertEquals(null, TrackLabels.codecName("audio/x-unknown"))
    }

    @Test fun `subtitle label`() {
        assertEquals("English · SRT", TrackLabels.subtitle("en", null, "application/x-subrip", java.util.Locale.ENGLISH))
        assertEquals("Forced · ASS", TrackLabels.subtitle(null, "Forced", "text/x-ssa", java.util.Locale.ENGLISH))
    }

    @Test fun `track ids count earlier tracks of the same language`() {
        val langs = listOf("en", "fr", "en", null, "EN")
        assertEquals("en#0", TrackIds.of(langs, 0))
        assertEquals("fr#0", TrackIds.of(langs, 1))
        assertEquals("en#1", TrackIds.of(langs, 2))
        assertEquals("und#0", TrackIds.of(langs, 3))
        assertEquals("en#2", TrackIds.of(langs, 4))
    }

    @Test fun `track ids resolve back to the index`() {
        val langs = listOf("en", "fr", "en")
        assertEquals(2, TrackIds.find(langs, "en#1"))
        assertEquals(1, TrackIds.find(langs, "fr#0"))
        assertEquals(null, TrackIds.find(langs, "de#0"))
        assertEquals(null, TrackIds.find(langs, "en#5"))
        assertEquals(null, TrackIds.find(langs, "garbage"))
        assertEquals(null, TrackIds.find(langs, TrackIds.OFF))
    }
}
