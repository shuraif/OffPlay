package dev.blackout.player.feature.player.gesture

/**
 * One gesture to teach. Each step is completed by doing the gesture for real (reported as a [TutorialEvent]), or passed
 * with Next. [UNLOCK_LONG_PRESS] cannot be done without locking the screen, so it is shown and passed with Next only.
 */
enum class TutorialStep { BRIGHTNESS, VOLUME, SCRUB, DOUBLE_TAP_SIDE, DOUBLE_TAP_CENTER, TAP, PINCH, ASPECT_LONG_PRESS, UNLOCK_LONG_PRESS }

/** A gesture the user actually performed, reported by the player while the tutorial runs. */
enum class TutorialEvent { BRIGHTNESS, VOLUME, SCRUB, DOUBLE_TAP_SIDE, DOUBLE_TAP_CENTER, TAP, PINCH, ASPECT_LONG_PRESS }

/** Where the tutorial is: the step on screen, and how many there are. Finished once [index] passes the last step. */
data class TutorialProgress(val steps: List<TutorialStep>, val index: Int = 0) {
    val current: TutorialStep? get() = steps.getOrNull(index)
    val finished: Boolean get() = index >= steps.size
    /** "2 of 8" counts from 1. */
    val number: Int get() = index + 1
}

/**
 * The step-by-step tutorial as a pure state machine, unit-tested without Compose (CLAUDE.md §8). The unlock step is
 * included only when unlocking is a long press, since that is not the default and teaching it would be wrong otherwise.
 */
object TutorialSteps {
    fun start(unlockOnLongPress: Boolean): TutorialProgress = TutorialProgress(
        TutorialStep.entries.filter { it != TutorialStep.UNLOCK_LONG_PRESS || unlockOnLongPress },
    )

    /** The gesture for the current step moves on; any other gesture is ignored, so practising does not skip ahead. */
    fun onEvent(progress: TutorialProgress, event: TutorialEvent): TutorialProgress {
        val step = progress.current ?: return progress
        return if (completes(step, event)) progress.copy(index = progress.index + 1) else progress
    }

    /** Next: pass the current step without doing it. */
    fun next(progress: TutorialProgress): TutorialProgress =
        if (progress.finished) progress else progress.copy(index = progress.index + 1)

    /** Skip tutorial: end it now. */
    fun skipAll(progress: TutorialProgress): TutorialProgress = progress.copy(index = progress.steps.size)

    fun completes(step: TutorialStep, event: TutorialEvent): Boolean = when (step) {
        TutorialStep.BRIGHTNESS -> event == TutorialEvent.BRIGHTNESS
        TutorialStep.VOLUME -> event == TutorialEvent.VOLUME
        TutorialStep.SCRUB -> event == TutorialEvent.SCRUB
        TutorialStep.DOUBLE_TAP_SIDE -> event == TutorialEvent.DOUBLE_TAP_SIDE
        TutorialStep.DOUBLE_TAP_CENTER -> event == TutorialEvent.DOUBLE_TAP_CENTER
        TutorialStep.TAP -> event == TutorialEvent.TAP
        TutorialStep.PINCH -> event == TutorialEvent.PINCH
        TutorialStep.ASPECT_LONG_PRESS -> event == TutorialEvent.ASPECT_LONG_PRESS
        TutorialStep.UNLOCK_LONG_PRESS -> false // shown only; passed with Next
    }
}
