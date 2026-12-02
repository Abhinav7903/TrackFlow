package com.trackflow.app.data.repository

import com.trackflow.app.data.local.TrackFlowDatabase
import com.trackflow.app.data.media.ArtworkStore
import com.trackflow.app.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class HistoryRepository(
    private val database: TrackFlowDatabase,
    private val settings: SettingsRepository,
    private val artworkStore: ArtworkStore,
) {
    fun recent(limit: Int): Flow<List<TrackEventEntityView>> =
        database.trackEventDao().observeRecentUnique(limit).mapToView()

    fun search(query: String): Flow<List<TrackEventEntityView>> =
        if (query.isBlank()) {
            recent(100)
        } else {
            database.trackEventDao().searchUnique(query.trim()).mapToView()
        }

    fun observeTotalCount(): Flow<Int> = database.trackEventDao().observeTotalCount()

    suspend fun clearHistory() {
        database.trackEventDao().deleteAll()
        if (database.nowPlayingDao().count() == 0) {
            artworkStore.clearAll()
        }
        database.syncStateDao().bumpRevision()
    }

    suspend fun updateHistoryLimit(limit: Int) {
        settings.setHistoryLimit(limit)
        database.trackEventDao().trimSyncedOutsideRecentTracks(limit)
    }

    suspend fun currentLimit(): Int = settings.historyLimitFlow.first()

    private fun Flow<List<com.trackflow.app.data.local.TrackEventEntity>>.mapToView():
        Flow<List<TrackEventEntityView>> = map { events ->
        events.map { TrackEventEntityView.from(it) }
    }
}

data class TrackEventEntityView(
    val id: String,
    val provider: String,
    val trackKey: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val artworkUrl: String?,
    val artworkLocalPath: String?,
    val playedAt: Long,
    val synced: Boolean,
) {
    companion object {
        fun from(entity: com.trackflow.app.data.local.TrackEventEntity) = TrackEventEntityView(
            id = entity.id,
            provider = entity.provider,
            trackKey = entity.trackKey,
            title = entity.title,
            artist = entity.artist,
            album = entity.album,
            artworkUrl = entity.artworkUrl,
            artworkLocalPath = entity.artworkLocalPath,
            playedAt = entity.playedAt,
            synced = entity.syncedAt != null,
        )
    }
}
