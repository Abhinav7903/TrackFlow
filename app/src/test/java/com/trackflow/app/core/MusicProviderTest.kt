package com.trackflow.app.core

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MusicProviderTest {

    @Test
    fun `exactly three providers are supported`() {
        assertThat(MusicProvider.entries).hasSize(3)
        assertThat(MusicProvider.packageNames).containsExactly(
            "com.spotify.music",
            "com.apple.android.music",
            "com.google.android.apps.youtube.music",
        )
    }

    @Test
    fun `package resolution is exact and case sensitive`() {
        assertThat(MusicProvider.fromPackage("com.spotify.music")).isEqualTo(MusicProvider.SPOTIFY)
        assertThat(MusicProvider.fromPackage("com.apple.android.music")).isEqualTo(MusicProvider.APPLE_MUSIC)
        assertThat(
            MusicProvider.fromPackage("com.google.android.apps.youtube.music"),
        ).isEqualTo(MusicProvider.YOUTUBE_MUSIC)
        assertThat(MusicProvider.fromPackage("com.spotify.music.debug")).isNull()
        assertThat(MusicProvider.fromPackage("COM.SPOTIFY.MUSIC")).isNull()
        assertThat(MusicProvider.fromPackage("com.spotify.music ")).isNull()
        assertThat(MusicProvider.fromPackage(null)).isNull()
    }

    @Test
    fun `id resolution is tolerant of storage casing`() {
        assertThat(MusicProvider.fromId("spotify")).isEqualTo(MusicProvider.SPOTIFY)
        assertThat(MusicProvider.fromId("APPLE_MUSIC")).isEqualTo(MusicProvider.APPLE_MUSIC)
        assertThat(MusicProvider.fromId("youtube_music")).isEqualTo(MusicProvider.YOUTUBE_MUSIC)
        assertThat(MusicProvider.fromId("soundcloud")).isNull()
    }

    @Test
    fun `ids and packages are unique`() {
        assertThat(MusicProvider.entries.map { it.id }.toSet()).hasSize(3)
        assertThat(MusicProvider.entries.map { it.packageName }.toSet()).hasSize(3)
    }
}
