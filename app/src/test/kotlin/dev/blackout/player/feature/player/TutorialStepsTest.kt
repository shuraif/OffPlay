package dev.blackout.player.feature.player

import dev.blackout.player.feature.player.gesture.TutorialEvent
import dev.blackout.player.feature.player.gesture.TutorialProgress
import dev.blackout.player.feature.player.gesture.TutorialStep
import dev.blackout.player.feature.player.gesture.TutorialSteps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialStepsTest {
    @Test
    fun `the unlock step is included only when unlocking is a long press`() {
        assertFalse(TutorialStep.UNLOCK_LONG_PRESS in TutorialSteps.start(unlockOnLongPress = false).steps)
        val withUnlock = TutorialSteps.start(unlockOnLongPress = true).steps
        assertEquals(TutorialStep.UNLOCK_LONG_PRESS, withUnlock.last())
        assertEquals(TutorialSteps.start(false).steps.size + 1, withUnlock.size)
    }

    @Test
    fun `it starts on brightness at step one`() {
        val p = TutorialSteps.start(false)
        assertEquals(TutorialStep.BRIGHTNESS, p.current)
        assertEquals(1, p.number)
        assertFalse(p.finished)
    }

    @Test
    fun `only the gesture for the current step moves on`() {
        val p = TutorialSteps.start(false)
        assertEquals(p, TutorialSteps.onEvent(p, TutorialEvent.VOLUME))
        assertEquals(p, TutorialSteps.onEvent(p, TutorialEvent.PINCH))
        val next = TutorialSteps.onEvent(p, TutorialEvent.BRIGHTNESS)
        assertEquals(TutorialStep.VOLUME, next.current)
        assertEquals(2, next.number)
    }

    @Test
    fun `doing every gesture in order finishes the tutorial`() {
        var p = TutorialSteps.start(false)
        val events = listOf(
            TutorialEvent.BRIGHTNESS, TutorialEvent.VOLUME, TutorialEvent.SCRUB, TutorialEvent.DOUBLE_TAP_SIDE,
            TutorialEvent.DOUBLE_TAP_CENTER, TutorialEvent.TAP, TutorialEvent.PINCH, TutorialEvent.ASPECT_LONG_PRESS,
        )
        events.forEach { p = TutorialSteps.onEvent(p, it) }
        assertTrue(p.finished)
        assertNull(p.current)
    }

    @Test
    fun `next passes a step without doing it`() {
        val p = TutorialSteps.next(TutorialSteps.start(false))
        assertEquals(TutorialStep.VOLUME, p.current)
    }

    @Test
    fun `next on the last step finishes and further next does nothing`() {
        var p = TutorialSteps.start(false)
        repeat(p.steps.size) { p = TutorialSteps.next(p) }
        assertTrue(p.finished)
        assertEquals(p, TutorialSteps.next(p))
    }

    @Test
    fun `skip ends the whole tutorial from any step`() {
        val p = TutorialSteps.skipAll(TutorialSteps.next(TutorialSteps.start(true)))
        assertTrue(p.finished)
        assertNull(p.current)
    }

    @Test
    fun `no event completes the unlock step, only next does`() {
        TutorialEvent.entries.forEach { assertFalse(TutorialSteps.completes(TutorialStep.UNLOCK_LONG_PRESS, it)) }
        val atUnlock = TutorialProgress(listOf(TutorialStep.UNLOCK_LONG_PRESS))
        assertEquals(atUnlock, TutorialSteps.onEvent(atUnlock, TutorialEvent.ASPECT_LONG_PRESS))
        assertTrue(TutorialSteps.next(atUnlock).finished)
    }

    @Test
    fun `events after the end are ignored`() {
        val done = TutorialSteps.skipAll(TutorialSteps.start(false))
        assertEquals(done, TutorialSteps.onEvent(done, TutorialEvent.BRIGHTNESS))
    }

    @Test
    fun `every step except unlock has exactly one completing event`() {
        TutorialStep.entries.filter { it != TutorialStep.UNLOCK_LONG_PRESS }.forEach { step ->
            assertEquals(step.name, 1, TutorialEvent.entries.count { TutorialSteps.completes(step, it) })
        }
    }
}
