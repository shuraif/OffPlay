package dev.blackout.player.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [PlaybackProgressEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class PlayerDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao

    companion object {
        const val NAME = "player.db"
    }
}
