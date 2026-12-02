package com.trackflow.app.provider

import com.trackflow.app.core.MusicProvider

fun normalizeKeyPart(value: String?): String =
    value.orEmpty()
        .trim()
        .lowercase()
        .replace(Regex("\\s+"), " ")

fun buildTrackKey(provider: MusicProvider, title: String, artist: String?, album: String?): String =
    listOf(provider.id, normalizeKeyPart(title), normalizeKeyPart(artist), normalizeKeyPart(album))
        .joinToString("|")

data class NowPlayingState(
    val provider: MusicProvider,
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
)

data class PlaybackObservation(
    val provider: MusicProvider,
    val title: String,
    val artist: String?,
    val album: String?,
    val artworkUrl: String?,
    val artworkLocalPath: String?,
    val isPlaying: Boolean,
    val durationMs: Long?,
    val positionMs: Long?,
    val observedAt: Long,
) {
    val trackKey: String = buildTrackKey(provider, title, artist, album)
}

data class PlaybackTransition(
    val nowPlaying: NowPlayingState?,
    val recordPlay: Boolean,
    val trackChanged: Boolean,
    val stateChanged: Boolean,
    val metadataChanged: Boolean,
    val cleared: Boolean,
) {
    val changed: Boolean get() = trackChanged || stateChanged || metadataChanged || cleared
}

/**
 * Pure playback state machine. A notification refresh for the same track is
 * deliberately not a new play. A track is recorded once per real stop/start
 * session, and paused tracks are resumed without creating a duplicate record.
 */
object PlaybackReducer {

    fun reduce(current: NowPlayingState?, observation: PlaybackObservation): PlaybackTransition? {
        val title = observation.title.trim()
        if (title.isBlank()) return null
        val key = buildTrackKey(observation.provider, title, observation.artist, observation.album)

        if (current == null || current.provider != observation.provider) {
            val state = NowPlayingState(
                provider = observation.provider,
                trackKey = key,
                title = title,
                artist = observation.artist?.trim()?.takeIf { it.isNotBlank() },
                album = observation.album?.trim()?.takeIf { it.isNotBlank() },
                artworkUrl = observation.artworkUrl,
                artworkLocalPath = observation.artworkLocalPath,
                isPlaying = observation.isPlaying,
                playCounted = observation.isPlaying,
                startedAt = observation.observedAt,
                updatedAt = observation.observedAt,
                durationMs = observation.durationMs,
                positionMs = observation.positionMs,
            )
            return PlaybackTransition(
                nowPlaying = state,
                recordPlay = observation.isPlaying,
                trackChanged = true,
                stateChanged = observation.isPlaying,
                metadataChanged = false,
                cleared = false,
            )
        }

        if (current.trackKey != key) {
            val state = current.copy(
                trackKey = key,
                provider = observation.provider,
                title = title,
                artist = observation.artist?.trim()?.takeIf { it.isNotBlank() },
                album = observation.album?.trim()?.takeIf { it.isNotBlank() },
                // A new track must never inherit the previous track's cover.
                // Artwork may arrive on a later metadata callback; that updates
                // the same track through the branch below.
                artworkUrl = observation.artworkUrl,
                artworkLocalPath = observation.artworkLocalPath,
                isPlaying = observation.isPlaying,
                playCounted = observation.isPlaying,
                startedAt = observation.observedAt,
                updatedAt = observation.observedAt,
                durationMs = observation.durationMs,
                positionMs = observation.positionMs,
            )
            return PlaybackTransition(
                nowPlaying = state,
                recordPlay = observation.isPlaying,
                trackChanged = true,
                stateChanged = true,
                metadataChanged = false,
                cleared = false,
            )
        }

        val becamePlaying = observation.isPlaying && !current.isPlaying
        val shouldCountFirstPlay = observation.isPlaying && !current.playCounted
        val stateChanged = current.isPlaying != observation.isPlaying
        val metadataChanged =
            current.title != title ||
                current.artist != observation.artist?.trim()?.takeIf { it.isNotBlank() } ||
                current.album != observation.album?.trim()?.takeIf { it.isNotBlank() } ||
                (observation.artworkUrl != null && current.artworkUrl != observation.artworkUrl) ||
                (observation.artworkLocalPath != null && current.artworkLocalPath != observation.artworkLocalPath)

        val state = current.copy(
            title = title,
            artist = observation.artist?.trim()?.takeIf { it.isNotBlank() } ?: current.artist,
            album = observation.album?.trim()?.takeIf { it.isNotBlank() } ?: current.album,
            artworkUrl = observation.artworkUrl ?: current.artworkUrl,
            artworkLocalPath = observation.artworkLocalPath ?: current.artworkLocalPath,
            isPlaying = observation.isPlaying,
            playCounted = current.playCounted || observation.isPlaying,
            updatedAt = observation.observedAt,
            durationMs = observation.durationMs ?: current.durationMs,
            positionMs = observation.positionMs ?: current.positionMs,
        )

        return PlaybackTransition(
            nowPlaying = state,
            recordPlay = shouldCountFirstPlay,
            trackChanged = false,
            stateChanged = stateChanged || shouldCountFirstPlay || becamePlaying,
            metadataChanged = metadataChanged,
            cleared = false,
        )
    }

    fun stopped(current: NowPlayingState?, observedAt: Long): PlaybackTransition? {
        if (current == null) return null
        return PlaybackTransition(
            nowPlaying = null,
            recordPlay = false,
            trackChanged = false,
            stateChanged = true,
            metadataChanged = false,
            cleared = true,
        )
    }
}
