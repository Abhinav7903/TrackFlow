package com.trackflow.app.sync

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class MusicDocument(
    @SerialName("schema_version") val schemaVersion: Int = 1,
    @SerialName("last_updated") val lastUpdated: String,
    val provider: String? = null,
    @SerialName("currently_playing") val currentlyPlaying: CurrentlyPlayingJson? = null,
    @SerialName("recently_played") val recentlyPlayed: List<RecentTrackJson> = emptyList(),
)

@Serializable
data class CurrentlyPlayingJson(
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val artwork: String? = null,
    @SerialName("is_playing") val isPlaying: Boolean,
    @SerialName("started_at") val startedAt: String,
    @SerialName("duration_ms") val durationMs: Long? = null,
)

@Serializable
data class RecentTrackJson(
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val artwork: String? = null,
    val provider: String,
    @SerialName("played_at") val playedAt: String,
)

/** The semantic content of a document; excludes the volatile last_updated field. */
data class MusicContent(
    val provider: String?,
    val currentlyPlaying: CurrentlyPlayingJson?,
    val recentlyPlayed: List<RecentTrackJson>,
)

@OptIn(ExperimentalSerializationApi::class)
val TrackFlowJson: Json = Json {
    prettyPrint = true
    prettyPrintIndent = "  "
    explicitNulls = false
    encodeDefaults = true
    ignoreUnknownKeys = true
    isLenient = true
}

fun MusicDocument.content(): MusicContent = MusicContent(
    provider = provider,
    currentlyPlaying = currentlyPlaying,
    recentlyPlayed = recentlyPlayed,
)

fun MusicContent.sameAs(other: MusicContent): Boolean = this == other

fun MusicContent.render(lastUpdatedIso: String): MusicDocument = MusicDocument(
    schemaVersion = 1,
    lastUpdated = lastUpdatedIso,
    provider = provider,
    currentlyPlaying = currentlyPlaying,
    recentlyPlayed = recentlyPlayed,
)

fun MusicDocument.toJson(): String = TrackFlowJson.encodeToString(MusicDocument.serializer(), this)

fun parseMusicDocument(json: String): MusicDocument =
    TrackFlowJson.decodeFromString(MusicDocument.serializer(), json)
