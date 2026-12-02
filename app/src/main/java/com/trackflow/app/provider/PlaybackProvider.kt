package com.trackflow.app.provider

import android.graphics.Bitmap
import com.trackflow.app.core.MusicProvider

/**
 * A provider-agnostic snapshot extracted from Android's MediaSession.
 * Every field is optional because providers expose different levels of metadata.
 */
data class MediaSnapshot(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long? = null,
    val artworkUri: String? = null,
    val artworkBitmap: Bitmap? = null,
    val isPlaying: Boolean? = null,
    val positionMs: Long? = null,
    val stateKnown: Boolean = false,
)

/** Values pulled from the provider's notification, used as a fallback. */
data class NotificationPayload(
    val packageName: String,
    val title: String? = null,
    val text: String? = null,
    val subText: String? = null,
    val bigText: String? = null,
    val category: String? = null,
    val hasMediaSession: Boolean = false,
    val isOngoing: Boolean = false,
    val artworkUri: String? = null,
    val artworkBitmap: Bitmap? = null,
    val progressMax: Long? = null,
    val progress: Long? = null,
    val postedAt: Long = 0L,
)

data class RawPlayback(
    val provider: MusicProvider,
    val title: String,
    val artist: String?,
    val album: String?,
    val artworkUrl: String?,
    val artworkBitmap: Bitmap?,
    val isPlaying: Boolean,
    val durationMs: Long?,
    val positionMs: Long?,
    val observedAt: Long,
    val source: String,
)

sealed interface ProviderParseResult {
    data class Success(val playback: RawPlayback) : ProviderParseResult
    data class Unavailable(val reason: String) : ProviderParseResult
    data object NotPlayback : ProviderParseResult
}

/**
 * Each supported provider gets its own adapter. The shared base performs the
 * common MediaSession work, while subclasses own provider-specific quirks and
 * package verification. No adapter ever maps a different app's notification.
 */
abstract class PlaybackProvider {

    abstract val provider: MusicProvider

    fun parse(payload: NotificationPayload, media: MediaSnapshot?): ProviderParseResult {
        if (payload.packageName != provider.packageName) return ProviderParseResult.NotPlayback

        val isMediaNotification = payload.hasMediaSession ||
            payload.category == android.app.Notification.CATEGORY_TRANSPORT ||
            media != null
        if (!isMediaNotification) return ProviderParseResult.NotPlayback

        val title = firstNonBlank(media?.title, payload.title)?.trim()
        if (title.isNullOrBlank()) {
            return ProviderParseResult.Unavailable(
                "A media notification was found, but this provider did not expose a track title.",
            )
        }

        val artist = providerArtist(media, payload)
        val album = providerAlbum(media, payload)
        val artworkUri = media?.artworkUri ?: payload.artworkUri
        val artworkUrl = artworkUri?.trim()?.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }
        val artworkBitmap = media?.artworkBitmap ?: payload.artworkBitmap
        val isPlaying = media?.isPlaying ?: payload.isOngoing
        val duration = media?.durationMs ?: payload.progressMax?.takeIf { it > 0 }
        val position = media?.positionMs ?: payload.progress

        return ProviderParseResult.Success(
            RawPlayback(
                provider = provider,
                title = title,
                artist = artist,
                album = album,
                artworkUrl = artworkUrl,
                artworkBitmap = artworkBitmap,
                isPlaying = isPlaying,
                durationMs = duration,
                positionMs = position,
                observedAt = payload.postedAt.takeIf { it > 0 } ?: System.currentTimeMillis(),
                source = "media-session+notification",
            ),
        )
    }

    protected open fun providerArtist(media: MediaSnapshot?, payload: NotificationPayload): String? =
        firstNonBlank(media?.artist, payload.text)?.trim()

    protected open fun providerAlbum(media: MediaSnapshot?, payload: NotificationPayload): String? =
        firstNonBlank(media?.album, payload.subText)?.trim()

    protected fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }

    protected fun firstSegment(value: String?): String? =
        value?.split(" • ", " · ")
            ?.firstOrNull { it.isNotBlank() }
            ?.trim()
}

class SpotifyPlaybackProvider : PlaybackProvider() {
    override val provider = MusicProvider.SPOTIFY

    override fun providerArtist(media: MediaSnapshot?, payload: NotificationPayload): String? {
        val direct = firstNonBlank(media?.artist, payload.text)
        // Spotify occasionally formats its collapsed notification as "Artist • Album".
        return firstSegment(direct)
    }

    override fun providerAlbum(media: MediaSnapshot?, payload: NotificationPayload): String? {
        val direct = firstNonBlank(media?.album, payload.subText)
        if (!direct.isNullOrBlank()) return direct.trim()
        val text = payload.text ?: return null
        return text.split(" • ", " · ").getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }
}

class AppleMusicPlaybackProvider : PlaybackProvider() {
    override val provider = MusicProvider.APPLE_MUSIC

    override fun providerArtist(media: MediaSnapshot?, payload: NotificationPayload): String? {
        val direct = firstNonBlank(media?.artist, payload.text)
        return firstSegment(direct)
    }
}

class YouTubeMusicPlaybackProvider : PlaybackProvider() {
    override val provider = MusicProvider.YOUTUBE_MUSIC

    override fun providerArtist(media: MediaSnapshot?, payload: NotificationPayload): String? {
        // YT Music notifications use the title for the track and the text line for artist.
        return firstNonBlank(media?.artist, payload.text)?.trim()
    }
}

object PlaybackProviderFactory {
    private val providers: Map<MusicProvider, PlaybackProvider> = listOf(
        SpotifyPlaybackProvider(),
        AppleMusicPlaybackProvider(),
        YouTubeMusicPlaybackProvider(),
    ).associateBy { it.provider }

    fun get(provider: MusicProvider): PlaybackProvider =
        providers.getValue(provider)

    fun forPackage(packageName: String?): PlaybackProvider? =
        MusicProvider.fromPackage(packageName)?.let { providers[it] }

    fun all(): List<PlaybackProvider> = providers.values.toList()
}
