package dev.blackout.player.playback

import dev.blackout.player.data.settings.BackgroundPlay
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundPolicyTest {
    @Test fun `off pauses whether the screen is off or the user switched apps`() {
        assertFalse(BackgroundPolicy.keepPlaying(BackgroundPlay.OFF, playAsAudio = false, screenOff = false))
        assertFalse(BackgroundPolicy.keepPlaying(BackgroundPlay.OFF, playAsAudio = false, screenOff = true))
    }

    @Test fun `audio only keeps playing in both cases`() {
        assertTrue(BackgroundPolicy.keepPlaying(BackgroundPlay.AUDIO_ONLY, playAsAudio = false, screenOff = false))
        assertTrue(BackgroundPolicy.keepPlaying(BackgroundPlay.AUDIO_ONLY, playAsAudio = false, screenOff = true))
    }

    @Test fun `audio when screen off keeps playing only when the screen turned off`() {
        assertTrue(BackgroundPolicy.keepPlaying(BackgroundPlay.AUDIO_WHEN_SCREEN_OFF, playAsAudio = false, screenOff = true))
        assertFalse(BackgroundPolicy.keepPlaying(BackgroundPlay.AUDIO_WHEN_SCREEN_OFF, playAsAudio = false, screenOff = false))
    }

    @Test fun `play as audio always keeps playing, even with the setting off`() {
        BackgroundPlay.entries.forEach { setting ->
            assertTrue(BackgroundPolicy.keepPlaying(setting, playAsAudio = true, screenOff = false))
            assertTrue(BackgroundPolicy.keepPlaying(setting, playAsAudio = true, screenOff = true))
        }
    }
}
