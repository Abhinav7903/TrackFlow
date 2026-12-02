package com.trackflow.app.sync

import com.trackflow.app.core.MusicProvider
import com.trackflow.app.core.TimeFormat
import com.trackflow.app.data.local.NowPlayingEntity
import com.trackflow.app.data.local.TrackEventEntity
import com.trackflow.app.data.prefs.GitHubConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.min
import kotlin.math.pow

enum class SyncStage(val label: String) {
    QUEUED("Queued"),
    LOCKING("Preparing"),
    FETCHING_REMOTE("Checking published JSON"),
    BUILDING_DOCUMENT("Batching listening history"),
    UPLOADING("Publishing to GitHub"),
    FINALIZING("Finishing up"),
    IDLE("Idle"),
}

enum class SyncTrigger(val label: String) {
    PERIODIC("scheduled"),
    MANUAL("manual"),
    EVENT("event"),
    RETRY("retry"),
    FOLLOW_UP("follow-up"),
}

data class SyncRequest(
    val config: GitHubConfig,
    val token: String,
    val provider: MusicProvider?,
    val historyLimit: Int,
    val trigger: SyncTrigger,
)

sealed interface SyncResult {
    data class Success(
        val committed: Boolean,
        val commit: GitHubCommit?,
        val followUpRequired: Boolean,
    ) : SyncResult

    data class Failure(
        val message: String,
        val retryable: Boolean,
        val retryAt: Long?,
    ) : SyncResult

    data class Busy(val message: String) : SyncResult
}

/**
 * The only component allowed to publish to GitHub.
 *
 * Guarantees:
 *  - a database-backed lock prevents overlapping workers;
 *  - the generated document is compared with the remote document, and equal
 *    content never creates a commit;
 *  - marking events as synced happens only after a successful PUT (or after
 *    discovering the remote already contains the exact content);
 *  - a stale worker can never clear newer pending events, because it marks only
 *    the IDs captured in its own snapshot;
 *  - failed uploads leave every event pending for the next retry.
 */
class SyncEngine(
    private val store: SyncStore,
    private val remote: MusicRemote,
    private val clock: () -> Long = System::currentTimeMillis,
    private val artworkPublisher: ArtworkPublisher? = null,
) {
    suspend fun sync(
        request: SyncRequest,
        onStage: (SyncStage) -> Unit = {},
    ): SyncResult = withContext(Dispatchers.IO) {
        val now = clock()
        store.ensureState()
        val owner = UUID.randomUUID().toString()
        onStage(SyncStage.LOCKING)
        val lockAcquired = store.acquireLock(
            owner = owner,
            now = now,
            staleBefore = now - LOCK_STALE_MILLIS,
        )
        if (!lockAcquired) {
            return@withContext SyncResult.Busy("A synchronization is already in progress.")
        }

        try {
            store.recordAttempt(now)
            onStage(SyncStage.FETCHING_REMOTE)
            val remoteFile = remote.fetchFile(request.config, request.token)
            onStage(SyncStage.BUILDING_DOCUMENT)
            val snapshot = store.snapshot(request.provider, request.historyLimit)
            val artworkUrls = publishMissingArtwork(snapshot, request)
            val content = DocumentBuilder.buildContent(
                selectedProvider = request.provider,
                nowPlaying = snapshot.nowPlaying?.withArtwork(artworkUrls),
                recent = snapshot.recent.map { it.withArtwork(artworkUrls) },
                pending = snapshot.pending.map { it.withArtwork(artworkUrls) },
                remote = remoteFile?.document,
                historyLimit = request.historyLimit,
            )
            val changed = remoteFile == null || remoteFile.document.content() != content
            val hash = contentHash(content)

            if (!changed) {
                onStage(SyncStage.FINALIZING)
                store.markEventsSynced(snapshot.pendingEventIds, now)
                store.recordSuccess(
                    now = now,
                    commitSha = null,
                    commitUrl = null,
                    commitMessage = null,
                    publishedHash = hash,
                    committed = false,
                )
                store.trim(request.historyLimit)
                val revisionNow = store.state().revision
                return@withContext SyncResult.Success(
                    committed = false,
                    commit = null,
                    followUpRequired = revisionNow != snapshot.revision,
                )
            }

            val document = content.render(TimeFormat.isoUtc(now))
            val json = document.toJson()
            onStage(SyncStage.UPLOADING)
            val commit = remote.putFile(
                config = request.config,
                token = request.token,
                json = json,
                sha = remoteFile?.sha,
                message = commitMessage(snapshot, request.trigger),
            )
            onStage(SyncStage.FINALIZING)
            store.markEventsSynced(snapshot.pendingEventIds, now)
            store.recordSuccess(
                now = now,
                commitSha = commit.sha,
                commitUrl = commit.htmlUrl,
                commitMessage = commit.message,
                publishedHash = hash,
                committed = true,
            )
            store.trim(request.historyLimit)
            val revisionNow = store.state().revision
            return@withContext SyncResult.Success(
                committed = true,
                commit = commit,
                followUpRequired = revisionNow != snapshot.revision,
            )
        } catch (error: GitHubException) {
            val retryAt = if (error.retryable) {
                retryAt(now, store.state().consecutiveFailures, error)
            } else {
                null
            }
            val safeMessage = error.message ?: "GitHub synchronization failed."
            store.recordFailure(now, safeMessage, retryAt)
            SyncResult.Failure(safeMessage, error.retryable, retryAt)
        } catch (error: Exception) {
            val retryAt = retryAt(now, store.state().consecutiveFailures, null)
            val safeMessage = "Unexpected synchronization error (${error.javaClass.simpleName})."
            store.recordFailure(now, safeMessage, retryAt)
            SyncResult.Failure(safeMessage, retryable = true, retryAt = retryAt)
        } finally {
            store.releaseLock(owner)
        }
    }

    /**
     * Uploads locally cached covers that do not have a public URL yet and
     * records the result so later syncs reuse it. An upload failure never
     * blocks publishing the play; the next sync retries the cover.
     */
    private suspend fun publishMissingArtwork(
        snapshot: SyncSnapshot,
        request: SyncRequest,
    ): Map<String, String> {
        val publisher = artworkPublisher ?: return emptyMap()
        val candidates = buildList<Pair<String?, String?>> {
            snapshot.nowPlaying?.let { add(it.artworkLocalPath to it.artworkUrl) }
            (snapshot.recent + snapshot.pending).forEach {
                add(it.artworkLocalPath to it.artworkUrl)
            }
        }
        val paths = candidates
            .filter { (localPath, artworkUrl) -> !localPath.isNullOrBlank() && artworkUrl.isNullOrBlank() }
            .mapNotNull { it.first }
            .distinct()
        if (paths.isEmpty()) return emptyMap()

        val resolved = linkedMapOf<String, String>()
        for (localPath in paths) {
            val url = runCatching {
                publisher.publishArtwork(request.config, request.token, localPath)
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: continue
            resolved[localPath] = url
            runCatching { store.setArtworkUrl(localPath, url) }
        }
        return resolved
    }

    private fun retryAt(now: Long, failures: Int, error: GitHubException?): Long {
        error?.rateLimitResetAtMillis?.let { reset ->
            return maxOf(reset + 5_000, now + 30_000)
        }
        val exponent = min(failures, 7)
        val delay = (30_000.0 * 2.0.pow(exponent)).toLong().coerceAtMost(3_600_000L)
        return now + delay
    }

    private fun commitMessage(snapshot: SyncSnapshot, trigger: SyncTrigger): String {
        val count = snapshot.pending.size
        return when {
            count > 0 -> "TrackFlow: sync $count listening ${if (count == 1) "track" else "tracks"} (${trigger.label})"
            else -> "TrackFlow: update playback state (${trigger.label})"
        }
    }

    private fun contentHash(content: MusicContent): String {
        val canonical = content.render("1970-01-01T00:00:00.000Z").toJson()
        return MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val LOCK_STALE_MILLIS = 10 * 60 * 1_000L
    }
}

private fun NowPlayingEntity.withArtwork(urls: Map<String, String>): NowPlayingEntity =
    if (artworkUrl.isNullOrBlank()) {
        copy(artworkUrl = artworkLocalPath?.let(urls::get))
    } else {
        this
    }

private fun TrackEventEntity.withArtwork(urls: Map<String, String>): TrackEventEntity =
    if (artworkUrl.isNullOrBlank()) {
        copy(artworkUrl = artworkLocalPath?.let(urls::get))
    } else {
        this
    }
