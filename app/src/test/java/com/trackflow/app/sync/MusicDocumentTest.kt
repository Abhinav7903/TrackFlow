package com.trackflow.app.sync

import com.google.common.truth.Truth.assertThat
import com.trackflow.app.core.TimeFormat
import org.junit.Test
import java.time.Instant

class MusicDocumentTest {

    private val content = MusicContent(
        provider = "spotify",
        currentlyPlaying = CurrentlyPlayingJson(
            title = "Midnight City",
            artist = "M83",
            album = null,
            artwork = null,
            isPlaying = true,
            startedAt = "2023-11-14T22:13:20.123Z",
            durationMs = 240_000L,
        ),
        recentlyPlayed = listOf(
            RecentTrackJson(
                title = "Midnight City",
                artist = "M83",
                album = "Hurry Up, We're Dreaming",
                artwork = null,
                provider = "spotify",
                playedAt = "2023-11-14T22:13:20.123Z",
            ),
        ),
    )

    @Test
    fun `ISO timestamps use fixed millisecond UTC precision`() {
        assertThat(TimeFormat.isoUtc(0L)).isEqualTo("1970-01-01T00:00:00.000Z")
        assertThat(TimeFormat.isoUtc(1_700_000_000_123L)).isEqualTo("2023-11-14T22:13:20.123Z")
        assertThat(TimeFormat.isoUtc(1_700_000_000_000L)).isEqualTo("2023-11-14T22:13:20.000Z")
    }

    @Test
    fun `timestamps round-trip through Instant`() {
        val timestamp = 1_700_000_000_456L
        assertThat(Instant.parse(TimeFormat.isoUtc(timestamp)).toEpochMilli()).isEqualTo(timestamp)
    }

    @Test
    fun `document serializes the documented snake_case schema`() {
        val json = content.render("2023-11-14T22:15:00.000Z").toJson()
        assertThat(json).contains("\"schema_version\": 1")
        assertThat(json).contains("\"last_updated\": \"2023-11-14T22:15:00.000Z\"")
        assertThat(json).contains("\"provider\": \"spotify\"")
        assertThat(json).contains("\"currently_playing\"")
        assertThat(json).contains("\"recently_played\"")
        assertThat(json).contains("\"played_at\": \"2023-11-14T22:13:20.123Z\"")
        assertThat(json).contains("\"is_playing\": true")
    }

    @Test
    fun `optional null fields are omitted instead of written as null`() {
        val json = content.render("2023-11-14T22:15:00.000Z").toJson()
        assertThat(json).doesNotContain("\"album\": null")
        assertThat(json).doesNotContain("\"artwork\": null")
    }

    @Test
    fun `document parses back and semantic content is stable`() {
        val document = content.render("2023-11-14T22:15:00.000Z")
        val parsed = parseMusicDocument(document.toJson())
        assertThat(parsed.content()).isEqualTo(content)
        assertThat(parsed.schemaVersion).isEqualTo(1)
    }

    @Test
    fun `content equality ignores last_updated`() {
        val first = content.render("2023-11-14T22:15:00.000Z")
        val second = content.render("2024-01-01T00:00:00.000Z")
        assertThat(first.content()).isEqualTo(second.content())
        assertThat(first).isNotEqualTo(second)
    }

    @Test
    fun `different history is not semantically equal`() {
        val changed = content.copy(recentlyPlayed = emptyList())
        assertThat(changed).isNotEqualTo(content)
    }
}
