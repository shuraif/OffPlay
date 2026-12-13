package dev.blackout.player.data

import dev.blackout.player.core.common.Clock
import dev.blackout.player.data.db.PlaybackProgressEntity
import dev.blackout.player.data.db.ProgressDao
import dev.blackout.player.data.repository.ProgressRepositoryImpl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeProgressDao : ProgressDao {
    val rows = linkedMapOf<String, PlaybackProgressEntity>()
    private val flow = MutableStateFlow<List<PlaybackProgressEntity>>(emptyList())
    override fun observeAll(): Flow<List<PlaybackProgressEntity>> = flow
    override suspend fun get(key: String) = rows[key]
    override suspend fun upsert(entity: PlaybackProgressEntity) { rows[entity.mediaKey] = entity }
    override suspend fun upsertAll(entities: List<PlaybackProgressEntity>) = entities.forEach { rows[it.mediaKey] = it }
    override suspend fun delete(keys: List<String>) { keys.forEach(rows::remove) }
}

class ProgressRepositoryWatchedTest {
    private val dao = FakeProgressDao()
    private val repo = ProgressRepositoryImpl(dao, Clock { 5_000L })

    private fun row(key: String, pos: Long = 30_000, watched: Boolean = false, played: Long = 1_000L) =
        PlaybackProgressEntity(key, pos, 100_000, watched, null, null, 0L, played, 1_000L)

    @Test fun `marking an unopened video watched creates a row so NEW clears`() = runBlocking {
        repo.setWatched(listOf("ms:1" to 60_000L), watched = true)
        val r = dao.rows.getValue("ms:1")
        assertTrue(r.watched)
        assertEquals(0L, r.positionMs)
        assertEquals(60_000L, r.durationMs)
        assertEquals("not played, so not 'last played'", 0L, r.lastPlayedAt)
    }

    @Test fun `marking watched resets the resume position but keeps history`() = runBlocking {
        dao.rows["ms:1"] = row("ms:1", pos = 40_000)
        repo.setWatched(listOf("ms:1" to 100_000L), watched = true)
        val r = dao.rows.getValue("ms:1")
        assertTrue(r.watched)
        assertEquals(0L, r.positionMs)
        assertEquals(1_000L, r.lastPlayedAt)
    }

    @Test fun `marking unwatched clears the flag and the position`() = runBlocking {
        dao.rows["ms:1"] = row("ms:1", pos = 0, watched = true)
        repo.setWatched(listOf("ms:1" to 100_000L), watched = false)
        val r = dao.rows.getValue("ms:1")
        assertFalse(r.watched)
        assertEquals(0L, r.positionMs)
    }

    @Test fun `unwatching a never opened video does not create a row`() = runBlocking {
        repo.setWatched(listOf("ms:9" to 60_000L), watched = false)
        assertNull(dao.rows["ms:9"])
    }

    @Test fun `handles several videos at once`() = runBlocking {
        dao.rows["ms:2"] = row("ms:2", watched = true)
        repo.setWatched(listOf("ms:1" to 10_000L, "ms:2" to 100_000L, "ms:3" to 20_000L), watched = false)
        assertNull(dao.rows["ms:1"])
        assertFalse(dao.rows.getValue("ms:2").watched)
        assertNull(dao.rows["ms:3"])
    }

    @Test fun `delete forgets progress only for the listed keys`() = runBlocking {
        dao.rows["ms:1"] = row("ms:1"); dao.rows["ms:2"] = row("ms:2")
        repo.delete(listOf("ms:1"))
        assertNull(dao.rows["ms:1"])
        assertNotNull(dao.rows["ms:2"])
        repo.delete(emptyList())
        assertEquals(1, dao.rows.size)
    }
}
