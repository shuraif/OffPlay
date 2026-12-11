package dev.blackout.player.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {
    @Query("SELECT * FROM playback_progress")
    fun observeAll(): Flow<List<PlaybackProgressEntity>>

    @Query("SELECT * FROM playback_progress WHERE mediaKey = :key")
    suspend fun get(key: String): PlaybackProgressEntity?

    @Upsert
    suspend fun upsert(entity: PlaybackProgressEntity)

    @Upsert
    suspend fun upsertAll(entities: List<PlaybackProgressEntity>)

    @Query("DELETE FROM playback_progress WHERE mediaKey IN (:keys)")
    suspend fun delete(keys: List<String>)
}
