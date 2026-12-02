package com.trackflow.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackEventDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: TrackEventEntity)

    @Query(
        """
        SELECT * FROM track_events e
        WHERE e.playedAt = (
            SELECT MAX(x.playedAt) FROM track_events x WHERE x.trackKey = e.trackKey
        )
        GROUP BY e.trackKey
        ORDER BY e.playedAt DESC
        LIMIT :limit
        """,
    )
    fun observeRecentUnique(limit: Int): Flow<List<TrackEventEntity>>

    @Query(
        """
        SELECT * FROM track_events e
        WHERE (
            e.title LIKE '%' || :query || '%'
            OR IFNULL(e.artist, '') LIKE '%' || :query || '%'
            OR IFNULL(e.album, '') LIKE '%' || :query || '%'
        )
        AND e.playedAt = (
            SELECT MAX(x.playedAt) FROM track_events x WHERE x.trackKey = e.trackKey
        )
        GROUP BY e.trackKey
        ORDER BY e.playedAt DESC
        LIMIT 500
        """,
    )
    fun searchUnique(query: String): Flow<List<TrackEventEntity>>

    @Query(
        """
        SELECT * FROM track_events e
        WHERE e.playedAt = (
            SELECT MAX(x.playedAt) FROM track_events x WHERE x.trackKey = e.trackKey
        )
        GROUP BY e.trackKey
        ORDER BY e.playedAt DESC
        LIMIT :limit
        """,
    )
    suspend fun getRecentUnique(limit: Int): List<TrackEventEntity>

    @Query(
        """
        SELECT * FROM track_events e
        WHERE e.syncedAt IS NULL
          AND e.playedAt = (
              SELECT MAX(x.playedAt) FROM track_events x
              WHERE x.trackKey = e.trackKey AND x.syncedAt IS NULL
          )
        GROUP BY e.trackKey
        ORDER BY e.playedAt DESC
        LIMIT 500
        """,
    )
    suspend fun getPendingUnique(): List<TrackEventEntity>

    @Query("SELECT * FROM track_events WHERE syncedAt IS NULL ORDER BY playedAt ASC LIMIT :limit")
    suspend fun getPendingEvents(limit: Int = 500): List<TrackEventEntity>

    @Query("SELECT id FROM track_events WHERE syncedAt IS NULL")
    suspend fun getPendingIds(): List<String>

    @Query("SELECT COUNT(*) FROM track_events WHERE syncedAt IS NULL")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM track_events WHERE syncedAt IS NULL")
    suspend fun pendingCount(): Int

    @Query("SELECT MAX(playedAt) FROM track_events WHERE provider = :provider")
    fun observeLastEventAt(provider: String): Flow<Long?>

    @Query("SELECT MAX(playedAt) FROM track_events WHERE provider = :provider")
    suspend fun lastEventAt(provider: String): Long?

    @Query("SELECT COUNT(*) FROM track_events")
    fun observeTotalCount(): Flow<Int>

    @Query("UPDATE track_events SET syncedAt = :now WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>, now: Long)

    @Query("UPDATE track_events SET artworkUrl = :url WHERE artworkLocalPath = :localPath AND artworkUrl IS NULL")
    suspend fun setArtworkUrlByLocalPath(localPath: String, url: String)

    @Query(
        """
        DELETE FROM track_events
        WHERE syncedAt IS NOT NULL
          AND id NOT IN (
              SELECT id FROM track_events
              WHERE syncedAt IS NOT NULL
              GROUP BY trackKey
              ORDER BY MAX(playedAt) DESC
              LIMIT :limit
          )
        """,
    )
    suspend fun trimSyncedToUniqueLimit(limit: Int)

    @Query(
        """
        DELETE FROM track_events
        WHERE syncedAt IS NOT NULL
          AND trackKey NOT IN (
              SELECT trackKey FROM track_events
              GROUP BY trackKey
              ORDER BY MAX(playedAt) DESC
              LIMIT :limit
          )
        """,
    )
    suspend fun trimSyncedOutsideRecentTracks(limit: Int)

    @Query("DELETE FROM track_events")
    suspend fun deleteAll()

    @Query("SELECT * FROM track_events ORDER BY playedAt DESC LIMIT :limit")
    suspend fun getAll(limit: Int = 1_000): List<TrackEventEntity>
}
