package dev.blackout.player.feature.player.gesture

/**
 * When the one-time gesture tutorial may appear over the player: never again once seen, and only once a video is really
 * playing, so it never covers an error, the resume prompt, the partial-file warning, a sheet, or the lock screen.
 * Pure, so it is unit-tested without Compose.
 */
object TutorialPolicy {
    fun shouldShow(
        seen: Boolean,
        isPlaying: Boolean,
        hasError: Boolean,
        resumePromptOpen: Boolean,
        partialWarningOpen: Boolean,
        sheetOpen: Boolean,
        locked: Boolean,
    ): Boolean = !seen && isPlaying && !hasError && !resumePromptOpen && !partialWarningOpen && !sheetOpen && !locked
}
