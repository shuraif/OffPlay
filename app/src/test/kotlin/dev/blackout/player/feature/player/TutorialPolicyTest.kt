package dev.blackout.player.feature.player

import dev.blackout.player.feature.player.gesture.TutorialPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialPolicyTest {
    private fun show(
        seen: Boolean = false,
        isPlaying: Boolean = true,
        hasError: Boolean = false,
        resumePromptOpen: Boolean = false,
        partialWarningOpen: Boolean = false,
        sheetOpen: Boolean = false,
        locked: Boolean = false,
    ) = TutorialPolicy.shouldShow(seen, isPlaying, hasError, resumePromptOpen, partialWarningOpen, sheetOpen, locked)

    @Test fun `shows the first time a video is playing`() = assertTrue(show())

    @Test fun `never again once seen`() = assertFalse(show(seen = true))

    @Test fun `waits until the video is actually playing`() = assertFalse(show(isPlaying = false))

    @Test fun `never covers an error`() = assertFalse(show(hasError = true))

    @Test fun `never covers the resume prompt or the partial-file warning`() {
        assertFalse(show(resumePromptOpen = true))
        assertFalse(show(partialWarningOpen = true))
    }

    @Test fun `never covers an open panel or the lock screen`() {
        assertFalse(show(sheetOpen = true))
        assertFalse(show(locked = true))
    }
}
