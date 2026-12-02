package com.trackflow.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TrackEventEntity::class, NowPlayingEntity::class, SyncStateEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class TrackFlowDatabase : RoomDatabase() {
    abstract fun trackEventDao(): TrackEventDao
    abstract fun nowPlayingDao(): NowPlayingDao
    abstract fun syncStateDao(): SyncStateDao

    companion object {
        @Volatile
        private var instance: TrackFlowDatabase? = null

        fun get(context: Context): TrackFlowDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TrackFlowDatabase::class.java,
                    "trackflow.db",
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
