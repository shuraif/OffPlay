package dev.blackout.player.feature.player

import dev.blackout.player.feature.player.gesture.Point
import dev.blackout.player.feature.player.gesture.TapResolver
import dev.blackout.player.feature.player.gesture.TapResult
import dev.blackout.player.feature.player.gesture.TapZone
import dev.blackout.player.feature.player.gesture.ZoomMath
import dev.blackout.player.feature.player.gesture.ZoomValues
import dev.blackout.player.feature.player.surface.AspectMode
import dev.blackout.player.playback.AudioBoostMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TapZoneTest {
    @Test fun `zones are 35 30 35 percent`() {
        assertEquals(TapZone.LEFT, TapZone.of(0f, 1000f))
        assertEquals(TapZone.LEFT, TapZone.of(349f, 1000f))
        assertEquals(TapZone.CENTER, TapZone.of(350f, 1000f))
        assertEquals(TapZone.CENTER, TapZone.of(650f, 1000f))
        assertEquals(TapZone.RIGHT, TapZone.of(651f, 1000f))
        assertEquals(TapZone.RIGHT, TapZone.of(1000f, 1000f))
    }
}

class TapResolverTest {
    private fun resolver() = TapResolver(slopPx = 100f)
    private val left = Point(100f, 500f)
    private val right = Point(900f, 500f)
    private val width = 1000f

    @Test fun `a lone tap becomes a single tap after the window`() {
        val r = resolver()
        val pending = r.onTap(left, width, 0) as TapResult.Pending
        assertEquals(TapResult.SingleTap, r.expire(pending.token))
    }

    @Test fun `second tap inside 300 ms is a double tap and cancels the single`() {
        val r = resolver()
        val pending = r.onTap(left, width, 0) as TapResult.Pending
        assertEquals(TapResult.DoubleTap(TapZone.LEFT, 1), r.onTap(left, width, 250))
        assertNull(r.expire(pending.token)) // the stale single tap must not fire
    }

    @Test fun `second tap after 300 ms is a new first tap`() {
        val r = resolver()
        r.onTap(left, width, 0)
        assertTrue(r.onTap(left, width, 301) is TapResult.Pending)
    }

    @Test fun `second tap too far away is not a double tap`() {
        val r = resolver()
        r.onTap(left, width, 0)
        assertTrue(r.onTap(Point(100f + 150f, 500f), width, 100) is TapResult.Pending)
    }

    @Test fun `taps keep accumulating within 600 ms in the same zone`() {
        val r = resolver()
        r.onTap(left, width, 0)
        assertEquals(TapResult.DoubleTap(TapZone.LEFT, 1), r.onTap(left, width, 100))
        assertEquals(TapResult.DoubleTap(TapZone.LEFT, 2), r.onTap(left, width, 500))
        assertEquals(TapResult.DoubleTap(TapZone.LEFT, 3), r.onTap(left, width, 1000))
    }

    @Test fun `accumulation stops after 600 ms without a tap`() {
        val r = resolver()
        r.onTap(left, width, 0)
        r.onTap(left, width, 100)
        assertTrue(r.onTap(left, width, 701) is TapResult.Pending)
    }

    @Test fun `a tap in another zone starts over`() {
        val r = resolver()
        r.onTap(left, width, 0)
        r.onTap(left, width, 100)
        assertTrue(r.onTap(right, width, 200) is TapResult.Pending)
    }

    @Test fun `expire with a stale token does nothing`() {
        val r = resolver()
        val first = r.onTap(left, width, 0) as TapResult.Pending
        r.onTap(right, width, 1000)
        assertNull(r.expire(first.token))
    }

    @Test fun `expire fires only once`() {
        val r = resolver()
        val p = r.onTap(left, width, 0) as TapResult.Pending
        assertNotNull(r.expire(p.token))
        assertNull(r.expire(p.token))
    }
}

class ZoomMathTest {
    private val w = 1000f
    private val h = 500f
    private fun t(v: ZoomValues, f: Float, cx: Float = 0f, cy: Float = 0f, px: Float = 0f, py: Float = 0f) =
        ZoomMath.transform(v, f, cx, cy, px, py, w, h, w, h)

    @Test fun `scale is clamped between 1 and 4`() {
        assertEquals(4f, t(ZoomValues(), 10f).scale, 0f)
        assertEquals(1f, t(ZoomValues(2f), 0.1f).scale, 0f)
    }

    @Test fun `scale snaps to exactly 1 within 0_05`() {
        val snapped = t(ZoomValues(1.2f, 30f, 10f), 1f / 1.2f * 1.04f)
        assertEquals(ZoomValues(), snapped)
        assertEquals(1.2f, t(ZoomValues(1.1f), 1.2f / 1.1f).scale, 0.001f)
    }

    @Test fun `translation is clamped to half the overflow`() {
        // scale 2 on a 1000 wide view: overflow 1000, so at most 500 each way.
        assertEquals(500f, ZoomMath.maxTranslation(2f, w, w), 0f)
        assertEquals(0f, ZoomMath.maxTranslation(1f, w, w), 0f)
        val v = ZoomMath.pan(ZoomValues(2f), 9999f, -9999f, w, h, w, h)
        assertEquals(500f, v.tx, 0f)
        assertEquals(-250f, v.ty, 0f)
    }

    @Test fun `pinch keeps the point under the centroid fixed`() {
        // Zoom 2x around a point 200 px right of centre: it must stay at 200 px.
        val v = t(ZoomValues(), 2f, cx = 200f, cy = 0f)
        assertEquals(2f, v.scale, 0f)
        // t = c - (c - 0) * 2 = -200, i.e. content point at x=200 maps to 200*2 + (-200) = 200.
        assertEquals(-200f, v.tx, 0.001f)
        assertEquals(200f * v.scale + v.tx, 200f, 0.001f)
    }

    @Test fun `a two finger drag pans without changing scale`() {
        val v = t(ZoomValues(2f), 1f, px = 40f, py = -20f)
        assertEquals(2f, v.scale, 0f)
        assertEquals(40f, v.tx, 0.001f)
        assertEquals(-20f, v.ty, 0.001f)
    }

    @Test fun `zooming out re clamps the translation`() {
        val zoomedIn = ZoomValues(4f, 1500f, 0f)
        assertEquals(500f, t(zoomedIn, 0.5f).tx, 0.001f) // scale 2 -> max 500
    }

    @Test fun `original size can pan when larger than the view`() {
        // 4000 px wide video at 100%: overflow (4000 - 1000) / 2 = 1500.
        assertEquals(1500f, ZoomMath.maxTranslation(1f, 4000f, w), 0f)
        assertEquals(0f, ZoomMath.maxTranslation(1f, 600f, w), 0f)
    }
}

class AspectModeTest {
    @Test fun `cycle is Fit Crop Stretch Original and wraps`() {
        assertEquals(AspectMode.CROP, AspectMode.FIT.next())
        assertEquals(AspectMode.STRETCH, AspectMode.CROP.next())
        assertEquals(AspectMode.ORIGINAL, AspectMode.STRETCH.next())
        assertEquals(AspectMode.FIT, AspectMode.ORIGINAL.next())
    }
}

class AudioBoostMathTest {
    @Test fun `up to 100 percent uses the stream and no gain`() {
        assertEquals(0, AudioBoostMath.gainMb(0f))
        assertEquals(0, AudioBoostMath.gainMb(0.7f))
        assertEquals(0, AudioBoostMath.gainMb(1f))
        assertEquals(0.5f, AudioBoostMath.streamFraction(0.5f), 0f)
    }

    @Test fun `above 100 percent pins the stream at max and adds gain`() {
        assertEquals(1f, AudioBoostMath.streamFraction(1.5f), 0f)
        assertEquals(750, AudioBoostMath.gainMb(1.5f))
        assertEquals(1500, AudioBoostMath.gainMb(2f))
    }

    @Test fun `gain is capped`() {
        assertEquals(1500, AudioBoostMath.gainMb(5f))
        assertTrue(AudioBoostMath.gainMb(5f) <= AudioBoostMath.HARD_CAP_MB)
    }

    @Test fun `level round trips`() {
        assertEquals(0.5f, AudioBoostMath.levelFor(0.5f, 0), 0f)
        assertEquals(1.5f, AudioBoostMath.levelFor(1f, 750), 0.001f)
        assertEquals(2f, AudioBoostMath.levelFor(1f, 1500), 0.001f)
        assertEquals(150, AudioBoostMath.percent(1.5f))
        assertEquals(200, AudioBoostMath.percent(9f))
    }
}
