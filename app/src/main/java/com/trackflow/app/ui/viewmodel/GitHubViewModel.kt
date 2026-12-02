package com.trackflow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackflow.app.data.local.SyncStateEntity
import com.trackflow.app.data.prefs.GitHubConfig
import com.trackflow.app.di.AppContainer
import com.trackflow.app.sync.GitHubValidationResult
import com.trackflow.app.sync.SyncLiveStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GitHubFormState(
    val owner: String = "",
    val repo: String = "",
    val branch: String = "main",
    val path: String = "music/track.json",
    val token: String = "",
    val tokenVisible: Boolean = false,
) {
    fun toConfigOrNull(): GitHubConfig? {
        val cleanOwner = owner.trim().removePrefix("@")
        val cleanRepo = repo.trim()
        if (cleanOwner.isBlank() || cleanRepo.isBlank()) return null
        return GitHubConfig(
            owner = cleanOwner,
            repo = cleanRepo,
            branch = branch.trim().ifBlank { "main" },
            path = path.trim().trim('/').ifBlank { "music/track.json" },
        )
    }
}

data class GitHubNotice(val text: String, val isError: Boolean)

data class GitHubUiState(
    val form: GitHubFormState = GitHubFormState(),
    val connected: Boolean = false,
    val config: GitHubConfig? = null,
    val validatedAt: Long? = null,
    val hasToken: Boolean = false,
    val validating: Boolean = false,
    val saving: Boolean = false,
    val notice: GitHubNotice? = null,
    val lastResult: GitHubValidationResult? = null,
    val syncState: SyncStateEntity? = null,
    val pendingCount: Int = 0,
    val live: SyncLiveStatus = SyncLiveStatus(),
)

private data class GitHubLocal(
    val form: GitHubFormState,
    val hasToken: Boolean,
    val validating: Boolean,
    val saving: Boolean,
    val notice: GitHubNotice?,
    val lastResult: GitHubValidationResult?,
)

class GitHubViewModel(private val container: AppContainer) : ViewModel() {

    private val form = MutableStateFlow(GitHubFormState())
    private val validating = MutableStateFlow(false)
    private val saving = MutableStateFlow(false)
    private val notice = MutableStateFlow<GitHubNotice?>(null)
    private val lastResult = MutableStateFlow<GitHubValidationResult?>(null)

    private val local = combine(
        form,
        container.secretStore.hasToken,
        validating,
        saving,
        notice,
    ) { currentForm, hasToken, isValidating, isSaving, currentNotice ->
        GitHubLocal(currentForm, hasToken, isValidating, isSaving, currentNotice, null)
    }.let { base ->
        combine(base, lastResult) { value, result -> value.copy(lastResult = result) }
    }

    private val assembled = combine(
        local,
        container.settings.githubConfigFlow,
        container.settings.githubValidatedAtFlow,
        container.database.syncStateDao().observe(),
        container.syncProgress.status,
    ) { current, config, validatedAt, syncState, live ->
        GitHubUiState(
            form = current.form,
            connected = config != null && current.hasToken,
            config = config,
            validatedAt = validatedAt,
            hasToken = current.hasToken,
            validating = current.validating,
            saving = current.saving,
            notice = current.notice,
            lastResult = current.lastResult,
            syncState = syncState,
            live = live,
        )
    }

    val state = combine(
        assembled,
        container.database.trackEventDao().observePendingCount(),
    ) { current, pending ->
        current.copy(pendingCount = pending)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GitHubUiState())

    init {
        viewModelScope.launch {
            container.settings.githubConfigFlow.first()?.let { config ->
                form.update {
                    it.copy(
                        owner = config.owner,
                        repo = config.repo,
                        branch = config.branch,
                        path = config.path,
                    )
                }
            }
        }
    }

    fun updateOwner(value: String) = form.update { it.copy(owner = value) }
    fun updateRepo(value: String) = form.update { it.copy(repo = value) }
    fun updateBranch(value: String) = form.update { it.copy(branch = value) }
    fun updatePath(value: String) = form.update { it.copy(path = value) }
    fun updateToken(value: String) = form.update { it.copy(token = value) }
    fun toggleTokenVisibility() = form.update { it.copy(tokenVisible = !it.tokenVisible) }
    fun clearNotice() {
        notice.value = null
        lastResult.value = null
    }

    fun validateAndSave() {
        val current = form.value
        val config = current.toConfigOrNull()
        if (config == null) {
            notice.value = GitHubNotice("Enter the repository owner and name.", true)
            return
        }
        viewModelScope.launch {
            val token = current.token.trim().ifBlank {
                container.secretStore.token().orEmpty()
            }
            if (token.isBlank()) {
                notice.value = GitHubNotice("Enter a GitHub personal access token.", true)
                return@launch
            }
            validating.value = true
            notice.value = null
            val result = container.githubApi.validate(config, token)
            lastResult.value = result
            if (result.success) {
                saving.value = true
                runCatching {
                    container.gitHubConfigRepository.save(config, token)
                }.onSuccess {
                    form.update { it.copy(token = "", tokenVisible = false) }
                    notice.value = GitHubNotice(result.message, false)
                }.onFailure { error ->
                    notice.value = GitHubNotice(
                        "Token verified, but the connection could not be saved (${error.javaClass.simpleName}).",
                        true,
                    )
                }
                saving.value = false
            } else {
                notice.value = GitHubNotice(result.message, true)
            }
            validating.value = false
        }
    }

    fun testConnection() {
        val config = form.value.toConfigOrNull() ?: state.value.config
        if (config == null) {
            notice.value = GitHubNotice("Enter the repository owner and name.", true)
            return
        }
        viewModelScope.launch {
            val token = form.value.token.trim().ifBlank {
                container.secretStore.token().orEmpty()
            }
            if (token.isBlank()) {
                notice.value = GitHubNotice("Enter a token before testing the connection.", true)
                return@launch
            }
            validating.value = true
            notice.value = null
            val result = container.githubApi.validate(config, token)
            lastResult.value = result
            if (result.success) {
                container.settings.saveGithubConfig(config)
                notice.value = GitHubNotice(result.message, false)
            } else {
                notice.value = GitHubNotice(result.message, true)
            }
            validating.value = false
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            container.gitHubConfigRepository.disconnect()
            container.syncStore.setNextScheduledAt(null)
            container.syncScheduler.clearScheduledPeriodic()
            form.update { it.copy(token = "", tokenVisible = false) }
            notice.value = GitHubNotice("GitHub disconnected. Local tracking continues.", false)
            lastResult.value = null
        }
    }

    fun syncNow() {
        container.syncScheduler.requestManualSync()
        notice.value = GitHubNotice("Manual sync queued.", false)
    }
}
