package dev.blackout.player.domain

import dev.blackout.player.domain.model.ResolutionTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResolutionTagTest {
    private fun tag(w: Int, h: Int) = ResolutionTag.from(w, h)

    @Test fun `standard landscape sizes`() {
        assertEquals(ResolutionTag.P480, tag(854, 480))
        assertEquals(ResolutionTag.P720, tag(1280, 720))
        assertEquals(ResolutionTag.P1080, tag(1920, 1080))
        assertEquals(ResolutionTag.P1440, tag(2560, 1440))
        assertEquals(ResolutionTag.K4, tag(3840, 2160))
        assertEquals(ResolutionTag.K8, tag(7680, 4320))
    }

    @Test fun `portrait uses the short side`() {
        assertEquals(ResolutionTag.P1080, tag(1080, 1920))
        assertEquals(ResolutionTag.K4, tag(2160, 3840))
    }

    @Test fun `cinemascope crops keep their nominal class`() {
        assertEquals(ResolutionTag.P1080, tag(1920, 800))
        assertEquals(ResolutionTag.K4, tag(3840, 1600))
    }

    @Test fun `tiny or invalid dimensions give no tag`() {
        assertNull(tag(0, 0))
        assertNull(tag(-1, 1080))
        assertNull(tag(160, 120))
    }

    @Test fun `labels never mention HDR`() {
        ResolutionTag.entries.forEach { assert(!it.label.contains("HDR", ignoreCase = true)) }
    }
}
