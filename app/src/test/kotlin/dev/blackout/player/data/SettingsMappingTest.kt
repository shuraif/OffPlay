package dev.blackout.player.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.blackout.player.data.settings.AccentChoice
import dev.blackout.player.data.settings.AspectButton
import dev.blackout.player.data.settings.DecoderMode
import dev.blackout.player.data.settings.LibraryViewMode
import dev.blackout.player.data.settings.Settings
import dev.blackout.player.data.settings.ThemeChoice
import dev.blackout.player.data.settings.TimeDisplay
import dev.blackout.player.data.settings.toSettings
import dev.blackout.player.domain.model.FolderSort
import dev.blackout.player.domain.model.FolderSortField
import dev.blackout.player.domain.model.SortDirection
import dev.blackout.player.domain.model.VideoSort
import dev.blackout.player.domain.model.VideoSortField
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsMappingTest {
    @Test fun `empty preferences produce spec defaults`() {
        assertEquals(Settings(), mutablePreferencesOf().toSettings())
        val d = Settings()
        assertEquals(DecoderMode.HARDWARE_FIRST, d.decoderMode)
        assertEquals(7, d.newBadgeDays)
        assertEquals(10, d.seekStepSec)
        assertEquals(false, d.allowPassthrough)
    }

    @Test fun `unknown enum values fall back to defaults`() {
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("libraryViewMode") to "HOLOGRAM",
            stringPreferencesKey("folderSort") to "garbage",
        )
        val s = prefs.toSettings()
        assertEquals(LibraryViewMode.LIST, s.libraryViewMode)
        assertEquals(FolderSort(), s.folderSort)
    }

    @Test fun `aspect button defaults to modes and survives a round trip`() {
        assertEquals(AspectButton.MODES, mutablePreferencesOf().toSettings().aspectButton)
        val saved = mutablePreferencesOf(stringPreferencesKey("aspectButton") to AspectButton.RATIOS.name)
        assertEquals(AspectButton.RATIOS, saved.toSettings().aspectButton)
        val junk = mutablePreferencesOf(stringPreferencesKey("aspectButton") to "SQUARE")
        assertEquals(AspectButton.MODES, junk.toSettings().aspectButton)
    }

    @Test fun `time display defaults to total and survives a round trip`() {
        assertEquals(TimeDisplay.TOTAL, mutablePreferencesOf().toSettings().timeDisplay)
        val saved = mutablePreferencesOf(stringPreferencesKey("timeDisplay") to TimeDisplay.REMAINING.name)
        assertEquals(TimeDisplay.REMAINING, saved.toSettings().timeDisplay)
        val junk = mutablePreferencesOf(stringPreferencesKey("timeDisplay") to "BACKWARDS")
        assertEquals(TimeDisplay.TOTAL, junk.toSettings().timeDisplay)
    }

    @Test fun `gesture tutorial starts unseen and remembers being seen`() {
        assertEquals(false, mutablePreferencesOf().toSettings().gestureTutorialSeen)
        val seen = mutablePreferencesOf(booleanPreferencesKey("gestureTutorialSeen") to true)
        assertEquals(true, seen.toSettings().gestureTutorialSeen)
    }

    @Test fun `sort encode decode round trips`() {
        val f = FolderSort(FolderSortField.TOTAL_SIZE, SortDirection.ASC)
        assertEquals(f, FolderSort.decode(f.encode()))
        val v = VideoSort(VideoSortField.LAST_PLAYED, SortDirection.ASC)
        assertEquals(v, VideoSort.decode(v.encode()))
    }

    @Test fun `decode tolerates null and partial values`() {
        assertEquals(FolderSort(), FolderSort.decode(null))
        assertEquals(
            FolderSort(FolderSortField.VIDEO_COUNT, FolderSortField.VIDEO_COUNT.defaultDirection),
            FolderSort.decode("VIDEO_COUNT"),
        )
    }

    @Test fun `theme choice defaults to amoled and survives a round trip`() {
        assertEquals(ThemeChoice.AMOLED, mutablePreferencesOf().toSettings().themeChoice)
        for (choice in ThemeChoice.entries) {
            val saved = mutablePreferencesOf(stringPreferencesKey("themeChoice") to choice.name)
            assertEquals(choice, saved.toSettings().themeChoice)
        }
        val junk = mutablePreferencesOf(stringPreferencesKey("themeChoice") to "NEON")
        assertEquals(ThemeChoice.AMOLED, junk.toSettings().themeChoice)
    }

    @Test fun `theme names saved by earlier test builds fall back to amoled`() {
        for (old in listOf("DARK", "LIGHT", "SYSTEM", "MATERIAL_YOU")) {
            val saved = mutablePreferencesOf(stringPreferencesKey("themeChoice") to old)
            assertEquals(old, ThemeChoice.AMOLED, saved.toSettings().themeChoice)
        }
    }

    @Test fun `accent choice defaults to the theme and survives a round trip`() {
        assertEquals(AccentChoice.DEFAULT, mutablePreferencesOf().toSettings().accentChoice)
        for (choice in AccentChoice.entries) {
            val saved = mutablePreferencesOf(stringPreferencesKey("accentChoice") to choice.name)
            assertEquals(choice, saved.toSettings().accentChoice)
        }
        val junk = mutablePreferencesOf(stringPreferencesKey("accentChoice") to "BEIGE")
        assertEquals(AccentChoice.DEFAULT, junk.toSettings().accentChoice)
    }
}
