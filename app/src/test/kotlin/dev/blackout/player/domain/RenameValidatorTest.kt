package dev.blackout.player.domain

import dev.blackout.player.domain.model.RenameResult
import dev.blackout.player.domain.model.RenameValidator
import org.junit.Assert.assertEquals
import org.junit.Test

class RenameValidatorTest {
    private fun v(input: String, original: String = "Holiday.mkv") = RenameValidator.validate(input, original)

    @Test fun `keeps the original extension`() = assertEquals(RenameResult.Ok("Trip 2024.mkv"), v("Trip 2024"))
    @Test fun `typing the extension does not double it`() {
        assertEquals(RenameResult.Ok("Trip.mkv"), v("Trip.mkv"))
        assertEquals(RenameResult.Ok("Trip.mkv"), v("Trip.MKV"))
    }
    @Test fun `names with other dots are kept`() = assertEquals(RenameResult.Ok("My.Show.S01E01.mkv"), v("My.Show.S01E01"))
    @Test fun `trims whitespace`() = assertEquals(RenameResult.Ok("Trip.mkv"), v("  Trip  "))
    @Test fun `blank is rejected`() {
        assertEquals(RenameResult.Blank, v(""))
        assertEquals(RenameResult.Blank, v("   "))
        assertEquals(RenameResult.Blank, v(".mkv"))
    }
    @Test fun `forbidden characters are rejected`() {
        listOf("a/b", "a\\b", "a:b", "a*b", "a?b", "a\"b", "a<b", "a>b", "a|b", "a\nb").forEach {
            assertEquals(it, RenameResult.InvalidCharacters, v(it))
        }
    }
    @Test fun `leading or trailing dot is rejected`() {
        assertEquals(RenameResult.InvalidCharacters, v(".hidden"))
        assertEquals(RenameResult.InvalidCharacters, v("trail."))
    }
    @Test fun `unchanged name is reported`() = assertEquals(RenameResult.Unchanged, v("Holiday"))
    @Test fun `too long is rejected`() = assertEquals(RenameResult.TooLong, v("a".repeat(260)))
    @Test fun `file without extension`() = assertEquals(RenameResult.Ok("New"), v("New", "Old"))
    @Test fun `base name drops the extension`() {
        assertEquals("Holiday", RenameValidator.baseName("Holiday.mkv"))
        assertEquals("My.Show", RenameValidator.baseName("My.Show.mkv"))
        assertEquals("noext", RenameValidator.baseName("noext"))
        assertEquals(".hidden", RenameValidator.baseName(".hidden"))
    }
}
