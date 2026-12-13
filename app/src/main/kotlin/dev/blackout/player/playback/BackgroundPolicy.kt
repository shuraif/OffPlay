package dev.blackout.player.playback

import dev.blackout.player.data.settings.BackgroundPlay

/** Whether sound keeps playing when the player leaves the screen (CLAUDE.md §5.3.5). Pure so it can be unit-tested. */
object BackgroundPolicy {
    /**
     * @param playAsAudio the user picked "Play as audio", which always keeps the sound.
     * @param screenOff the screen turned off, as opposed to the user switching to another app.
     */
    fun keepPlaying(setting: BackgroundPlay, playAsAudio: Boolean, screenOff: Boolean): Boolean =
        playAsAudio || when (setting) {
            BackgroundPlay.OFF -> false
            BackgroundPlay.AUDIO_ONLY -> true
            BackgroundPlay.AUDIO_WHEN_SCREEN_OFF -> screenOff
        }
}
