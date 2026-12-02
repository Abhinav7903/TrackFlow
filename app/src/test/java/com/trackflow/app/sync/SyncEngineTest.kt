package com.trackflow.app.sync

import com.google.common.truth.Truth.assertThat
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.data.local.NowPlayingEntity
import com.trackflow.app.data.local.SyncStateEntity
import com.trackflow.app.data.local.TrackEventEntity
import com.trackflow.app.data.prefs.GitHubConfig
import kotlinx.coroutines.runBlocking
import org.junit.Test

class SyncEngineTest {

    private val config = GitHubConfig(
        owner = "Abhinav7903",
        repo = "Portfolio",
        branch = "main",
        path = "music/track.json",
    )

    @Test
    fun `publishes uploaded artwork url for current and recent tracks`() = runBlocking<Unit> {
        val localPath = "/artwork/cover.png"
        val artworkUrl = "https://raw.githubusercontent.com/Abhinav7903/Portfolio/main/music/artwork/cover.png"
        val nowPlaying = NowPlayingEntity(
            provider = MusicProvider.APPLE_MUSIC.id,
            trackKey = "key",
            title = "Song",
            artist = "Artist",
            album = "Album",
            artworkUrl = null,
            artworkLocalPath = localPath,
            isPlaying = true,
            playCounted = true,
            startedAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
            durationMs = null,
            positionMs = null,
        )
        val event = TrackEventEntity(
            id = "event-1",
            provider = MusicProvider.APPLE_MUSIC.id,
            trackKey = "key",
            title = "Song",
            artist = "Artist",
            album = "Album",
            artworkUrl = null,
            artworkLocalPath = localPath,
            playedAt = 1_700_000_000_000L,
            durationMs = null,
            positionMs = null,
        )
        val store = FakeSyncStore(
            SyncSnapshot(
                nowPlaying = nowPlaying,
                recent = listOf(event),
                pending = emptyList(),
                pendingEventIds = emptyList(),
                revision = 0,
            ),
        )
        val remote = FakeMusicRemote()
        val publisher = FakeArtworkPublisher(artworkUrl)

        val result = SyncEngine(
            store = store,
            remote = remote,
            clock = { 1_700_000_060_000L },
            artworkPublisher = publisher,
        ).sync(
            SyncRequest(
                config = config,
                token = "token",
                provider = MusicProvider.APPLE_MUSIC,
                historyLimit = 10,
                trigger = SyncTrigger.MANUAL,
            ),
        )

        assertThat(result).isInstanceOf(SyncResult.Success::class.java)
        assertThat(publisher.publishedPaths).containsExactly(localPath)
        assertThat(store.savedArtworkUrls).containsEntry(localPath, artworkUrl)

        val document = parseMusicDocument(remote.json!!)
        assertThat(document.currentlyPlaying?.artwork).isEqualTo(artworkUrl)
        assertThat(document.recentlyPlayed.map { it.artwork }).containsExactly(artworkUrl)
    }

    private class FakeSyncStore(
        private val snapshot: SyncSnapshot,
    ) : SyncStore {
        val savedArtworkUrls = mutableMapOf<String, String>()

        override suspend fun ensureState() = Unit
        override suspend fun state(): SyncStateEntity = SyncStateEntity()
        override suspend fun acquireLock(owner: String, now: Long, staleBefore: Long): Boolean = true
        override suspend fun releaseLock(owner: String) = Unit
        override suspend fun snapshot(provider: MusicProvider?, historyLimit: Int): SyncSnapshot = snapshot
        override suspend fun markEventsSynced(ids: List<String>, now: Long) = Unit
        override suspend fun setArtworkUrl(localPath: String, url: String) {
            savedArtworkUrls[localPath] = url
        }
        override suspend fun recordAttempt(now: Long) = Unit
        override suspend fun recordSuccess(
            now: Long,
            commitSha: String?,
            commitUrl: String?,
            commitMessage: String?,
            publishedHash: String?,
            committed: Boolean,
        ) = Unit
        override suspend fun recordFailure(now: Long, message: String, nextRetryAt: Long?) = Unit
        override suspend fun setNextScheduledAt(at: Long?) = Unit
        override suspend fun setNextRetryAt(at: Long?) = Unit
        override suspend fun trim(historyLimit: Int) = Unit
        override suspend fun pendingCount(): Int = 0
    }

    private class FakeMusicRemote : MusicRemote {
        var json: String? = null
            private set

        override suspend fun fetchFile(config: GitHubConfig, token: String): RemoteMusicFile? = null

        override suspend fun putFile(
            config: GitHubConfig,
            token: String,
            json: String,
            sha: String?,
            message: String,
        ): GitHubCommit {
            this.json = json
            return GitHubCommit(sha = "commit", htmlUrl = null, message = message)
        }
    }

    private class FakeArtworkPublisher(
        private val url: String,
    ) : ArtworkPublisher {
        val publishedPaths = mutableListOf<String>()

        override suspend fun publishArtwork(
            config: GitHubConfig,
            token: String,
            localPath: String,
        ): String {
            publishedPaths += localPath
            return url
        }
    }
}
