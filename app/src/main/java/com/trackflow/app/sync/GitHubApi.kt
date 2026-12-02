package com.trackflow.app.sync

import com.trackflow.app.data.prefs.GitHubConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Minimal GitHub REST client, scoped to exactly what TrackFlow needs:
 * token identity, repository/branch validation and the Contents API.
 *
 * The token is only sent in the Authorization header. It is never placed in a
 * URL, logged, serialized, or included in exception text.
 */
class GitHubApi(
    private val client: OkHttpClient = defaultClient(),
    private val baseUrl: HttpUrl = "https://api.github.com/".toHttpUrl(),
) : MusicRemote, ArtworkPublisher {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = false
    }
    private val jsonMediaType = "application/vnd.github+json".toMediaType()
    private val requestMediaType = "application/json".toMediaType()

    suspend fun getUser(token: String): GitHubUser = withContext(Dispatchers.IO) {
        val response = execute(
            Request.Builder()
                .url(baseUrl.newBuilder().addPathSegment("user").build())
                .get()
                .withGitHubHeaders(token)
                .build(),
            "verify the token",
        )
        val body = readSuccess(response, token = token)
        runCatching { json.decodeFromString(UserResponse.serializer(), body).login }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let(::GitHubUser)
            ?: throw GitHubException(
                GitHubErrorKind.INVALID_RESPONSE,
                "GitHub returned an unexpected response while verifying the token.",
            )
    }

    suspend fun getRepository(config: GitHubConfig, token: String): GitHubRepository =
        withContext(Dispatchers.IO) {
            val response = execute(
                Request.Builder()
                    .url(repoUrl(config))
                    .get()
                    .withGitHubHeaders(token)
                    .build(),
                "read the repository",
            )
            val body = readSuccess(response, token = token)
            val parsed = runCatching {
                json.decodeFromString(RepositoryResponse.serializer(), body)
            }.getOrNull() ?: throw GitHubException(
                GitHubErrorKind.INVALID_RESPONSE,
                "GitHub returned an unexpected repository response.",
            )
            GitHubRepository(
                fullName = parsed.fullName ?: config.repositoryLabel,
                defaultBranch = parsed.defaultBranch,
                isPrivate = parsed.private,
                canWrite = parsed.permissions?.push == true,
                archived = parsed.archived,
            )
        }

    suspend fun getBranch(config: GitHubConfig, token: String): String = withContext(Dispatchers.IO) {
        val url = baseUrl.newBuilder()
            .addPathSegment("repos")
            .addPathSegment(config.owner)
            .addPathSegment(config.repo)
            .addPathSegment("branches")
            .addPathSegment(config.branch)
            .build()
        val response = execute(
            Request.Builder().url(url).get().withGitHubHeaders(token).build(),
            "read branch ${config.branch}",
        )
        val body = readSuccess(response, token = token)
        runCatching { json.decodeFromString(BranchResponse.serializer(), body).name }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: config.branch
    }

    override suspend fun fetchFile(config: GitHubConfig, token: String): RemoteMusicFile? =
        withContext(Dispatchers.IO) {
            val response = execute(
                Request.Builder()
                    .url(contentsUrl(config))
                    .get()
                    .withGitHubHeaders(token)
                    .build(),
                "read ${config.path}",
            )
            if (response.code == 404) {
                response.close()
                return@withContext null
            }
            val body = readSuccess(response, token = token)
            val parsed = runCatching {
                json.decodeFromString(ContentResponse.serializer(), body)
            }.getOrNull() ?: throw GitHubException(
                GitHubErrorKind.INVALID_RESPONSE,
                "GitHub returned an unexpected file response.",
            )
            if (parsed.type != null && parsed.type != "file") {
                throw GitHubException(
                    GitHubErrorKind.INVALID_RESPONSE,
                    "The configured path is a directory, not a JSON file.",
                )
            }
            val sha = parsed.sha?.takeIf { it.isNotBlank() }
                ?: throw GitHubException(
                    GitHubErrorKind.INVALID_RESPONSE,
                    "The existing file has no SHA, so it cannot be updated safely.",
                )
            val raw = decodedContent(parsed)
            if (raw.isBlank()) return@withContext null
            val document = runCatching { parseMusicDocument(raw) }.getOrElse {
                throw GitHubException(
                    GitHubErrorKind.INVALID_RESPONSE,
                    "The existing ${config.path} is not valid TrackFlow JSON. " +
                        "Choose another path or fix the file before syncing.",
                )
            }
            RemoteMusicFile(sha = sha, rawJson = raw, document = document)
        }

    override suspend fun putFile(
        config: GitHubConfig,
        token: String,
        documentJson: String,
        sha: String?,
        message: String,
    ): GitHubCommit = withContext(Dispatchers.IO) {
        putContent(
            config = config,
            token = token,
            path = config.path,
            bytes = documentJson.toByteArray(Charsets.UTF_8),
            sha = sha,
            message = message,
        )
    }

    /**
     * Uploads a locally cached cover to `<json-dir>/artwork/<sha>.<ext>` and
     * returns its raw.githubusercontent.com URL. Content-addressed names mean
     * each unique image is uploaded once, and repeated album art is shared.
     */
    override suspend fun publishArtwork(
        config: GitHubConfig,
        token: String,
        localPath: String,
    ): String? = withContext(Dispatchers.IO) {
        val file = File(localPath)
        if (!file.isFile) return@withContext null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return@withContext null
        if (bytes.isEmpty()) return@withContext null

        val hash = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
            .take(24)
        val extension = file.extension.lowercase().ifBlank { "png" }
        val publishedPath = artworkPath(config.path, hash, extension)

        if (fetchContentSha(config, token, publishedPath) == null) {
            putContent(
                config = config,
                token = token,
                path = publishedPath,
                bytes = bytes,
                sha = null,
                message = "TrackFlow: add artwork $hash",
            )
        }
        rawArtworkUrl(config, publishedPath)
    }

    private suspend fun putContent(
        config: GitHubConfig,
        token: String,
        path: String,
        bytes: ByteArray,
        sha: String?,
        message: String,
    ): GitHubCommit {
        val payload = PutContentRequest(
            message = message,
            content = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP),
            branch = config.branch,
            sha = sha,
        )
        val body = json.encodeToString(PutContentRequest.serializer(), payload)
        val response = execute(
            Request.Builder()
                .url(contentsUrl(config, path))
                .put(body.toRequestBody(requestMediaType))
                .withGitHubHeaders(token)
                .build(),
            "publish $path",
        )
        val responseBody = readSuccess(response, token = token)
        val parsed = runCatching {
            json.decodeFromString(PutResponse.serializer(), responseBody)
        }.getOrNull()
        val commit = parsed?.commit
        return GitHubCommit(
            sha = commit?.sha.orEmpty(),
            htmlUrl = commit?.htmlUrl,
            message = commit?.message ?: message,
        )
    }

    private suspend fun fetchContentSha(
        config: GitHubConfig,
        token: String,
        path: String,
    ): String? {
        val response = execute(
            Request.Builder()
                .url(contentsUrl(config, path))
                .get()
                .withGitHubHeaders(token)
                .build(),
            "read $path",
        )
        if (response.code == 404) {
            response.close()
            return null
        }
        val body = readSuccess(response, token = token)
        return runCatching {
            json.decodeFromString(ContentResponse.serializer(), body).sha
        }.getOrNull()
    }

    suspend fun validate(config: GitHubConfig, token: String): GitHubValidationResult =
        withContext(Dispatchers.IO) {
            try {
                validateOrThrow(config, token)
            } catch (error: GitHubException) {
                GitHubValidationResult(success = false, message = error.message ?: "Validation failed.")
            } catch (error: Exception) {
                GitHubValidationResult(
                    success = false,
                    message = "Validation failed: ${error.javaClass.simpleName}",
                )
            }
        }

    private suspend fun validateOrThrow(config: GitHubConfig, token: String): GitHubValidationResult {
        val user = getUser(token)
        val repository = getRepository(config, token)
        if (repository.archived) {
            return GitHubValidationResult(
                success = false,
                message = "This repository is archived and cannot be updated.",
                login = user.login,
                repoFullName = repository.fullName,
                canWrite = repository.canWrite,
                isPrivate = repository.isPrivate,
                defaultBranch = repository.defaultBranch,
            )
        }
        if (!repository.canWrite) {
            return GitHubValidationResult(
                success = false,
                message = "Token is valid, but this repository does not grant Contents write access.",
                login = user.login,
                repoFullName = repository.fullName,
                canWrite = false,
                isPrivate = repository.isPrivate,
                defaultBranch = repository.defaultBranch,
            )
        }
        getBranch(config, token)
        val file = fetchFile(config, token)
        return GitHubValidationResult(
            success = true,
            message = if (file == null) {
                "Repository and branch verified. The JSON file will be created on first sync."
            } else {
                "Repository, branch and existing JSON file verified."
            },
            login = user.login,
            repoFullName = repository.fullName,
            branch = config.branch,
            canWrite = true,
            fileExists = file != null,
            fileSha = file?.sha,
            isPrivate = repository.isPrivate,
            defaultBranch = repository.defaultBranch,
        )
    }

    private fun repoUrl(config: GitHubConfig): HttpUrl = baseUrl.newBuilder()
        .addPathSegment("repos")
        .addPathSegment(config.owner)
        .addPathSegment(config.repo)
        .build()

    private fun contentsUrl(config: GitHubConfig, path: String = config.path): HttpUrl {
        val builder = baseUrl.newBuilder()
            .addPathSegment("repos")
            .addPathSegment(config.owner)
            .addPathSegment(config.repo)
            .addPathSegment("contents")
        path.trim('/').split('/').filter { it.isNotBlank() }.forEach(builder::addPathSegment)
        return builder.addQueryParameter("ref", config.branch).build()
    }

    private fun artworkPath(configPath: String, hash: String, extension: String): String {
        val directory = configPath.trim('/').substringBeforeLast('/', "")
        return if (directory.isBlank()) {
            "artwork/$hash.$extension"
        } else {
            "$directory/artwork/$hash.$extension"
        }
    }

    private fun rawArtworkUrl(config: GitHubConfig, path: String): String {
        val builder = "https://raw.githubusercontent.com".toHttpUrl().newBuilder()
            .addPathSegment(config.owner)
            .addPathSegment(config.repo)
            .addPathSegment(config.branch)
        path.trim('/').split('/').filter { it.isNotBlank() }.forEach(builder::addPathSegment)
        return builder.build().toString()
    }

    private fun Request.Builder.withGitHubHeaders(token: String): Request.Builder = apply {
        header("Authorization", "Bearer $token")
        header("Accept", "application/vnd.github+json")
        header("X-GitHub-Api-Version", "2022-11-28")
        header("User-Agent", "TrackFlow/1.0 (Android)")
    }

    private fun execute(request: Request, action: String): Response = try {
        client.newCall(request).execute()
    } catch (error: IOException) {
        throw GitHubException(
            GitHubErrorKind.NETWORK,
            "Could not reach GitHub while trying to $action. Check your connection.",
        )
    }

    private fun readSuccess(response: Response, token: String): String {
        response.use {
            val body = it.body?.string().orEmpty()
            if (it.isSuccessful) return body
            throw mapHttpError(it.code, body, it)
        }
    }

    private fun mapHttpError(code: Int, body: String, response: Response): GitHubException {
        val message = runCatching {
            json.decodeFromString(ErrorResponse.serializer(), body).message
        }.getOrNull()?.takeIf { it.isNotBlank() }
        val remaining = response.header("X-RateLimit-Remaining")?.toIntOrNull()
        val reset = response.header("X-RateLimit-Reset")?.toLongOrNull()
        val resetAt = reset?.times(1_000)
        val retryAfter = response.header("Retry-After")?.toLongOrNull()?.times(1_000)
        return when {
            code == 401 -> GitHubException(
                GitHubErrorKind.BAD_TOKEN,
                "GitHub rejected the token. It may be expired, revoked, or mistyped.",
                code,
            )
            (code == 403 || code == 429) && remaining == 0 -> GitHubException(
                GitHubErrorKind.RATE_LIMITED,
                "GitHub API rate limit reached. TrackFlow will retry after the reset.",
                code,
                resetAt ?: retryAfter?.let { System.currentTimeMillis() + it },
            )
            code == 403 -> GitHubException(
                GitHubErrorKind.FORBIDDEN,
                message ?: "GitHub denied access. Check the token's repository permissions.",
                code,
            )
            code == 404 -> GitHubException(
                GitHubErrorKind.NOT_FOUND,
                message ?: "Repository, branch or file not found. Check the configuration.",
                code,
            )
            code == 409 -> GitHubException(
                GitHubErrorKind.CONFLICT,
                "The file changed on GitHub during synchronization. TrackFlow will retry.",
                code,
            )
            code == 422 -> GitHubException(
                GitHubErrorKind.UNKNOWN,
                message ?: "GitHub rejected the file update (422).",
                code,
            )
            code >= 500 -> GitHubException(
                GitHubErrorKind.SERVER,
                "GitHub is temporarily unavailable (HTTP $code).",
                code,
            )
            else -> GitHubException(
                GitHubErrorKind.UNKNOWN,
                message ?: "GitHub request failed (HTTP $code).",
                code,
            )
        }
    }

    private fun decodedContent(content: ContentResponse): String {
        if (content.encoding != null && content.encoding != "base64") {
            throw GitHubException(
                GitHubErrorKind.INVALID_RESPONSE,
                "GitHub returned an unsupported file encoding.",
            )
        }
        val encoded = content.content ?: return ""
        return runCatching {
            String(
                android.util.Base64.decode(encoded.replace("\n", ""), android.util.Base64.DEFAULT),
                Charsets.UTF_8,
            )
        }.getOrElse {
            throw GitHubException(
                GitHubErrorKind.INVALID_RESPONSE,
                "The existing file could not be decoded as UTF-8 JSON.",
            )
        }
    }

    @Serializable
    private data class UserResponse(val login: String)

    @Serializable
    private data class RepositoryResponse(
        @SerialName("full_name") val fullName: String? = null,
        @SerialName("default_branch") val defaultBranch: String? = null,
        @SerialName("private") val private: Boolean = false,
        val permissions: RepositoryPermissions? = null,
        val archived: Boolean = false,
    )

    @Serializable
    private data class RepositoryPermissions(val push: Boolean = false)

    @Serializable
    private data class BranchResponse(val name: String? = null)

    @Serializable
    private data class ContentResponse(
        val type: String? = null,
        val encoding: String? = null,
        val content: String? = null,
        val sha: String? = null,
        val size: Long? = null,
    )

    @Serializable
    private data class PutContentRequest(
        val message: String,
        val content: String,
        val branch: String,
        val sha: String? = null,
    )

    @Serializable
    private data class PutResponse(val content: ContentResponse? = null, val commit: CommitResponse? = null)

    @Serializable
    private data class CommitResponse(
        val sha: String? = null,
        @SerialName("html_url") val htmlUrl: String? = null,
        val message: String? = null,
    )

    @Serializable
    private data class ErrorResponse(val message: String? = null)

    companion object {
        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}

internal fun Instant.toIso(): String = toString()
