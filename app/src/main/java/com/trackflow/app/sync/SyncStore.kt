package com.trackflow.app.sync

import androidx.room.withTransaction
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.data.local.NowPlayingEntity
import com.trackflow.app.data.local.SyncStateEntity
import com.trackflow.app.data.local.TrackEventEntity
import com.trackflow.app.data.local.TrackFlowDatabase

data class SyncSnapshot(
    val nowPlaying: NowPlayingEntity?,
    val recent: List<TrackEventEntity>,
    val pending: List<TrackEventEntity>,
    val pendingEventIds: List<String>,
    val revision: Long,
)

interface SyncStore {
    suspend fun ensureState()
    suspend fun state(): SyncStateEntity
    suspend fun acquireLock(owner: String, now: Long, staleBefore: Long): Boolean
    suspend fun releaseLock(owner: String)
    suspend fun snapshot(provider: MusicProvider?, historyLimit: Int): SyncSnapshot
    suspend fun markEventsSynced(ids: List<String>, now: Long)
    suspend fun setArtworkUrl(localPath: String, url: String)
    suspend fun recordAttempt(now: Long)
    suspend fun recordSuccess(
        now: Long,
        commitSha: String?,
        commitUrl: String?,
        commitMessage: String?,
        publishedHash: String?,
        committed: Boolean,
    )
    suspend fun recordFailure(now: Long, message: String, nextRetryAt: Long?)
    suspend fun setNextScheduledAt(at: Long?)
    suspend fun setNextRetryAt(at: Long?)
    suspend fun trim(historyLimit: Int)
    suspend fun pendingCount(): Int
}

class RoomSyncStore(private val database: TrackFlowDatabase) : SyncStore {

    private val syncDao get() = database.syncStateDao()
    private val events get() = database.trackEventDao()

    override suspend fun ensureState() {
        syncDao.insertDefault(SyncStateEntity())
    }

    override suspend fun state(): SyncStateEntity {
        ensureState()
        return syncDao.get() ?: SyncStateEntity()
    }

    override suspend fun acquireLock(owner: String, now: Long, staleBefore: Long): Boolean {
        ensureState()
        return syncDao.acquireLock(owner, now, staleBefore) == 1
    }

    override suspend fun releaseLock(owner: String) = syncDao.releaseLock(owner)

    override suspend fun snapshot(provider: MusicProvider?, historyLimit: Int): SyncSnapshot =
        database.withTransaction {
            ensureState()
            val state = syncDao.get() ?: SyncStateEntity()
            SyncSnapshot(
                nowPlaying = database.nowPlayingDao().get(),
                recent = events.getRecentUnique(historyLimit),
                pending = events.getPendingUnique(),
                pendingEventIds = events.getPendingIds(),
                revision = state.revision,
            )
        }

    override suspend fun markEventsSynced(ids: List<String>, now: Long) {
        if (ids.isEmpty()) return
        database.withTransaction {
            ids.chunked(500).forEach { chunk -> events.markSynced(chunk, now) }
        }
    }

    override suspend fun setArtworkUrl(localPath: String, url: String) {
        database.withTransaction {
            events.setArtworkUrlByLocalPath(localPath, url)
            database.nowPlayingDao().setArtworkUrlByLocalPath(localPath, url)
        }
    }

    override suspend fun recordAttempt(now: Long) = syncDao.markAttempt(now)

    override suspend fun recordSuccess(
        now: Long,
        commitSha: String?,
        commitUrl: String?,
        commitMessage: String?,
        publishedHash: String?,
        committed: Boolean,
    ) {
        if (committed) {
            syncDao.markSuccess(now, commitSha, commitUrl, commitMessage, publishedHash)
        } else {
            syncDao.markSuccessNoCommit(now, publishedHash)
        }
    }

    override suspend fun recordFailure(now: Long, message: String, nextRetryAt: Long?) =
        syncDao.markFailure(now, message, nextRetryAt)

    override suspend fun setNextScheduledAt(at: Long?) = syncDao.setNextScheduledAt(at)

    override suspend fun setNextRetryAt(at: Long?) = syncDao.setNextRetryAt(at)

    override suspend fun trim(historyLimit: Int) =
        events.trimSyncedOutsideRecentTracks(historyLimit)

    override suspend fun pendingCount(): Int = events.pendingCount()
}
