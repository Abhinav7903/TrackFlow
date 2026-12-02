package com.trackflow.app.sync

import com.trackflow.app.core.MusicProvider
import com.trackflow.app.core.TimeFormat
import com.trackflow.app.data.local.NowPlayingEntity
import com.trackflow.app.data.local.TrackEventEntity
import com.trackflow.app.provider.buildTrackKey
import com.trackflow.app.provider.normalizeKeyPart
import java.time.Instant

/**
 * Merges local listening activity with the document already published on GitHub.
 *
 * The merge is deterministic:
 *  - one entry per unique track (provider + title + artist + album),
 *  - newest played_at wins, with newer values filling missing artwork/album,
 *  - newest-first ordering,
 *  - every pending (unsynchronised) track is always represented, even when the
 *    configured history limit is temporarily exceeded.
 */
object DocumentBuilder {

    private data class Merged(val entry: RecentTrackJson, val epochMillis: Long)

    fun buildContent(
        selectedProvider: MusicProvider?,
        nowPlaying: NowPlayingEntity?,
        recent: List<TrackEventEntity>,
        pending: List<TrackEventEntity>,
        remote: MusicDocument?,
        historyLimit: Int,
    ): MusicContent {
        val limit = historyLimit.coerceAtLeast(1)
        val entries = LinkedHashMap<String, Merged>()

        remote?.recentlyPlayed?.forEach { entry ->
            merge(entries, entryKey(entry), entry)
        }
        (recent + pending).forEach { event ->
            val entry = RecentTrackJson(
                title = event.title,
                artist = event.artist,
                album = event.album,
                artwork = event.artworkUrl,
                provider = event.provider,
                playedAt = TimeFormat.isoUtc(event.playedAt),
            )
            merge(entries, entryKey(entry), entry)
        }

        val sorted = entries.values.sortedByDescending { it.epochMillis }
        val pendingKeys = pending.mapNotNull { event ->
            MusicProvider.fromId(event.provider)?.let {
                buildTrackKey(it, event.title, event.artist, event.album)
            }
        }.toSet()

        val forced = sorted.filter { pendingKeys.contains(entryKey(it.entry)) }
        val remaining = sorted.filterNot { pendingKeys.contains(entryKey(it.entry)) }
        val budget = (limit - forced.size).coerceAtLeast(0)
        val selected = (forced + remaining.take(budget))
            .sortedByDescending { it.epochMillis }
            .map { it.entry }

        val active = nowPlaying?.takeIf {
            selectedProvider == null || it.provider == selectedProvider.id
        }
        val activeArtwork = active?.artworkUrl
            ?: active?.let { current ->
                selected.firstOrNull { entry ->
                    MusicProvider.fromId(entry.provider)?.let { provider ->
                        buildTrackKey(provider, entry.title, entry.artist, entry.album) ==
                            current.trackKey
                    } == true
                }?.artwork
            }

        return MusicContent(
            provider = selectedProvider?.id,
            currentlyPlaying = active?.let {
                CurrentlyPlayingJson(
                    title = it.title,
                    artist = it.artist,
                    album = it.album,
                    artwork = activeArtwork,
                    isPlaying = it.isPlaying,
                    startedAt = TimeFormat.isoUtc(it.startedAt),
                    durationMs = it.durationMs,
                )
            },
            recentlyPlayed = selected,
        )
    }

    private fun merge(
        entries: MutableMap<String, Merged>,
        key: String,
        candidate: RecentTrackJson,
    ) {
        val candidateEpoch = parseEpoch(candidate.playedAt)
        val existing = entries[key]
        if (existing == null) {
            entries[key] = Merged(candidate, candidateEpoch)
            return
        }
        val newer = if (candidateEpoch >= existing.epochMillis) {
            Merged(candidate, candidateEpoch)
        } else {
            existing
        }
        val older = if (newer.entry === candidate) existing.entry else candidate
        entries[key] = Merged(
            newer.entry.copy(
                artist = newer.entry.artist ?: older.artist,
                album = newer.entry.album ?: older.album,
                artwork = newer.entry.artwork ?: older.artwork,
                title = newer.entry.title.ifBlank { older.title },
            ),
            newer.epochMillis,
        )
    }

    private fun parseEpoch(value: String): Long =
        runCatching { Instant.parse(value).toEpochMilli() }.getOrDefault(0L)

    private fun entryKey(entry: RecentTrackJson): String {
        val provider = MusicProvider.fromId(entry.provider)
        return if (provider != null) {
            buildTrackKey(provider, entry.title, entry.artist, entry.album)
        } else {
            listOf(
                normalizeKeyPart(entry.provider),
                normalizeKeyPart(entry.title),
                normalizeKeyPart(entry.artist),
                normalizeKeyPart(entry.album),
            ).joinToString("|")
        }
    }
}
