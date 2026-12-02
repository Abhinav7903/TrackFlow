package com.trackflow.app.provider

import com.google.common.truth.Truth.assertThat
import com.trackflow.app.core.MusicProvider
import org.junit.Test

class PlaybackReducerTest {

    private fun observation(
        title: String = "Midnight City",
        artist: String = "M83",
        album: String = "Hurry Up, We're Dreaming",
        isPlaying: Boolean = true,
        observedAt: Long = 1_000L,
        durationMs: Long? = 240_000L,
        positionMs: Long? = 0L,
        artworkUrl: String? = "https://i.scdn.co/image/abc",
        artworkLocalPath: String? = null,
    ) = PlaybackObservation(
        provider = MusicProvider.SPOTIFY,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        artworkLocalPath = artworkLocalPath,
        isPlaying = isPlaying,
        durationMs = durationMs,
        positionMs = positionMs,
        observedAt = observedAt,
    )

    @Test
    fun `first observation records one play`() {
        val transition = PlaybackReducer.reduce(null, observation())!!
        assertThat(transition.trackChanged).isTrue()
        assertThat(transition.recordPlay).isTrue()
        assertThat(transition.nowPlaying!!.playCounted).isTrue()
        assertThat(transition.nowPlaying!!.startedAt).isEqualTo(1_000L)
    }

    @Test
    fun `paused first observation does not count a play`() {
        val transition = PlaybackReducer.reduce(null, observation(isPlaying = false))!!
        assertThat(transition.recordPlay).isFalse()
        assertThat(transition.nowPlaying!!.playCounted).isFalse()
    }

    @Test
    fun `notification refresh for the same track is not a duplicate`() {
        val first = PlaybackReducer.reduce(null, observation(observedAt = 1_000L))!!
        val refreshed = PlaybackReducer.reduce(
            first.nowPlaying,
            observation(observedAt = 2_500L, positionMs = 1_500L),
        )!!
        assertThat(refreshed.recordPlay).isFalse()
        assertThat(refreshed.trackChanged).isFalse()
        assertThat(refreshed.changed).isFalse()
        assertThat(refreshed.nowPlaying!!.startedAt).isEqualTo(1_000L)
    }

    @Test
    fun `pause and resume does not duplicate the play`() {
        val first = PlaybackReducer.reduce(null, observation())!!
        val paused = PlaybackReducer.reduce(
            first.nowPlaying,
            observation(isPlaying = false, observedAt = 2_000L),
        )!!
        assertThat(paused.recordPlay).isFalse()
        assertThat(paused.stateChanged).isTrue()
        assertThat(paused.nowPlaying!!.playCounted).isTrue()

        val resumed = PlaybackReducer.reduce(
            paused.nowPlaying,
            observation(isPlaying = true, observedAt = 3_000L),
        )!!
        assertThat(resumed.recordPlay).isFalse()
        assertThat(resumed.stateChanged).isTrue()
        assertThat(resumed.nowPlaying!!.playCounted).isTrue()
    }

    @Test
    fun `a real track change records the new track`() {
        val first = PlaybackReducer.reduce(null, observation())!!
        val next = PlaybackReducer.reduce(
            first.nowPlaying,
            observation(title = "Outro", artist = "M83", observedAt = 5_000L),
        )!!
        assertThat(next.trackChanged).isTrue()
        assertThat(next.recordPlay).isTrue()
        assertThat(next.nowPlaying!!.startedAt).isEqualTo(5_000L)
    }

    @Test
    fun `a track change never inherits the previous artwork`() {
        val first = PlaybackReducer.reduce(
            null,
            observation(
                artworkUrl = "https://i.scdn.co/image/old",
                artworkLocalPath = "/artwork/old.png",
            ),
        )!!
        val next = PlaybackReducer.reduce(
            first.nowPlaying,
            observation(
                title = "Outro",
                artworkUrl = null,
                artworkLocalPath = null,
                observedAt = 5_000L,
            ),
        )!!

        assertThat(next.trackChanged).isTrue()
        assertThat(next.nowPlaying!!.artworkUrl).isNull()
        assertThat(next.nowPlaying!!.artworkLocalPath).isNull()
    }

    @Test
    fun `artwork arriving later updates the same track`() {
        val first = PlaybackReducer.reduce(
            null,
            observation(
                title = "Outro",
                artworkUrl = null,
                artworkLocalPath = null,
            ),
        )!!
        val updated = PlaybackReducer.reduce(
            first.nowPlaying,
            observation(
                title = "Outro",
                artworkUrl = "https://i.scdn.co/image/new",
                artworkLocalPath = "/artwork/new.png",
                observedAt = 2_000L,
            ),
        )!!

        assertThat(updated.trackChanged).isFalse()
        assertThat(updated.metadataChanged).isTrue()
        assertThat(updated.nowPlaying!!.artworkUrl).isEqualTo("https://i.scdn.co/image/new")
        assertThat(updated.nowPlaying!!.artworkLocalPath).isEqualTo("/artwork/new.png")
    }

    @Test
    fun `same track refresh keeps artwork when the provider omits it`() {
        val first = PlaybackReducer.reduce(
            null,
            observation(
                artworkUrl = "https://i.scdn.co/image/abc",
                artworkLocalPath = "/artwork/abc.png",
            ),
        )!!
        val refreshed = PlaybackReducer.reduce(
            first.nowPlaying,
            observation(
                artworkUrl = null,
                artworkLocalPath = null,
                positionMs = 1_500L,
                observedAt = 2_500L,
            ),
        )!!

        assertThat(refreshed.trackChanged).isFalse()
        assertThat(refreshed.changed).isFalse()
        assertThat(refreshed.nowPlaying!!.artworkUrl).isEqualTo("https://i.scdn.co/image/abc")
        assertThat(refreshed.nowPlaying!!.artworkLocalPath).isEqualTo("/artwork/abc.png")
    }

    @Test
    fun `a track first seen while paused is counted when it starts`() {
        val paused = PlaybackReducer.reduce(
            null,
            observation(title = "New Track", isPlaying = false, observedAt = 1_000L),
        )!!
        assertThat(paused.recordPlay).isFalse()

        val playing = PlaybackReducer.reduce(
            paused.nowPlaying,
            observation(title = "New Track", isPlaying = true, observedAt = 2_000L),
        )!!
        assertThat(playing.recordPlay).isTrue()
        assertThat(playing.nowPlaying!!.playCounted).isTrue()
    }

    @Test
    fun `provider change is a track change even with identical metadata`() {
        val spotify = PlaybackReducer.reduce(null, observation())!!
        val observationForApple = observation().copy(provider = MusicProvider.APPLE_MUSIC)
        val apple = PlaybackReducer.reduce(spotify.nowPlaying, observationForApple)!!
        assertThat(apple.trackChanged).isTrue()
        assertThat(apple.recordPlay).isTrue()
        assertThat(apple.nowPlaying!!.provider).isEqualTo(MusicProvider.APPLE_MUSIC)
    }

    @Test
    fun `blank title is ignored`() {
        assertThat(PlaybackReducer.reduce(null, observation(title = "   "))).isNull()
        val current = PlaybackReducer.reduce(null, observation())!!.nowPlaying
        assertThat(PlaybackReducer.reduce(current, observation(title = ""))).isNull()
    }

    @Test
    fun `track key normalizes whitespace and case`() {
        val a = buildTrackKey(MusicProvider.SPOTIFY, "  Midnight   City ", "M83", "Album")
        val b = buildTrackKey(MusicProvider.SPOTIFY, "midnight city", " m83 ", "album")
        assertThat(a).isEqualTo(b)
        val differentAlbum = buildTrackKey(MusicProvider.SPOTIFY, "Midnight City", "M83", "Other")
        assertThat(a).isNotEqualTo(differentAlbum)
    }

    @Test
    fun `stopped clears the now playing state`() {
        val current = PlaybackReducer.reduce(null, observation())!!.nowPlaying
        val stopped = PlaybackReducer.stopped(current, 9_000L)!!
        assertThat(stopped.nowPlaying).isNull()
        assertThat(stopped.cleared).isTrue()
        assertThat(stopped.recordPlay).isFalse()
    }
}
