package dev.blackout.player.feature.player

import dev.blackout.player.data.settings.AspectButton
import dev.blackout.player.feature.player.surface.AspectMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AspectModeTest {

    @Test fun `modes cycle Fit Crop Stretch 100 percent and wrap`() {
        var mode = AspectMode.FIT
        val seen = buildList { repeat(5) { add(mode); mode = mode.next(AspectButton.MODES) } }
        assertEquals(
            listOf(AspectMode.FIT, AspectMode.CROP, AspectMode.STRETCH, AspectMode.ORIGINAL, AspectMode.FIT),
            seen,
        )
    }

    @Test fun `ratios cycle Auto then the fixed ratios and wrap`() {
        var mode = AspectMode.AUTO
        val seen = buildList { repeat(10) { add(mode); mode = mode.next(AspectButton.RATIOS) } }
        assertEquals(
            listOf(
                AspectMode.AUTO, AspectMode.RATIO_4_3, AspectMode.RATIO_5_4, AspectMode.RATIO_16_9, AspectMode.RATIO_16_10,
                AspectMode.RATIO_1_1, AspectMode.RATIO_221, AspectMode.RATIO_235, AspectMode.RATIO_239, AspectMode.AUTO,
            ),
            seen,
        )
    }

    @Test fun `a mode from the other set starts the active set over`() {
        assertEquals(AspectMode.FIT, AspectMode.AUTO.next(AspectButton.MODES))
        assertEquals(AspectMode.AUTO, AspectMode.CROP.next(AspectButton.RATIOS))
    }

    @Test fun `both sets start at the video's own shape`() {
        assertEquals(AspectMode.FIT, AspectMode.startOf(AspectButton.MODES))
        assertEquals(AspectMode.AUTO, AspectMode.startOf(AspectButton.RATIOS))
    }

    @Test fun `only the fixed ratios carry a ratio`() {
        AspectMode.setOf(AspectButton.MODES).forEach { assertNull(it.name, it.ratio) }
        assertNull(AspectMode.AUTO.ratio)
        AspectMode.setOf(AspectButton.RATIOS).filter { it != AspectMode.AUTO }.forEach { assertNotNull(it.name, it.ratio) }
    }

    @Test fun `ratios are the right numbers`() {
        assertEquals(16f / 9f, AspectMode.RATIO_16_9.ratio!!, 1e-6f)
        assertEquals(4f / 3f, AspectMode.RATIO_4_3.ratio!!, 1e-6f)
        assertEquals(1.6f, AspectMode.RATIO_16_10.ratio!!, 1e-6f)
        assertEquals(1f, AspectMode.RATIO_1_1.ratio!!, 1e-6f)
        assertEquals(2.35f, AspectMode.RATIO_235.ratio!!, 1e-6f)
    }

    @Test fun `every entry belongs to exactly one set`() {
        val modes = AspectMode.setOf(AspectButton.MODES)
        val ratios = AspectMode.setOf(AspectButton.RATIOS)
        assertTrue(modes.intersect(ratios.toSet()).isEmpty())
        assertEquals(AspectMode.entries.toSet(), (modes + ratios).toSet())
    }
}
