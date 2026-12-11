package dev.blackout.player.domain

import dev.blackout.player.domain.model.ExternalIntentParser
import dev.blackout.player.domain.model.ExternalLaunch
import dev.blackout.player.domain.model.MediaKeys
import dev.blackout.player.domain.model.PlaybackRequests
import dev.blackout.player.domain.model.ProgressPolicy
import dev.blackout.player.domain.model.ResumePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressPolicyTest {
    private fun next(prev: Long?, pos: Long, dur: Long = 100_000, ended: Boolean = false, watched: Boolean = false) =
        ProgressPolicy.next(prev, watched, pos, dur, ended)

    @Test fun `short clips are never persisted`() = assertNull(next(null, 3_000, dur = 9_999))
    @Test fun `exactly 10s is persisted`() = assertEquals(5_000L, next(null, 5_000, dur = 10_000)?.positionMs)
    @Test fun `moves under one second are skipped`() = assertNull(next(prev = 20_000, pos = 20_999))
    @Test fun `moves of one second are written`() = assertEquals(21_000L, next(prev = 20_000, pos = 21_000)?.positionMs)
    @Test fun `first write has no previous position`() = assertEquals(1_000L, next(null, 1_000)?.positionMs)

    @Test fun `crossing 95 percent marks watched and resets position`() {
        val update = next(prev = 50_000, pos = 95_000)!!
        assertTrue(update.watched)
        assertEquals(0L, update.positionMs)
    }

    @Test fun `just below 95 percent is not watched`() {
        val update = next(prev = 50_000, pos = 94_999)!!
        assertEquals(false, update.watched)
        assertEquals(94_999L, update.positionMs)
    }

    @Test fun `ended always marks watched even when position is low`() {
        val update = next(prev = 1_000, pos = 3_000, ended = true)!!
        assertTrue(update.watched)
        assertEquals(0L, update.positionMs)
    }

    @Test fun `watched flag is sticky while rewatching`() =
        assertTrue(next(prev = 0, pos = 30_000, watched = true)!!.watched)

    @Test fun `negative position is clamped to zero`() = assertEquals(0L, next(null, -50)?.positionMs)
}

class ResumePolicyTest {
    @Test fun `resumes between 5s and 95 percent`() = assertEquals(30_000L, ResumePolicy.resumePosition(30_000, 100_000))
    @Test fun `5s exactly does not resume`() = assertNull(ResumePolicy.resumePosition(5_000, 100_000))
    @Test fun `just over 5s resumes`() = assertEquals(5_001L, ResumePolicy.resumePosition(5_001, 100_000))
    @Test fun `95 percent does not resume`() = assertNull(ResumePolicy.resumePosition(95_000, 100_000))
    @Test fun `zero position does not resume`() = assertNull(ResumePolicy.resumePosition(0, 100_000))
    @Test fun `unknown duration does not resume`() = assertNull(ResumePolicy.resumePosition(30_000, 0))
}

class MediaKeysTest {
    @Test fun `media store keys`() = assertEquals("ms:42", MediaKeys.forMediaStoreId(42))

    @Test fun `media store video uri resolves to its id`() {
        assertEquals(42L, MediaKeys.mediaStoreVideoId("content://media/external/video/media/42"))
        assertEquals(7L, MediaKeys.mediaStoreVideoId("content://media/external_primary/video/media/7?x=1"))
    }

    @Test fun `documents provider video uri resolves to its id`() {
        assertEquals(
            99L,
            MediaKeys.mediaStoreVideoId("content://com.android.providers.media.documents/document/video%3A99"),
        )
    }

    @Test fun `other uris do not resolve`() {
        assertNull(MediaKeys.mediaStoreVideoId("content://media/external/images/media/42"))
        assertNull(MediaKeys.mediaStoreVideoId("content://com.example.files/movie.mkv"))
        assertNull(MediaKeys.mediaStoreVideoId("file:///sdcard/Movies/a.mp4"))
    }

    @Test fun `external key prefers media store id`() =
        assertEquals("ms:42", MediaKeys.forExternal("content://media/external/video/media/42", 5, "a.mp4"))

    @Test fun `fallback key is stable and discriminates`() {
        val a = MediaKeys.forExternal("content://x/1", 100, "a.mp4")
        assertEquals(a, MediaKeys.forExternal("content://x/1", 100, "a.mp4"))
        assertNotEquals(a, MediaKeys.forExternal("content://x/2", 100, "a.mp4"))
        assertNotEquals(a, MediaKeys.forExternal("content://x/1", 101, "a.mp4"))
        assertTrue(a.startsWith("uri:") && a.endsWith(":100:a.mp4"))
    }
}

class ExternalIntentParserTest {
    private fun parse(action: String? = "android.intent.action.VIEW", data: String?, title: String? = null, pos: Long? = null) =
        ExternalIntentParser.parse(action, data, title, pos)

    @Test fun `content and file are accepted`() {
        assertEquals("content://a/1", parse(data = "content://a/1")?.uri)
        assertEquals("file:///sdcard/a.mp4", parse(data = "file:///sdcard/a.mp4")?.uri)
    }

    @Test fun `other schemes are rejected`() {
        assertNull(parse(data = "http://evil/a.mp4"))
        assertNull(parse(data = "javascript:alert(1)"))
        assertNull(parse(data = "intent://x#Intent;end"))
    }

    @Test fun `wrong action or empty data is rejected`() {
        assertNull(parse(action = "android.intent.action.SEND", data = "content://a/1"))
        assertNull(parse(action = null, data = "content://a/1"))
        assertNull(parse(data = null))
        assertNull(parse(data = "   "))
    }

    @Test fun `title and position extras`() {
        val l = parse(data = "content://a/1", title = "Movie", pos = 90_000)!!
        assertEquals("Movie", l.title)
        assertEquals(90_000L, l.startPositionMs)
        assertNull(parse(data = "content://a/1", title = " ", pos = 0)!!.title)
        assertNull(parse(data = "content://a/1", pos = 0)!!.startPositionMs)
    }
}

class PlaybackRequestsTest {
    private val folder = listOf(video(1, "a.mp4"), video(2, "b.mp4"), video(3, "c.mp4"))

    @Test fun `library request keeps order and start index`() {
        val r = PlaybackRequests.fromLibrary(folder, startVideoId = 2)!!
        assertEquals(listOf("ms:1", "ms:2", "ms:3"), r.queue.map { it.mediaKey })
        assertEquals(1, r.startIndex)
        assertEquals("b.mp4", r.start.title)
    }

    @Test fun `library request for unknown video is null`() = assertNull(PlaybackRequests.fromLibrary(folder, 99))

    @Test fun `external media store uri plays with folder siblings`() {
        val launch = ExternalLaunch("content://media/external/video/media/2", title = null, startPositionMs = null)
        val r = PlaybackRequests.fromExternal(launch, "b.mp4", 1000, folder)
        assertEquals(3, r.queue.size)
        assertEquals(1, r.startIndex)
        assertEquals("ms:2", r.start.mediaKey)
    }

    @Test fun `external title overrides only the started item`() {
        val launch = ExternalLaunch("content://media/external/video/media/2", title = "Custom", startPositionMs = null)
        val r = PlaybackRequests.fromExternal(launch, "b.mp4", 1000, folder)
        assertEquals("Custom", r.start.title)
        assertEquals("a.mp4", r.queue[0].title)
    }

    @Test fun `external uri without siblings is a single item`() {
        val launch = ExternalLaunch("content://com.example/doc/9", title = "From app", startPositionMs = 5000)
        val r = PlaybackRequests.fromExternal(launch, "doc.mkv", 321, emptyList())
        assertEquals(1, r.queue.size)
        assertEquals("From app", r.start.title)
        assertEquals("content://com.example/doc/9", r.start.uri)
        assertTrue(r.start.mediaKey.startsWith("uri:"))
    }

    @Test fun `media store uri not in siblings falls back to a single item`() {
        val launch = ExternalLaunch("content://media/external/video/media/77", title = null, startPositionMs = null)
        val r = PlaybackRequests.fromExternal(launch, "z.mp4", 10, folder)
        assertEquals(1, r.queue.size)
        assertEquals("ms:77", r.start.mediaKey)
    }

    @Test fun `blank display name falls back to the uri tail`() {
        val launch = ExternalLaunch("file:///sdcard/Movies/clip.mp4", title = null, startPositionMs = null)
        assertEquals("clip.mp4", PlaybackRequests.fromExternal(launch, "", 0, emptyList()).start.title)
    }
}
