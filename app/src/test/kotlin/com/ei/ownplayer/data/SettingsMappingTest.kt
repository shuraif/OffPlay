package com.ei.ownplayer.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ei.ownplayer.data.settings.AccentChoice
import com.ei.ownplayer.data.settings.AfterVideoEnds
import com.ei.ownplayer.data.settings.AspectButton
import com.ei.ownplayer.data.settings.DecoderMode
import com.ei.ownplayer.data.settings.LibraryViewMode
import com.ei.ownplayer.data.settings.Settings
import com.ei.ownplayer.data.settings.ThemeChoice
import com.ei.ownplayer.data.settings.TimeDisplay
import com.ei.ownplayer.data.settings.toSettings
import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.FolderSortField
import com.ei.ownplayer.domain.model.SortDirection
import com.ei.ownplayer.domain.model.VideoSort
import com.ei.ownplayer.domain.model.VideoSortField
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

    @Test fun `review counters are read, and a negative stored value is treated as zero`() {
        val prefs = mutablePreferencesOf(
            androidx.datastore.preferences.core.intPreferencesKey("completedPlaybacks") to 7,
            androidx.datastore.preferences.core.intPreferencesKey("reviewPromptsHandled") to -3,
        )
        val s = prefs.toSettings()
        assertEquals(7, s.completedPlaybacks)
        assertEquals(0, s.reviewPromptsHandled)
    }

    @Test fun `folder and video view modes are stored apart`() {
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("folderViewMode") to "GRID",
            stringPreferencesKey("libraryViewMode") to "LIST",
        )
        val s = prefs.toSettings()
        assertEquals(LibraryViewMode.GRID, s.folderViewMode)
        assertEquals(LibraryViewMode.LIST, s.libraryViewMode)
        assertEquals(LibraryViewMode.LIST, mutablePreferencesOf().toSettings().folderViewMode)
        assertEquals(LibraryViewMode.LIST, mutablePreferencesOf(stringPreferencesKey("folderViewMode") to "HOLOGRAM").toSettings().folderViewMode)
    }

    @Test fun `when a video ends defaults to playing the next one and survives a round trip`() {
        assertEquals(AfterVideoEnds.PLAY_NEXT, mutablePreferencesOf().toSettings().afterVideoEnds)
        for (choice in AfterVideoEnds.entries) {
            val saved = mutablePreferencesOf(stringPreferencesKey("afterVideoEnds") to choice.name)
            assertEquals(choice, saved.toSettings().afterVideoEnds)
        }
        val junk = mutablePreferencesOf(stringPreferencesKey("afterVideoEnds") to "EXPLODE")
        assertEquals(AfterVideoEnds.PLAY_NEXT, junk.toSettings().afterVideoEnds)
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

    @Test fun `theme choice defaults to midnight and survives a round trip`() {
        assertEquals(ThemeChoice.MIDNIGHT, mutablePreferencesOf().toSettings().themeChoice)
        for (choice in ThemeChoice.entries) {
            val saved = mutablePreferencesOf(stringPreferencesKey("themeChoice") to choice.name)
            assertEquals(choice, saved.toSettings().themeChoice)
        }
        val junk = mutablePreferencesOf(stringPreferencesKey("themeChoice") to "NEON")
        assertEquals(ThemeChoice.MIDNIGHT, junk.toSettings().themeChoice)
    }

    @Test fun `theme names saved by earlier test builds fall back to the default`() {
        for (old in listOf("DARK", "LIGHT", "SYSTEM", "MATERIAL_YOU")) {
            val saved = mutablePreferencesOf(stringPreferencesKey("themeChoice") to old)
            assertEquals(old, ThemeChoice.MIDNIGHT, saved.toSettings().themeChoice)
        }
    }

    @Test fun `accent choice defaults to green and survives a round trip`() {
        assertEquals(AccentChoice.GREEN, mutablePreferencesOf().toSettings().accentChoice)
        for (choice in AccentChoice.entries) {
            val saved = mutablePreferencesOf(stringPreferencesKey("accentChoice") to choice.name)
            assertEquals(choice, saved.toSettings().accentChoice)
        }
        val junk = mutablePreferencesOf(stringPreferencesKey("accentChoice") to "BEIGE")
        assertEquals(AccentChoice.GREEN, junk.toSettings().accentChoice)
    }
}
