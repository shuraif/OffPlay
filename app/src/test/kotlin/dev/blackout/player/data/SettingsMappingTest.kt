package dev.blackout.player.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.blackout.player.data.settings.DecoderMode
import dev.blackout.player.data.settings.LibraryViewMode
import dev.blackout.player.data.settings.Settings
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
}
