package com.trackflow.app.core

/**
 * The music providers TrackFlow supports explicitly.
 *
 * The package names are the only packages TrackFlow will ever read notifications from.
 * They are stable, published Android application IDs.
 */
enum class MusicProvider(
    val id: String,
    val displayName: String,
    val packageName: String,
    val shortDescription: String,
    val brandColor: Long,
) {
    SPOTIFY(
        id = "spotify",
        displayName = "Spotify",
        packageName = "com.spotify.music",
        shortDescription = "Streaming · podcasts · curated playlists",
        brandColor = 0xFF1DB954,
    ),
    APPLE_MUSIC(
        id = "apple_music",
        displayName = "Apple Music",
        packageName = "com.apple.android.music",
        shortDescription = "Lossless library · spatial audio · radio",
        brandColor = 0xFFFA243C,
    ),
    YOUTUBE_MUSIC(
        id = "youtube_music",
        displayName = "YouTube Music",
        packageName = "com.google.android.apps.youtube.music",
        shortDescription = "Videos · live sessions · deep catalogue",
        brandColor = 0xFFFF0033,
    ),
    ;

    val logoAsset: String
        get() = "file:///android_asset/providers/$id.svg"

    companion object {
        fun fromId(value: String?): MusicProvider? =
            entries.firstOrNull { it.id.equals(value, ignoreCase = true) }

        fun fromPackage(packageName: String?): MusicProvider? =
            entries.firstOrNull { it.packageName == packageName }

        val packageNames: Set<String> = entries.map { it.packageName }.toSet()
    }
}

enum class ProviderStatus {
    NOT_INSTALLED,
    INSTALLED,
    PERMISSION_REQUIRED,
    WAITING_FOR_PLAYBACK,
    DETECTING_PLAYBACK,
    CONNECTED,
    ERROR,
    ;

    val isHealthy: Boolean
        get() = this == INSTALLED || this == WAITING_FOR_PLAYBACK ||
            this == DETECTING_PLAYBACK || this == CONNECTED
}

/**
 * Pure status calculation, kept outside Compose/Android so it can be unit tested.
 */
data class ProviderStatusInput(
    val installed: Boolean,
    val notificationAccessGranted: Boolean,
    val selected: Boolean,
    val hasCurrentTrack: Boolean,
    val isPlaying: Boolean,
    val hasRecentMetadata: Boolean,
    val serviceConnected: Boolean,
    val errorMessage: String? = null,
) {
    fun resolve(): ProviderStatusState = ProviderStatusResolver.resolve(this)
}

data class ProviderStatusState(
    val status: ProviderStatus,
    val title: String,
    val detail: String,
)

object ProviderStatusResolver {
    fun resolve(input: ProviderStatusInput): ProviderStatusState = when {
        !input.installed -> ProviderStatusState(
            ProviderStatus.NOT_INSTALLED,
            "Not installed",
            "Install this provider on your phone to use it with TrackFlow.",
        )
        input.errorMessage != null -> ProviderStatusState(
            ProviderStatus.ERROR,
            "Detection error",
            input.errorMessage,
        )
        !input.selected -> ProviderStatusState(
            ProviderStatus.INSTALLED,
            "Installed",
            "Available. Select this provider to start monitoring.",
        )
        !input.notificationAccessGranted -> ProviderStatusState(
            ProviderStatus.PERMISSION_REQUIRED,
            "Permission required",
            "Grant notification access so TrackFlow can read playback metadata.",
        )
        input.hasCurrentTrack && input.isPlaying -> ProviderStatusState(
            ProviderStatus.CONNECTED,
            "Connected",
            "Receiving live playback metadata.",
        )
        input.hasCurrentTrack -> ProviderStatusState(
            ProviderStatus.DETECTING_PLAYBACK,
            "Playback detected",
            "Metadata received. Playback is currently paused.",
        )
        input.hasRecentMetadata -> ProviderStatusState(
            ProviderStatus.DETECTING_PLAYBACK,
            "Ready and listening",
            "Recent metadata was detected. Play a track to see it live.",
        )
        input.serviceConnected -> ProviderStatusState(
            ProviderStatus.WAITING_FOR_PLAYBACK,
            "Waiting for playback",
            "Notification access is active. Start playing in this provider.",
        )
        else -> ProviderStatusState(
            ProviderStatus.WAITING_FOR_PLAYBACK,
            "Waiting for playback",
            "Start playing a track in this provider to verify detection.",
        )
    }
}
