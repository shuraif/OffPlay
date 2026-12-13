package dev.blackout.player.feature.player

import dev.blackout.player.feature.player.gesture.GestureConfig
import dev.blackout.player.feature.player.gesture.GestureEffect
import dev.blackout.player.feature.player.gesture.GestureEvent
import dev.blackout.player.feature.player.gesture.GestureReducer
import dev.blackout.player.feature.player.gesture.GestureState
import dev.blackout.player.feature.player.gesture.Point
import dev.blackout.player.playback.VolumeMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureReducerTest {
    // 2000 x 1000 landscape view, slop 20 px.
    private val config = GestureConfig(widthPx = 2000f, heightPx = 1000f, touchSlopPx = 20f)

    private fun down(x: Float, y: Float, deadZone: Boolean = false, brightness: Float = 0.5f, volume: Float = 0.4f) =
        GestureEvent.Down(Point(x, y), deadZone, brightness, volume)

    private fun step(state: GestureState, event: GestureEvent) = GestureReducer.reduce(state, event, config)

    private fun pendingAt(x: Float, y: Float = 500f) = step(GestureState.Idle, down(x, y)).state

    // ---- lifecycle ----

    @Test fun `down from idle becomes pending`() =
        assertTrue(step(GestureState.Idle, down(500f, 500f)).state is GestureState.Pending)

    @Test fun `down in a dead zone is cancelled and never reacts`() {
        var s = step(GestureState.Idle, down(500f, 5f, deadZone = true)).state
        assertEquals(GestureState.Cancelled, s)
        s = step(s, GestureEvent.Move(Point(500f, 400f))).state
        assertEquals(GestureState.Cancelled, s)
        assertNull(step(s, GestureEvent.Move(Point(500f, 100f))).effect)
        assertNull(step(s, GestureEvent.AllUp).effect)
    }

    @Test fun `lifting before the slop is a tap`() {
        val t = step(pendingAt(1000f), GestureEvent.AllUp)
        assertEquals(GestureState.Idle, t.state)
        assertEquals(GestureEffect.Tap(Point(1000f, 500f)), t.effect)
    }

    @Test fun `movement inside the slop stays pending and then still taps`() {
        var s = pendingAt(1000f)
        s = step(s, GestureEvent.Move(Point(1008f, 495f))).state
        assertTrue(s is GestureState.Pending)
        // The tap is reported where the finger went down, not where it drifted to.
        assertEquals(GestureEffect.Tap(Point(1000f, 500f)), step(s, GestureEvent.AllUp).effect)
    }

    // ---- axis lock ----

    @Test fun `left vertical drag locks brightness`() {
        val t = step(pendingAt(400f), GestureEvent.Move(Point(400f, 300f)))
        assertTrue(t.state is GestureState.Brightness)
        assertTrue(t.effect is GestureEffect.BrightnessChanged)
    }

    @Test fun `right vertical drag locks volume`() {
        val t = step(pendingAt(1600f), GestureEvent.Move(Point(1600f, 300f)))
        assertTrue(t.state is GestureState.Volume)
        assertTrue(t.effect is GestureEffect.VolumeChanged)
    }

    @Test fun `exactly at the half line goes to volume`() {
        assertTrue(step(pendingAt(1000f), GestureEvent.Move(Point(1000f, 300f))).state is GestureState.Volume)
        assertTrue(step(pendingAt(999f), GestureEvent.Move(Point(999f, 300f))).state is GestureState.Brightness)
    }

    @Test fun `horizontal drag locks horizontal and changes nothing`() {
        val t = step(pendingAt(400f), GestureEvent.Move(Point(600f, 510f)))
        assertEquals(GestureState.Horizontal, t.state)
        assertNull(t.effect)
    }

    @Test fun `diagonal drag within 1_2 ratio goes vertical`() {
        // dx = 100, dy = 90: 100 > 90 * 1.2 (108) is false -> vertical.
        assertTrue(step(pendingAt(400f), GestureEvent.Move(Point(500f, 410f))).state is GestureState.Brightness)
    }

    @Test fun `diagonal drag beyond 1_2 ratio goes horizontal`() {
        // dx = 120, dy = 90: 120 > 108 -> horizontal.
        assertEquals(GestureState.Horizontal, step(pendingAt(400f), GestureEvent.Move(Point(520f, 410f))).state)
    }

    @Test fun `axis never changes once locked`() {
        var s = step(pendingAt(400f), GestureEvent.Move(Point(400f, 300f))).state
        s = step(s, GestureEvent.Move(Point(1700f, 305f))).state // wild horizontal swing, and into the right half
        assertTrue(s is GestureState.Brightness)
        var h = step(pendingAt(400f), GestureEvent.Move(Point(700f, 500f))).state
        h = step(h, GestureEvent.Move(Point(700f, 50f))).state
        assertEquals(GestureState.Horizontal, h)
    }

    // ---- level math ----

    @Test fun `full height drag changes the level by 100 percent`() {
        val s = pendingAt(400f, y = 900f)
        val up = step(s, GestureEvent.Move(Point(400f, 800f))).state // locks, start level 0.5
        val t = step(up, GestureEvent.Move(Point(400f, -100f)))
        assertEquals(1f, (t.effect as GestureEffect.BrightnessChanged).value, 0f) // clamped at 100%
        val half = step(up, GestureEvent.Move(Point(400f, 400f)))                  // 500 px up of 1000 = +50%
        assertEquals(1f, (half.effect as GestureEffect.BrightnessChanged).value, 0.0001f)
    }

    @Test fun `dragging down lowers and clamps at zero`() {
        val locked = step(pendingAt(1600f, y = 100f), GestureEvent.Move(Point(1600f, 200f))).state
        val t = step(locked, GestureEvent.Move(Point(1600f, 2000f)))
        assertEquals(0f, (t.effect as GestureEffect.VolumeChanged).value, 0f)
    }

    @Test fun `level starts from the current level not from zero`() {
        val s = step(GestureState.Idle, down(400f, 500f, brightness = 0.3f)).state
        val t = step(s, GestureEvent.Move(Point(400f, 450f))) // 50 px up of 1000 = +5%
        assertEquals(0.35f, (t.effect as GestureEffect.BrightnessChanged).value, 0.0001f)
    }

    @Test fun `brightness and volume start from their own current levels`() {
        val b = step(step(GestureState.Idle, down(400f, 500f, brightness = 0.8f, volume = 0.1f)).state, GestureEvent.Move(Point(400f, 500f - 30f)))
        assertEquals(0.83f, (b.effect as GestureEffect.BrightnessChanged).value, 0.0001f)
        val v = step(step(GestureState.Idle, down(1600f, 500f, brightness = 0.8f, volume = 0.1f)).state, GestureEvent.Move(Point(1600f, 500f - 30f)))
        assertEquals(0.13f, (v.effect as GestureEffect.VolumeChanged).value, 0.0001f)
    }

    // ---- ending and cancelling ----

    @Test fun `ending a level drag reports it ended and returns to idle`() {
        val locked = step(pendingAt(400f), GestureEvent.Move(Point(400f, 300f))).state
        val t = step(locked, GestureEvent.AllUp)
        assertEquals(GestureState.Idle, t.state)
        assertEquals(GestureEffect.LevelGestureEnded, t.effect)
    }

    @Test fun `ending a horizontal drag is silent`() {
        val t = step(GestureState.Horizontal, GestureEvent.AllUp)
        assertEquals(GestureState.Idle, t.state)
        assertNull(t.effect)
    }

    @Test fun `second finger ends a level drag and starts a pinch`() {
        val locked = step(pendingAt(400f), GestureEvent.Move(Point(400f, 300f))).state
        val t = step(locked, GestureEvent.SecondPointerDown)
        assertEquals(GestureState.Zoom, t.state)
        assertEquals(listOf(GestureEffect.LevelGestureEnded, GestureEffect.ZoomStarted), t.effects)
        assertNull(step(t.state, GestureEvent.Move(Point(400f, 100f))).effect) // pinch maths lives in the overlay
        assertEquals(GestureEffect.ZoomEnded, step(t.state, GestureEvent.AllUp).effect)
    }

    @Test fun `second finger while pending starts a pinch without a tap`() {
        val t = step(pendingAt(400f), GestureEvent.SecondPointerDown)
        assertEquals(GestureState.Zoom, t.state)
        assertEquals(listOf(GestureEffect.ZoomStarted), t.effects)
        assertEquals(GestureEffect.ZoomEnded, step(t.state, GestureEvent.AllUp).effect) // never a tap
    }

    @Test fun `pinch stays locked until all fingers lift`() {
        var s = step(pendingAt(400f), GestureEvent.SecondPointerDown).state
        s = step(s, GestureEvent.SecondPointerDown).state
        s = step(s, GestureEvent.Move(Point(1500f, 500f))).state
        assertEquals(GestureState.Zoom, s)
    }

    @Test fun `a dead zone touch never becomes a pinch`() {
        val s = step(GestureState.Idle, down(500f, 5f, deadZone = true)).state
        val t = step(s, GestureEvent.SecondPointerDown)
        assertEquals(GestureState.Cancelled, t.state)
        assertTrue(t.effects.isEmpty())
    }

    // ---- zoomed: one finger pans ----

    @Test fun `when zoomed a one finger drag pans instead of seeking`() {
        val s = step(GestureState.Idle, GestureEvent.Down(Point(400f, 500f), false, 0.5f, 0.5f, 0L, 60_000L, zoomed = true)).state
        val t = step(s, GestureEvent.Move(Point(500f, 520f)))
        assertTrue(t.state is GestureState.Pan)
        assertEquals(GestureEffect.Panned(100f, 20f), t.effect)
        val next = step(t.state, GestureEvent.Move(Point(530f, 510f)))
        assertEquals(GestureEffect.Panned(30f, -10f), next.effect) // deltas are incremental
        assertNull(step(next.state, GestureEvent.AllUp).effect)
    }

    @Test fun `when zoomed a tap is still a tap`() {
        val s = step(GestureState.Idle, GestureEvent.Down(Point(400f, 500f), false, 0.5f, 0.5f, zoomed = true)).state
        assertEquals(GestureEffect.Tap(Point(400f, 500f)), step(s, GestureEvent.AllUp).effect)
    }

    // ---- volume boost range ----

    @Test fun `volume can reach 200 percent when boost is available`() {
        val boosted = config.copy(volumeMax = 2f)
        val s = GestureReducer.reduce(GestureState.Idle, down(1600f, 900f, volume = 1f), boosted).state
        val locked = GestureReducer.reduce(s, GestureEvent.Move(Point(1600f, 850f)), boosted).state
        val t = GestureReducer.reduce(locked, GestureEvent.Move(Point(1600f, -2000f)), boosted)
        assertEquals(2f, (t.effect as GestureEffect.VolumeChanged).value, 0f)
    }

    @Test fun `without boost volume stops at 100 percent`() {
        val s = step(GestureState.Idle, down(1600f, 900f, volume = 1f)).state
        val locked = step(s, GestureEvent.Move(Point(1600f, 850f))).state
        assertEquals(1f, (step(locked, GestureEvent.Move(Point(1600f, -2000f))).effect as GestureEffect.VolumeChanged).value, 0f)
    }

    @Test fun `a new down while a gesture is active is ignored`() {
        val locked = step(pendingAt(400f), GestureEvent.Move(Point(400f, 300f))).state
        assertEquals(locked, step(locked, down(100f, 100f)).state)
    }

    // ---- dead zones ----

    private fun dead(x: Float, y: Float, l: Float = 0f, t: Float = 0f, r: Float = 0f, b: Float = 0f) =
        GestureReducer.isInDeadZone(Point(x, y), 2000f, 1000f, l, t, r, b, edgePx = 24f)

    @Test fun `top and bottom edges are dead`() {
        assertTrue(dead(1000f, 10f))
        assertTrue(dead(1000f, 990f))
        assertFalse(dead(1000f, 24f))
        assertFalse(dead(1000f, 500f))
    }

    @Test fun `system gesture insets extend the dead zone`() {
        assertTrue(dead(30f, 500f, l = 48f))
        assertTrue(dead(1990f, 500f, r = 48f))
        assertFalse(dead(100f, 500f, l = 48f))
        assertTrue(dead(1000f, 60f, t = 80f))   // taller than the 24 px floor
        assertTrue(dead(1000f, 920f, b = 100f))
    }

    // ---- haptics ----

    @Test fun `detents fire when crossing or reaching 0 50 100`() {
        assertTrue(GestureReducer.crossedDetent(49, 50))
        assertTrue(GestureReducer.crossedDetent(48, 52))
        assertTrue(GestureReducer.crossedDetent(51, 50))
        assertTrue(GestureReducer.crossedDetent(99, 100))
        assertTrue(GestureReducer.crossedDetent(1, 0))
        assertFalse(GestureReducer.crossedDetent(50, 50))
        assertFalse(GestureReducer.crossedDetent(60, 70))
        assertFalse(GestureReducer.crossedDetent(100, 100))
    }
}

class VolumeMathTest {
    @Test fun `fraction maps onto discrete steps`() {
        assertEquals(0, VolumeMath.indexFor(0f, 0, 15))
        assertEquals(15, VolumeMath.indexFor(1f, 0, 15))
        assertEquals(8, VolumeMath.indexFor(0.5f, 0, 15))   // 7.5 rounds up
        assertEquals(0, VolumeMath.indexFor(-3f, 0, 15))
        assertEquals(15, VolumeMath.indexFor(9f, 0, 15))
    }

    @Test fun `honours a non zero minimum`() {
        assertEquals(1, VolumeMath.indexFor(0f, 1, 15))
        assertEquals(0f, VolumeMath.fractionFor(1, 1, 15), 0f)
        assertEquals(1f, VolumeMath.fractionFor(15, 1, 15), 0f)
    }

    @Test fun `degenerate range is safe`() {
        assertEquals(3, VolumeMath.indexFor(0.5f, 3, 3))
        assertEquals(0f, VolumeMath.fractionFor(3, 3, 3), 0f)
    }

    @Test fun `percent round trip`() {
        assertEquals(100, VolumeMath.percentFor(15, 0, 15))
        assertEquals(0, VolumeMath.percentFor(0, 0, 15))
        assertEquals(53, VolumeMath.percentFor(8, 0, 15))
    }
}

class BrightnessMathTest {
    @Test fun `window value is floored so panels never switch off`() {
        assertEquals(0.01f, dev.blackout.player.feature.player.gesture.BrightnessMath.windowValue(0f), 0f)
        assertEquals(0.01f, dev.blackout.player.feature.player.gesture.BrightnessMath.windowValue(-1f), 0f)
        assertEquals(0.5f, dev.blackout.player.feature.player.gesture.BrightnessMath.windowValue(0.5f), 0f)
        assertEquals(1f, dev.blackout.player.feature.player.gesture.BrightnessMath.windowValue(7f), 0f)
    }

    @Test fun `displayed percent still reads 0 at the floor`() {
        assertEquals(0, dev.blackout.player.feature.player.gesture.BrightnessMath.percent(0f))
        assertEquals(50, dev.blackout.player.feature.player.gesture.BrightnessMath.percent(0.5f))
        assertEquals(100, dev.blackout.player.feature.player.gesture.BrightnessMath.percent(2f))
    }
}
