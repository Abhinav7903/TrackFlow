package com.trackflow.app.provider

import android.app.Notification
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.Bundle
import com.trackflow.app.core.MusicProvider

/**
 * Reads public notification extras and the public MediaSession token.
 * This is the same accessible surface a media controller or notification
 * listener is allowed to use; no private APIs, cookies or DRM are involved.
 */
object MediaSessionExtractor {

    fun fromNotification(notification: Notification, packageName: String): NotificationPayload {
        val extras: Bundle = notification.extras ?: Bundle.EMPTY
        // Some OEMs (seen on ColorOS) store an Icon instead of a Bitmap in the
        // large-icon extras. Never cast blindly: missing artwork is optional.
        val mediaToken = extras.get(Notification.EXTRA_MEDIA_SESSION)
            as? android.media.session.MediaSession.Token
        val largeIcon = (extras.get(Notification.EXTRA_LARGE_ICON_BIG) as? Bitmap)
            ?: (extras.get(Notification.EXTRA_LARGE_ICON) as? Bitmap)
        return NotificationPayload(
            packageName = packageName,
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
            bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
            category = notification.category,
            hasMediaSession = mediaToken != null,
            isOngoing = notification.flags and Notification.FLAG_ONGOING_EVENT != 0,
            artworkBitmap = largeIcon,
            progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, -1)
                .takeIf { it > 0 }?.toLong(),
            progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
                .takeIf { it >= 0 }?.toLong(),
            postedAt = notification.`when`.takeIf { it > 0 } ?: System.currentTimeMillis(),
        )
    }

    fun mediaSessionToken(notification: Notification): android.media.session.MediaSession.Token? =
        notification.extras?.get(Notification.EXTRA_MEDIA_SESSION)
            as? android.media.session.MediaSession.Token

    fun fromController(controller: MediaController): MediaSnapshot {
        val metadata: MediaMetadata? = controller.metadata
        val state: PlaybackState? = controller.playbackState
        val artUri = metadata?.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
        val artBitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
        return MediaSnapshot(
            title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
            album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM),
            durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)
                ?.takeIf { it > 0 },
            artworkUri = artUri,
            artworkBitmap = artBitmap,
            isPlaying = state?.let {
                it.state == PlaybackState.STATE_PLAYING ||
                    it.state == PlaybackState.STATE_BUFFERING
            },
            positionMs = state?.position?.takeIf { it >= 0 },
            stateKnown = state != null,
        )
    }

    fun isStopped(state: PlaybackState?): Boolean =
        state == null ||
            state.state == PlaybackState.STATE_STOPPED ||
            state.state == PlaybackState.STATE_NONE ||
            state.state == PlaybackState.STATE_ERROR

    fun isPlaying(state: PlaybackState?): Boolean =
        state?.state == PlaybackState.STATE_PLAYING

    fun providerFor(packageName: String?): MusicProvider? = MusicProvider.fromPackage(packageName)
}
