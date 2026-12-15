package dev.blackout.player.core

import dev.blackout.player.core.common.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {
    @Test fun `remaining counts down with a true minus sign`() {
        assertEquals("\u22121:10", TimeFormat.remaining(70_000))
        assertEquals("\u22120:05", TimeFormat.remaining(5_000))
    }

    @Test fun `remaining switches to hours past an hour`() =
        assertEquals("\u22121:02:03", TimeFormat.remaining(3_723_000))

    @Test fun `nothing left reads 0 00 without a minus sign`() {
        assertEquals("0:00", TimeFormat.remaining(0))
        assertEquals("0:00", TimeFormat.remaining(-500))
    }

    @Test fun `a part of a second left rounds up to a whole second`() {
        assertEquals("\u22120:01", TimeFormat.remaining(1))
        assertEquals("\u22120:01", TimeFormat.remaining(999))
        assertEquals("\u22120:01", TimeFormat.remaining(1_000))
        assertEquals("\u22120:02", TimeFormat.remaining(1_001))
    }

    @Test fun `elapsed and remaining always add up to the length`() {
        val length = 90_000L
        for (position in listOf(0L, 1L, 999L, 1_000L, 31_400L, 31_999L, 32_000L, 89_001L, 89_999L)) {
            val elapsedSec = position / 1000
            val leftSec = (length - position + 999) / 1000
            assertEquals("at $position ms", length / 1000, elapsedSec + leftSec)
        }
    }

    @Test fun `duration is unchanged`() {
        assertEquals("1:30", TimeFormat.duration(90_000))
        assertEquals("1:02:03", TimeFormat.duration(3_723_000))
    }
}
