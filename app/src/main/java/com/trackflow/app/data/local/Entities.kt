package com.trackflow.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "track_events",
    indices = [
        Index("playedAt"),
        Index("syncedAt"),
        Index("trackKey"),
        Index("provider"),
    ],
)
data class TrackEventEntity(
    @PrimaryKey val id: String,
    val provider: String,
    val trackKey: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val artworkUrl: String?,
    val artworkLocalPath: String?,
    val playedAt: Long,
    val durationMs: Long?,
    val positionMs: Long?,
    val syncedAt: Long? = null,
)

@Entity(tableName = "now_playing")
data class NowPlayingEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val provider: String,
    val trackKey: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val artworkUrl: String?,
    val artworkLocalPath: String?,
    val isPlaying: Boolean,
    val playCounted: Boolean,
    val startedAt: Long,
    val updatedAt: Long,
    val durationMs: Long?,
    val positionMs: Long?,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val lastAttemptAt: Long? = null,
    val lastSuccessAt: Long? = null,
    val lastCommitSha: String? = null,
    val lastCommitUrl: String? = null,
    val lastCommitMessage: String? = null,
    val lastError: String? = null,
    val consecutiveFailures: Int = 0,
    val nextRetryAt: Long? = null,
    val nextScheduledAt: Long? = null,
    val lastPublishedHash: String? = null,
    val lockOwner: String? = null,
    val lockAcquiredAt: Long? = null,
    val revision: Long = 0,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
