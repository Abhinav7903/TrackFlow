package com.trackflow.app.data.repository

import androidx.room.withTransaction
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.data.local.NowPlayingEntity
import com.trackflow.app.data.local.TrackEventEntity
import com.trackflow.app.data.local.TrackFlowDatabase
import com.trackflow.app.data.media.ArtworkStore
import com.trackflow.app.data.prefs.SettingsRepository
import com.trackflow.app.provider.NowPlayingState
import com.trackflow.app.provider.PlaybackObservation
import com.trackflow.app.provider.PlaybackReducer
import com.trackflow.app.provider.RawPlayback
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

interface PlaybackSyncTrigger {
    suspend fun onPlaybackChanged(trackChanged: Boolean, stateChanged: Boolean, metadataChanged: Boolean)
}

object NoOpPlaybackSyncTrigger : PlaybackSyncTrigger {
    override suspend fun onPlaybackChanged(trackChanged: Boolean, stateChanged: Boolean, metadataChanged: Boolean) = Unit
}

/**
 * The single writer for playback state. It commits to Room before any network
 * work is considered, so GitHub outages can never delay or drop a track.
 */
class PlaybackRepository(
    private val database: TrackFlowDatabase,
    private val settings: SettingsRepository,
    private val health: ProviderHealthRepository,
    private val artworkStore: ArtworkStore,
    private val syncTrigger: PlaybackSyncTrigger = NoOpPlaybackSyncTrigger,
) {
    private val mutex = Mutex()

    suspend fun onPlayback(raw: RawPlayback) {
        val selected = settings.selectedProviderFlow.first() ?: return
        if (selected != raw.provider) return

        mutex.withLock {
            val currentEntity = database.nowPlayingDao().get()
            val current = currentEntity?.toDomain()
            val existingArtwork = currentEntity
                ?.takeIf {
                    it.provider == raw.provider.id &&
                        it.trackKey == com.trackflow.app.provider.buildTrackKey(
                            raw.provider,
                            raw.title,
                            raw.artist,
                            raw.album,
                        )
                }
                ?.artworkLocalPath
                ?.takeIf { artworkStore.exists(it) }
            val artworkPath = existingArtwork
                ?: raw.artworkBitmap?.let { artworkStore.save(it) }

            val observation = PlaybackObservation(
                provider = raw.provider,
                title = raw.title,
                artist = raw.artist,
                album = raw.album,
                artworkUrl = raw.artworkUrl,
                artworkLocalPath = artworkPath,
                isPlaying = raw.isPlaying,
                durationMs = raw.durationMs,
                positionMs = raw.positionMs,
                observedAt = raw.observedAt,
            )
            val transition = PlaybackReducer.reduce(current, observation) ?: run {
                health.onMetadata(raw.provider)
                return@withLock
            }

            health.onMetadata(raw.provider)
            if (!transition.changed && !transition.recordPlay) return@withLock

            val limit = settings.historyLimitFlow.first()
            database.withTransaction {
                val state = transition.nowPlaying
                if (state == null) {
                    database.nowPlayingDao().clear()
                } else {
                    database.nowPlayingDao().upsert(state.toEntity())
                }
                if (transition.recordPlay && state != null) {
                    database.trackEventDao().insert(
                        TrackEventEntity(
                            id = UUID.randomUUID().toString(),
                            provider = state.provider.id,
                            trackKey = state.trackKey,
                            title = state.title,
                            artist = state.artist,
                            album = state.album,
                            artworkUrl = state.artworkUrl,
                            artworkLocalPath = state.artworkLocalPath,
                            playedAt = raw.observedAt,
                            durationMs = state.durationMs,
                            positionMs = state.positionMs,
                            syncedAt = null,
                        ),
                    )
                }
                database.syncStateDao().bumpRevision()
            }
            database.trackEventDao().trimSyncedOutsideRecentTracks(limit)

            syncTrigger.onPlaybackChanged(
                trackChanged = transition.trackChanged,
                stateChanged = transition.stateChanged,
                metadataChanged = transition.metadataChanged,
            )
        }
    }

    suspend fun onStopped(provider: MusicProvider) {
        val selected = settings.selectedProviderFlow.first() ?: return
        if (selected != provider) return
        mutex.withLock {
            val current = database.nowPlayingDao().get()?.toDomain() ?: return@withLock
            if (current.provider != provider) return@withLock
            PlaybackReducer.stopped(current, System.currentTimeMillis()) ?: return@withLock
            database.withTransaction {
                database.nowPlayingDao().clear()
                database.syncStateDao().bumpRevision()
            }
            syncTrigger.onPlaybackChanged(
                trackChanged = false,
                stateChanged = true,
                metadataChanged = false,
            )
        }
    }

    suspend fun onDetectionError(provider: MusicProvider, message: String) {
        health.onError(provider, message)
    }

    suspend fun clearNowPlaying() {
        mutex.withLock {
            database.withTransaction {
                database.nowPlayingDao().clear()
                database.syncStateDao().bumpRevision()
            }
        }
    }
}

private fun NowPlayingEntity.toDomain(): NowPlayingState = NowPlayingState(
    provider = MusicProvider.fromId(provider) ?: MusicProvider.SPOTIFY,
    trackKey = trackKey,
    title = title,
    artist = artist,
    album = album,
    artworkUrl = artworkUrl,
    artworkLocalPath = artworkLocalPath,
    isPlaying = isPlaying,
    playCounted = playCounted,
    startedAt = startedAt,
    updatedAt = updatedAt,
    durationMs = durationMs,
    positionMs = positionMs,
)

private fun NowPlayingState.toEntity(): NowPlayingEntity = NowPlayingEntity(
    provider = provider.id,
    trackKey = trackKey,
    title = title,
    artist = artist,
    album = album,
    artworkUrl = artworkUrl,
    artworkLocalPath = artworkLocalPath,
    isPlaying = isPlaying,
    playCounted = playCounted,
    startedAt = startedAt,
    updatedAt = updatedAt,
    durationMs = durationMs,
    positionMs = positionMs,
)
