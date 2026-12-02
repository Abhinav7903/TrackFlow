package com.trackflow.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NowPlayingDao {
    @Query("SELECT * FROM now_playing WHERE id = 1")
    fun observe(): Flow<NowPlayingEntity?>

    @Query("SELECT * FROM now_playing WHERE id = 1")
    suspend fun get(): NowPlayingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NowPlayingEntity)

    @Query("DELETE FROM now_playing")
    suspend fun clear()

    @Query("DELETE FROM now_playing WHERE provider = :provider")
    suspend fun clearForProvider(provider: String)

    @Query("UPDATE now_playing SET artworkUrl = :url WHERE artworkLocalPath = :localPath AND artworkUrl IS NULL")
    suspend fun setArtworkUrlByLocalPath(localPath: String, url: String)

    @Query("SELECT COUNT(*) FROM now_playing")
    suspend fun count(): Int
}

@Dao
interface SyncStateDao {
    @Query("SELECT * FROM sync_state WHERE id = 1")
    fun observe(): Flow<SyncStateEntity?>

    @Query("SELECT * FROM sync_state WHERE id = 1")
    suspend fun get(): SyncStateEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefault(entity: SyncStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SyncStateEntity)

    @Query(
        """
        UPDATE sync_state
        SET lockOwner = :owner, lockAcquiredAt = :now
        WHERE id = 1 AND (lockOwner IS NULL OR lockAcquiredAt IS NULL OR lockAcquiredAt < :staleBefore)
        """,
    )
    suspend fun acquireLock(owner: String, now: Long, staleBefore: Long): Int

    @Query("UPDATE sync_state SET lockOwner = NULL, lockAcquiredAt = NULL WHERE id = 1 AND lockOwner = :owner")
    suspend fun releaseLock(owner: String)

    @Query("UPDATE sync_state SET revision = revision + 1 WHERE id = 1")
    suspend fun bumpRevision()

    @Query("UPDATE sync_state SET lastAttemptAt = :now WHERE id = 1")
    suspend fun markAttempt(now: Long)

    @Query("UPDATE sync_state SET nextScheduledAt = :nextAt WHERE id = 1")
    suspend fun setNextScheduledAt(nextAt: Long?)

    @Query("UPDATE sync_state SET nextRetryAt = :nextAt WHERE id = 1")
    suspend fun setNextRetryAt(nextAt: Long?)

    @Query(
        """
        UPDATE sync_state SET
            lastSuccessAt = :now,
            lastAttemptAt = :now,
            lastError = NULL,
            consecutiveFailures = 0,
            nextRetryAt = NULL,
            lastCommitSha = :commitSha,
            lastCommitUrl = :commitUrl,
            lastCommitMessage = :commitMessage,
            lastPublishedHash = :publishedHash
        WHERE id = 1
        """,
    )
    suspend fun markSuccess(
        now: Long,
        commitSha: String?,
        commitUrl: String?,
        commitMessage: String?,
        publishedHash: String?,
    )

    @Query(
        """
        UPDATE sync_state SET
            lastAttemptAt = :now,
            lastSuccessAt = :now,
            lastError = NULL,
            consecutiveFailures = 0,
            nextRetryAt = NULL,
            lastPublishedHash = :publishedHash
        WHERE id = 1
        """,
    )
    suspend fun markSuccessNoCommit(now: Long, publishedHash: String?)

    @Query(
        """
        UPDATE sync_state SET
            lastAttemptAt = :now,
            lastError = :error,
            consecutiveFailures = consecutiveFailures + 1,
            nextRetryAt = :nextRetryAt
        WHERE id = 1
        """,
    )
    suspend fun markFailure(now: Long, error: String, nextRetryAt: Long?)
}
