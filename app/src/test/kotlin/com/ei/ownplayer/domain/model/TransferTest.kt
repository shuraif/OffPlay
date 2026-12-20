package com.ei.ownplayer.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferTest {
    private fun at(id: Long, folder: String, name: String = "v$id.mp4") = VideoItem(
        id = id, uri = "content://media/external/video/media/$id", name = name,
        folderId = folder.hashCode().toLong(), folderName = folder.trimEnd('/').substringAfterLast('/'), folderPath = folder,
        durationMs = 60_000, width = 1920, height = 1080, sizeBytes = 1_000, dateAddedSec = 0, mimeType = "video/mp4",
    )

    @Test fun `paths are normalised to a trailing slash and reject traversal`() {
        assertEquals("Movies/Trips/", DestinationPolicy.normalize("Movies/Trips"))
        assertEquals("Movies/Trips/", DestinationPolicy.normalize("/Movies//Trips/"))
        assertEquals("Movies/Trips/", DestinationPolicy.normalize("Movies\\Trips"))
        assertNull(DestinationPolicy.normalize(""))
        assertNull(DestinationPolicy.normalize("/"))
        assertNull(DestinationPolicy.normalize("Movies/../Download"))
    }

    @Test fun `copy may use Downloads, move may not`() {
        assertTrue(DestinationPolicy.isAllowed(TransferKind.COPY, "Download/Clips/"))
        assertFalse(DestinationPolicy.isAllowed(TransferKind.MOVE, "Download/Clips/"))
        assertTrue(DestinationPolicy.isAllowed(TransferKind.MOVE, "Movies/Trips/"))
        assertFalse(DestinationPolicy.isAllowed(TransferKind.COPY, "Music/"))
        assertFalse(DestinationPolicy.isAllowed(TransferKind.MOVE, "Android/data/"))
    }

    @Test fun `the folder the selection is already in is not offered`() {
        val library = listOf(at(1, "Movies/Trips/"), at(2, "Movies/Trips/"), at(3, "Movies/M3/"))
        val selected = listOf(library[0], library[1])
        assertEquals(listOf("Movies/M3/"), DestinationPolicy.folders(library, selected, TransferKind.MOVE).map { it.path })
    }

    @Test fun `a folder stays offered when only some of the selection is in it`() {
        val library = listOf(at(1, "Movies/Trips/"), at(2, "Movies/M3/"))
        val paths = DestinationPolicy.folders(library, library, TransferKind.MOVE).map { it.path }
        assertEquals(listOf("Movies/M3/", "Movies/Trips/"), paths)
    }

    @Test fun `copy destinations include Downloads and are sorted by name ignoring case`() {
        val library = listOf(at(1, "Movies/zeta/"), at(2, "Download/Alpha/"), at(3, "Movies/beta/"))
        val names = DestinationPolicy.folders(library, listOf(library[0]), TransferKind.COPY).map { it.name }
        assertEquals(listOf("Alpha", "beta"), names)
    }

    @Test fun `a new folder is made under Movies`() {
        assertEquals("Movies/Holidays/", DestinationPolicy.newFolderPath(" Holidays "))
    }

    @Test fun `folder names reject separators and control characters, and keep ordinary names`() {
        assertEquals(FolderNameResult.Ok("Trips 2026"), FolderNameValidator.validate("  Trips 2026 "))
        assertEquals(FolderNameResult.Blank, FolderNameValidator.validate("   "))
        assertEquals(FolderNameResult.InvalidCharacters, FolderNameValidator.validate("a/b"))
        assertEquals(FolderNameResult.InvalidCharacters, FolderNameValidator.validate("a?b"))
        assertEquals(FolderNameResult.InvalidCharacters, FolderNameValidator.validate(".."))
        assertEquals(FolderNameResult.InvalidCharacters, FolderNameValidator.validate("trips."))
        assertEquals(FolderNameResult.TooLong, FolderNameValidator.validate("x".repeat(101)))
    }

    @Test fun `a clashing name gets the next free number before the extension`() {
        assertEquals("clip.mp4", UniqueName.pick("clip.mp4", emptySet()))
        assertEquals("clip (1).mp4", UniqueName.pick("clip.mp4", setOf("clip.mp4")))
        assertEquals("Clip (2).MP4", UniqueName.pick("Clip.MP4", setOf("clip.mp4", "clip (1).mp4")))
        assertEquals("archive (1).tar", UniqueName.pick("archive.tar", setOf("archive.tar")))
        assertEquals("noext (1)", UniqueName.pick("noext", setOf("noext")))
    }

    @Test fun `progress fraction is only known when bytes are counted`() {
        assertNull(TransferProgress(TransferKind.MOVE, 1, 2, "a.mp4").fraction)
        assertEquals(0.25f, TransferProgress(TransferKind.COPY, 1, 1, "a.mp4", bytesDone = 25, bytesTotal = 100).fraction!!, 0.0001f)
        assertEquals(1f, TransferProgress(TransferKind.COPY, 1, 1, "a.mp4", bytesDone = 300, bytesTotal = 100).fraction!!, 0.0001f)
    }
}

class DocumentIdTest {
    @Test fun `a folder on phone storage maps to its MediaStore path`() {
        assertEquals("Movies/Trips/", DestinationPolicy.pathFromDocumentId("primary:Movies/Trips"))
        assertEquals("Download/Clips/", DestinationPolicy.pathFromDocumentId("primary:Download/Clips"))
        assertEquals("Documents/", DestinationPolicy.pathFromDocumentId("primary:Documents"))
    }

    @Test fun `the storage root, an SD card and malformed ids do not map`() {
        assertNull(DestinationPolicy.pathFromDocumentId("primary:"))
        assertNull(DestinationPolicy.pathFromDocumentId("primary"))
        assertNull(DestinationPolicy.pathFromDocumentId("1A2B-3C4D:Movies/Trips"))
        assertNull(DestinationPolicy.pathFromDocumentId("primary:Movies/../Android"))
        assertNull(DestinationPolicy.pathFromDocumentId(""))
    }

    @Test fun `a mapped folder still has to be one MediaStore accepts for the kind`() {
        val docs = DestinationPolicy.pathFromDocumentId("primary:Documents")!!
        assertFalse(DestinationPolicy.isAllowed(TransferKind.COPY, docs))
        assertFalse(DestinationPolicy.isAllowed(TransferKind.MOVE, docs))
        val dl = DestinationPolicy.pathFromDocumentId("primary:Download/Clips")!!
        assertTrue(DestinationPolicy.isAllowed(TransferKind.COPY, dl))
        assertFalse(DestinationPolicy.isAllowed(TransferKind.MOVE, dl))
    }
}
