package com.ei.ownplayer.feature.player.pip

import com.ei.ownplayer.feature.player.pip.PipPolicy.Box
import com.ei.ownplayer.feature.player.pip.PipPolicy.Ratio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PipPolicyTest {
    @Test fun `a normal video keeps its own shape`() {
        assertEquals(Ratio(1920, 1080), PipPolicy.aspect(1920, 1080))
        assertEquals(Ratio(1080, 1920), PipPolicy.aspect(1080, 1920))
    }

    @Test fun `an unknown size gives no shape`() {
        assertNull(PipPolicy.aspect(0, 0))
        assertNull(PipPolicy.aspect(1920, 0))
        assertNull(PipPolicy.aspect(-1, 1080))
    }

    @Test fun `a very wide video is squeezed to the widest shape the system accepts`() {
        assertEquals(Ratio(239, 100), PipPolicy.aspect(3840, 1080)) // 3.55:1
        assertEquals(Ratio(239, 100), PipPolicy.aspect(2400, 1000)) // 2.4:1, just over
    }

    @Test fun `a very tall video is squeezed to the tallest shape the system accepts`() {
        assertEquals(Ratio(100, 239), PipPolicy.aspect(1080, 3840))
        assertEquals(Ratio(100, 239), PipPolicy.aspect(1000, 2400))
    }

    @Test fun `the limits themselves are kept as they are`() {
        assertEquals(Ratio(2390, 1000), PipPolicy.aspect(2390, 1000))
        assertEquals(Ratio(1000, 2390), PipPolicy.aspect(1000, 2390))
    }

    @Test fun `a huge size does not overflow`() {
        assertEquals(Ratio(239, 100), PipPolicy.aspect(Int.MAX_VALUE, 1))
    }

    @Test fun `auto enter needs the setting and a playing video with nothing waiting`() {
        assertTrue(PipPolicy.autoEnter(enabled = true, playing = true, hasError = false, promptShowing = false, playAsAudio = false))
        assertFalse(PipPolicy.autoEnter(enabled = false, playing = true, hasError = false, promptShowing = false, playAsAudio = false))
        assertFalse(PipPolicy.autoEnter(enabled = true, playing = false, hasError = false, promptShowing = false, playAsAudio = false))
        assertFalse(PipPolicy.autoEnter(enabled = true, playing = true, hasError = true, promptShowing = false, playAsAudio = false))
        assertFalse(PipPolicy.autoEnter(enabled = true, playing = true, hasError = false, promptShowing = true, playAsAudio = false))
        assertFalse(PipPolicy.autoEnter(enabled = true, playing = true, hasError = false, promptShowing = false, playAsAudio = true))
    }

    @Test fun `a landscape video on a portrait screen is a centred band`() {
        // 1080x2400 screen, 16:9 video: 1080 x 608 (607.5 rounds up), centred.
        assertEquals(Box(0, 896, 1080, 1504), PipPolicy.sourceRect(1080, 2400, 1920, 1080, fitsScreen = true))
    }

    @Test fun `a portrait video on a landscape screen is a centred column`() {
        // 2400x1080 screen, 9:16 video: 608 x 1080 (607.5 rounds up), centred.
        assertEquals(Box(896, 0, 1504, 1080), PipPolicy.sourceRect(2400, 1080, 1080, 1920, fitsScreen = true))
    }

    @Test fun `a video of the screen's own shape fills it`() {
        assertEquals(Box(0, 0, 1920, 1080), PipPolicy.sourceRect(1920, 1080, 3840, 2160, fitsScreen = true))
    }

    @Test fun `a zoomed or cropped picture has no rectangle`() {
        assertNull(PipPolicy.sourceRect(1080, 2400, 1920, 1080, fitsScreen = false))
    }

    @Test fun `unknown sizes have no rectangle`() {
        assertNull(PipPolicy.sourceRect(0, 2400, 1920, 1080, fitsScreen = true))
        assertNull(PipPolicy.sourceRect(1080, 2400, 0, 0, fitsScreen = true))
    }
}
