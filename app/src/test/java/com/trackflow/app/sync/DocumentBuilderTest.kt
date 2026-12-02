package com.trackflow.app.sync

import com.google.common.truth.Truth.assertThat
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.core.TimeFormat
import com.trackflow.app.data.local.NowPlayingEntity
import com.trackflow.app.data.local.TrackEventEntity
import com.trackflow.app.provider.buildTrackKey
import org.junit.Test

class DocumentBuilderTest {

    private val provider = MusicProvider.APPLE_MUSIC
    private val title = "Tujhe Sochta Hoon"
    private val artist = "KK & Pritam"
    private val album = "Jannat 2 (Original Motion Picture Soundtrack)"
    private val staleArtwork = "https://example.com/stale.jpg"
    private val correctArtwork = "https://is1-ssl.mzstatic.com/image/thumb/correct.jpg/512x512bb.jpg"
    private val playedAt = 1_700_000_000_000L

    private fun key(title: String = this.title, album: String = this.album) =
        buildTrackKey(provider, title, artist, album)

    private fun event(
        title: String = this.title,
        album: String = this.album,
        artworkUrl: String? = correctArtwork,
        playedAt: Long = this.playedAt,
        syncedAt: Long? = null,
    ) = TrackEventEntity(
        id = "event-${title}-${playedAt}",
        provider = provider.id,
        trackKey = key(title, album),
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        artworkLocalPath = null,
        playedAt = playedAt,
        durationMs = null,
        positionMs = null,
        syncedAt = syncedAt,
    )

    private fun remote(artwork: String?) = MusicDocument(
        lastUpdated = TimeFormat.isoUtc(playedAt),
        recentlyPlayed = listOf(
            RecentTrackJson(
                title = title,
                artist = artist,
                album = album,
                artwork = artwork,
                provider = provider.id,
                playedAt = TimeFormat.isoUtc(playedAt - 1_000L),
            ),
        ),
    )

    @Test
    fun `a fresh local play overrides stale artwork already published on GitHub`() {
        val content = DocumentBuilder.buildContent(
            selectedProvider = provider,
            nowPlaying = null,
            recent = emptyList(),
            pending = listOf(event()),
            remote = remote(staleArtwork),
            historyLimit = 10,
        )

        assertThat(content.recentlyPlayed).hasSize(1)
        assertThat(content.recentlyPlayed.single().artwork).isEqualTo(correctArtwork)
    }

    @Test
    fun `currently playing falls back to the same track's published artwork`() {
        val nowPlaying = NowPlayingEntity(
            provider = provider.id,
            trackKey = key(),
            title = title,
            artist = artist,
            album = album,
            artworkUrl = null,
            artworkLocalPath = null,
            isPlaying = true,
            playCounted = true,
            startedAt = playedAt,
            updatedAt = playedAt,
            durationMs = null,
            positionMs = null,
        )
        val content = DocumentBuilder.buildContent(
            selectedProvider = provider,
            nowPlaying = nowPlaying,
            recent = listOf(event(syncedAt = playedAt + 1)),
            pending = emptyList(),
            remote = null,
            historyLimit = 10,
        )

        assertThat(content.currentlyPlaying?.title).isEqualTo(title)
        assertThat(content.currentlyPlaying?.artwork).isEqualTo(correctArtwork)
    }

    @Test
    fun `different tracks are not merged just because they share a title`() {
        val original = event(album = "Original Album", artworkUrl = staleArtwork)
        val next = event(album = "Other Album", artworkUrl = correctArtwork, playedAt = playedAt + 1_000L)
        val content = DocumentBuilder.buildContent(
            selectedProvider = provider,
            nowPlaying = null,
            recent = listOf(original),
            pending = listOf(next),
            remote = null,
            historyLimit = 10,
        )

        assertThat(content.recentlyPlayed).hasSize(2)
        assertThat(content.recentlyPlayed.map { it.artwork }).containsExactly(staleArtwork, correctArtwork)
    }

    @Test
    fun `history limit trims synced entries but never drops a pending play`() {
        val synced = listOf(
            event(title = "Oldest", playedAt = playedAt - 3_000L, syncedAt = playedAt),
            event(title = "Middle", playedAt = playedAt - 2_000L, syncedAt = playedAt),
            event(title = "Newer", playedAt = playedAt - 1_000L, syncedAt = playedAt),
        )
        val pending = event(title = "Newest", playedAt = playedAt)

        val content = DocumentBuilder.buildContent(
            selectedProvider = provider,
            nowPlaying = null,
            recent = synced,
            pending = listOf(pending),
            remote = null,
            historyLimit = 2,
        )

        assertThat(content.recentlyPlayed.map { it.title })
            .containsExactly("Newest", "Newer")
            .inOrder()
    }

    @Test
    fun `published entries are ordered newest first`() {
        val content = DocumentBuilder.buildContent(
            selectedProvider = provider,
            nowPlaying = null,
            recent = listOf(
                event(title = "B", playedAt = playedAt - 1_000L),
                event(title = "A", playedAt = playedAt - 2_000L),
                event(title = "C", playedAt = playedAt),
            ),
            pending = emptyList(),
            remote = null,
            historyLimit = 10,
        )

        assertThat(content.recentlyPlayed.map { it.title })
            .containsExactly("C", "B", "A")
            .inOrder()
    }

    @Test
    fun `now playing from a different provider is omitted`() {
        val nowPlaying = NowPlayingEntity(
            provider = MusicProvider.SPOTIFY.id,
            trackKey = key(),
            title = title,
            artist = artist,
            album = album,
            artworkUrl = correctArtwork,
            artworkLocalPath = null,
            isPlaying = true,
            playCounted = true,
            startedAt = playedAt,
            updatedAt = playedAt,
            durationMs = null,
            positionMs = null,
        )

        val content = DocumentBuilder.buildContent(
            selectedProvider = MusicProvider.APPLE_MUSIC,
            nowPlaying = nowPlaying,
            recent = emptyList(),
            pending = emptyList(),
            remote = null,
            historyLimit = 10,
        )

        assertThat(content.currentlyPlaying).isNull()
    }

    @Test
    fun `a non-positive history limit is treated as one entry`() {
        val content = DocumentBuilder.buildContent(
            selectedProvider = provider,
            nowPlaying = null,
            recent = listOf(
                event(title = "A", playedAt = playedAt - 1_000L),
                event(title = "B", playedAt = playedAt),
            ),
            pending = emptyList(),
            remote = null,
            historyLimit = 0,
        )

        assertThat(content.recentlyPlayed).hasSize(1)
        assertThat(content.recentlyPlayed.single().title).isEqualTo("B")
    }
}
