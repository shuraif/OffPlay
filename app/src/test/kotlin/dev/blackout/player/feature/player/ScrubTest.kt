package dev.blackout.player.feature.player

import dev.blackout.player.core.common.TimeFormat
import dev.blackout.player.feature.player.gesture.GestureConfig
import dev.blackout.player.feature.player.gesture.GestureEffect
import dev.blackout.player.feature.player.gesture.GestureEvent
import dev.blackout.player.feature.player.gesture.GestureReducer
import dev.blackout.player.feature.player.gesture.GestureState
import dev.blackout.player.feature.player.gesture.Point
import dev.blackout.player.feature.player.gesture.ScrubMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrubMathTest {
    @Test fun `span is half the duration clamped to 30 to 180 seconds`() {
        assertEquals(30_000L, ScrubMath.spanMs(20_000))        // 10 s -> floor 30 s
        assertEquals(30_000L, ScrubMath.spanMs(60_000))        // exactly 30 s
        assertEquals(150_000L, ScrubMath.spanMs(300_000))      // 5 min -> 150 s
        assertEquals(180_000L, ScrubMath.spanMs(3_182_964))    // 53 min -> ceiling 180 s
        assertEquals(30_000L, ScrubMath.spanMs(0))
    }

    @Test fun `full width drag moves by exactly the span`() {
        assertEquals(180_000L, ScrubMath.deltaMs(2000f, 2000f, 3_600_000))
        assertEquals(-180_000L, ScrubMath.deltaMs(-2000f, 2000f, 3_600_000))
        assertEquals(90_000L, ScrubMath.deltaMs(1000f, 2000f, 3_600_000))
        assertEquals(0L, ScrubMath.deltaMs(0f, 2000f, 3_600_000))
    }

    @Test fun `zero width is safe`() = assertEquals(0L, ScrubMath.deltaMs(500f, 0f, 3_600_000))

    @Test fun `target is clamped to the video`() {
        assertEquals(0L, ScrubMath.targetMs(10_000, -2000f, 2000f, 3_600_000))
        assertEquals(3_600_000L, ScrubMath.targetMs(3_590_000, 2000f, 2000f, 3_600_000))
        assertEquals(20_000L, ScrubMath.targetMs(5_000, 2000f, 2000f, 20_000))
        assertEquals(190_000L, ScrubMath.targetMs(100_000, 1000f, 2000f, 3_600_000))
    }
}

class SeekGestureTest {
    private val config = GestureConfig(widthPx = 2000f, heightPx = 1000f, touchSlopPx = 20f)
    private val duration = 3_600_000L

    private fun step(state: GestureState, event: GestureEvent) = GestureReducer.reduce(state, event, config)
    private fun down(x: Float, y: Float = 500f, position: Long = 600_000L, dur: Long = duration) =
        GestureEvent.Down(Point(x, y), inDeadZone = false, brightness = 0.5f, volume = 0.5f, positionMs = position, durationMs = dur)

    private fun pending(x: Float = 400f, position: Long = 600_000L, dur: Long = duration) =
        step(GestureState.Idle, down(x, position = position, dur = dur)).state

    @Test fun `horizontal drag with a known duration starts a scrub`() {
        val t = step(pending(), GestureEvent.Move(Point(1400f, 510f)))
        assertTrue(t.state is GestureState.Seek)
        // dx = 1000 of 2000 width -> half of the 180 s span = +90 s.
        assertEquals(GestureEffect.SeekChanged(690_000L, 90_000L), t.effect)
    }

    @Test fun `dragging left rewinds`() {
        val t = step(pending(x = 1500f), GestureEvent.Move(Point(500f, 500f)))
        assertEquals(GestureEffect.SeekChanged(510_000L, -90_000L), t.effect)
    }

    @Test fun `target follows the finger across several moves`() {
        var s = step(pending(), GestureEvent.Move(Point(900f, 500f))).state
        val t = step(s, GestureEvent.Move(Point(1400f, 500f)))
        assertEquals(GestureEffect.SeekChanged(690_000L, 90_000L), t.effect)
        assertEquals(690_000L, (t.state as GestureState.Seek).targetMs)
        s = t.state
        val back = step(s, GestureEvent.Move(Point(900f, 500f)))
        assertEquals(GestureEffect.SeekChanged(600_000L + 45_000L, 45_000L), back.effect)
    }

    @Test fun `release commits the last target`() {
        val s = step(pending(), GestureEvent.Move(Point(1400f, 500f))).state
        val t = step(s, GestureEvent.AllUp)
        assertEquals(GestureState.Idle, t.state)
        assertEquals(GestureEffect.SeekCommit(690_000L), t.effect)
    }

    @Test fun `release where the scrub started does not seek`() {
        var s = step(pending(), GestureEvent.Move(Point(1400f, 500f))).state
        s = step(s, GestureEvent.Move(Point(400f, 500f))).state // back to the start x
        assertEquals(GestureEffect.SeekCancelled, step(s, GestureEvent.AllUp).effect)
    }

    @Test fun `target clamps at both ends`() {
        val nearEnd = step(pending(x = 100f, position = 3_590_000L), GestureEvent.Move(Point(1900f, 500f)))
        assertEquals(GestureEffect.SeekChanged(duration, 10_000L), nearEnd.effect)
        val nearStart = step(pending(x = 1900f, position = 5_000L), GestureEvent.Move(Point(100f, 500f)))
        assertEquals(GestureEffect.SeekChanged(0L, -5_000L), nearStart.effect)
    }

    @Test fun `second finger cancels the scrub without seeking`() {
        val s = step(pending(), GestureEvent.Move(Point(1400f, 500f))).state
        val t = step(s, GestureEvent.SecondPointerDown)
        assertEquals(GestureState.Zoom, t.state)
        assertEquals(listOf(GestureEffect.SeekCancelled, GestureEffect.ZoomStarted), t.effects)
        assertEquals(GestureEffect.ZoomEnded, step(t.state, GestureEvent.AllUp).effect) // no commit afterwards
    }

    @Test fun `axis stays locked once scrubbing even if the finger goes vertical`() {
        var s = step(pending(), GestureEvent.Move(Point(1400f, 500f))).state
        s = step(s, GestureEvent.Move(Point(1400f, 50f))).state
        assertTrue(s is GestureState.Seek)
        assertEquals(GestureEffect.SeekChanged(690_000L, 90_000L), step(s, GestureEvent.Move(Point(1400f, 900f))).effect)
    }

    @Test fun `unknown duration locks horizontal but never scrubs`() {
        val t = step(pending(dur = 0L), GestureEvent.Move(Point(1400f, 500f)))
        assertEquals(GestureState.Horizontal, t.state)
        assertNull(t.effect)
        assertNull(step(t.state, GestureEvent.AllUp).effect)
    }

    @Test fun `a vertical drag still wins over scrubbing`() {
        assertTrue(step(pending(), GestureEvent.Move(Point(410f, 300f))).state is GestureState.Brightness)
    }
}

class SignedDeltaTest {
    @Test fun `formats forward and backward`() {
        assertEquals("+00:32", TimeFormat.signedDelta(32_000))
        assertEquals("−01:10", TimeFormat.signedDelta(-70_000))
        assertEquals("+00:00", TimeFormat.signedDelta(0))
        assertEquals("+1:02:03", TimeFormat.signedDelta(3_723_000))
        assertEquals("−1:00:00", TimeFormat.signedDelta(-3_600_000))
    }
}

class SeekThrottleTest {
    @Test fun `first seek is always allowed`() =
        assertTrue(dev.blackout.player.feature.player.gesture.SeekThrottle(100).shouldSeek(0))

    @Test fun `seeks closer than the interval are dropped`() {
        val t = dev.blackout.player.feature.player.gesture.SeekThrottle(100)
        assertTrue(t.shouldSeek(1_000))
        assertEquals(false, t.shouldSeek(1_050))
        assertEquals(false, t.shouldSeek(1_099))
        assertTrue(t.shouldSeek(1_100))
        assertEquals(false, t.shouldSeek(1_150))
    }

    @Test fun `reset allows the next seek immediately`() {
        val t = dev.blackout.player.feature.player.gesture.SeekThrottle(100)
        t.shouldSeek(1_000)
        t.reset()
        assertTrue(t.shouldSeek(1_010))
    }
}
