package com.trackflow.app.sync

import com.trackflow.app.data.prefs.GitHubConfig

enum class GitHubErrorKind {
    BAD_TOKEN,
    FORBIDDEN,
    NOT_FOUND,
    RATE_LIMITED,
    NETWORK,
    CONFLICT,
    SERVER,
    INVALID_RESPONSE,
    UNKNOWN,
}

class GitHubException(
    val kind: GitHubErrorKind,
    message: String,
    val httpCode: Int? = null,
    val rateLimitResetAtMillis: Long? = null,
) : Exception(message) {
    val retryable: Boolean
        get() = kind == GitHubErrorKind.NETWORK ||
            kind == GitHubErrorKind.SERVER ||
            kind == GitHubErrorKind.RATE_LIMITED ||
            kind == GitHubErrorKind.CONFLICT
}

data class GitHubUser(val login: String)

data class GitHubRepository(
    val fullName: String,
    val defaultBranch: String?,
    val isPrivate: Boolean,
    val canWrite: Boolean,
    val archived: Boolean,
)

data class RemoteMusicFile(
    val sha: String,
    val rawJson: String,
    val document: MusicDocument,
)

data class GitHubCommit(
    val sha: String,
    val htmlUrl: String?,
    val message: String,
)

data class GitHubValidationResult(
    val success: Boolean,
    val message: String,
    val login: String? = null,
    val repoFullName: String? = null,
    val branch: String? = null,
    val canWrite: Boolean = false,
    val fileExists: Boolean = false,
    val fileSha: String? = null,
    val isPrivate: Boolean = false,
    val defaultBranch: String? = null,
)

interface MusicRemote {
    suspend fun fetchFile(config: GitHubConfig, token: String): RemoteMusicFile?
    suspend fun putFile(
        config: GitHubConfig,
        token: String,
        json: String,
        sha: String?,
        message: String,
    ): GitHubCommit
}

/**
 * Publishes a locally cached cover image to the connected repository and
 * returns its public URL. TrackFlow only receives a bitmap from some providers,
 * so this is what lets the published JSON carry artwork for every track.
 */
interface ArtworkPublisher {
    suspend fun publishArtwork(
        config: GitHubConfig,
        token: String,
        localPath: String,
    ): String?
}
