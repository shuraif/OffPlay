package com.ei.ownplayer.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderKindTest {
    private fun kind(path: String, name: String = path.trimEnd('/').substringAfterLast('/')) = FolderKindPolicy.of(path, name)

    @Test fun `the camera folder is a camera`() {
        assertEquals(FolderKind.CAMERA, kind("DCIM/Camera/"))
        assertEquals(FolderKind.CAMERA, kind("DCIM/100MEDIA/"))
    }

    @Test fun `screen recordings win over the folder they sit in`() {
        assertEquals(FolderKind.SCREEN_RECORDING, kind("Movies/Screen recordings/"))
        assertEquals(FolderKind.SCREEN_RECORDING, kind("DCIM/Screen recordings/"))
        assertEquals(FolderKind.SCREEN_RECORDING, kind("Movies/ScreenRecord/"))
    }

    @Test fun `WhatsApp folders are recognised on new and old Android layouts`() {
        assertEquals(FolderKind.WHATSAPP, kind("Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video/", "WhatsApp Video"))
        assertEquals(FolderKind.WHATSAPP, kind("WhatsApp/Media/WhatsApp Video/", "WhatsApp Video"))
        assertEquals(FolderKind.WHATSAPP, kind("Android/media/com.whatsapp.w4b/WhatsApp Business/Media/", "Media"))
    }

    @Test fun `Telegram folders are recognised on new and old Android layouts`() {
        assertEquals(FolderKind.TELEGRAM, kind("Telegram/Telegram Video/", "Telegram Video"))
        assertEquals(FolderKind.TELEGRAM, kind("Android/media/org.telegram.messenger/Telegram/Telegram Video/", "Telegram Video"))
        assertEquals(FolderKind.TELEGRAM, kind("Movies/Telegram X/", "Telegram X"))
    }

    @Test fun `other messaging apps share one chat icon`() {
        assertEquals(FolderKind.MESSAGING, kind("Movies/Instagram/", "Instagram"))
        assertEquals(FolderKind.MESSAGING, kind("Signal/", "Signal"))
    }

    @Test fun `downloads and movies`() {
        assertEquals(FolderKind.DOWNLOADS, kind("Download/"))
        assertEquals(FolderKind.DOWNLOADS, kind("Download/Clips/"))
        assertEquals(FolderKind.MOVIES, kind("Movies/"))
        assertEquals(FolderKind.MOVIES, kind("Movies/Trips/"))
    }

    @Test fun `an ordinary or unknown folder gets no special kind`() {
        assertEquals(FolderKind.OTHER, kind("Documents/Work/"))
        assertEquals(FolderKind.OTHER, kind("", "Unknown"))
        assertEquals(FolderKind.OTHER, kind("/", "Unknown"))
    }

    @Test fun `matching is by whole word, so an unrelated name does not match`() {
        assertEquals(FolderKind.OTHER, kind("Documents/Underline/", "Underline"))
        assertEquals(FolderKind.OTHER, kind("Documents/Pipeline/", "Pipeline"))
    }
}
