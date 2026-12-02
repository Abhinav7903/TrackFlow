package com.trackflow.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.trackflow.app.core.AppTheme
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.core.SyncInterval
import com.trackflow.app.core.SyncMode
import com.trackflow.app.core.SyncPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "trackflow_settings")

data class AppSettings(
    val selectedProvider: MusicProvider? = null,
    val historyLimit: Int = DEFAULT_HISTORY_LIMIT,
    val sync: SyncPreferences = SyncPreferences(),
    val theme: AppTheme = AppTheme.DEFAULT,
    val onboardingCompleted: Boolean = false,
    val githubOwner: String = "",
    val githubRepo: String = "",
    val githubBranch: String = "main",
    val githubPath: String = "music/track.json",
    val githubValidatedAt: Long? = null,
) {
    companion object {
        const val DEFAULT_HISTORY_LIMIT = 10
        const val MIN_HISTORY_LIMIT = 5
        const val MAX_HISTORY_LIMIT = 100
    }
}

data class GitHubConfig(
    val owner: String,
    val repo: String,
    val branch: String,
    val path: String,
) {
    val repositoryLabel: String get() = "$owner/$repo"
    val fileLabel: String get() = "$branch:$path"
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val selectedProvider = stringPreferencesKey("selected_provider")
        val historyLimit = intPreferencesKey("history_limit")
        val syncMode = stringPreferencesKey("sync_mode")
        val syncInterval = intPreferencesKey("sync_interval_minutes")
        val automaticSync = booleanPreferencesKey("automatic_sync")
        val immediateSync = booleanPreferencesKey("immediate_sync")
        val theme = stringPreferencesKey("theme")
        val onboardingCompleted = booleanPreferencesKey("onboarding_completed")
        val githubOwner = stringPreferencesKey("github_owner")
        val githubRepo = stringPreferencesKey("github_repo")
        val githubBranch = stringPreferencesKey("github_branch")
        val githubPath = stringPreferencesKey("github_path")
        val githubValidatedAt = longPreferencesKey("github_validated_at")
    }

    private val prefs: Flow<Preferences> = context.dataStore.data

    val selectedProviderFlow: Flow<MusicProvider?> =
        prefs.map { MusicProvider.fromId(it[Keys.selectedProvider]) }.distinctUntilChanged()

    val historyLimitFlow: Flow<Int> =
        prefs.map { (it[Keys.historyLimit] ?: AppSettings.DEFAULT_HISTORY_LIMIT).coerceIn(AppSettings.MIN_HISTORY_LIMIT, AppSettings.MAX_HISTORY_LIMIT) }
            .distinctUntilChanged()

    val themeFlow: Flow<AppTheme> =
        prefs.map { AppTheme.fromStorage(it[Keys.theme]) }.distinctUntilChanged()

    val onboardingCompletedFlow: Flow<Boolean> =
        prefs.map { it[Keys.onboardingCompleted] ?: false }.distinctUntilChanged()

    val syncPreferencesFlow: Flow<SyncPreferences> = combine(
        prefs.map { SyncMode.fromStorage(it[Keys.syncMode]) },
        prefs.map { SyncInterval.fromMinutes(it[Keys.syncInterval]) },
        prefs.map { it[Keys.automaticSync] ?: true },
        prefs.map { it[Keys.immediateSync] ?: false },
    ) { mode, interval, automatic, immediate ->
        SyncPreferences(
            mode = mode,
            interval = interval,
            automaticSyncEnabled = automatic,
            immediateSyncEnabled = immediate,
        )
    }.distinctUntilChanged()

    val githubConfigFlow: Flow<GitHubConfig?> = combine(
        prefs.map { it[Keys.githubOwner].orEmpty().trim() },
        prefs.map { it[Keys.githubRepo].orEmpty().trim() },
        prefs.map { it[Keys.githubBranch].orEmpty().trim().ifBlank { "main" } },
        prefs.map { it[Keys.githubPath].orEmpty().trim().ifBlank { "music/track.json" } },
    ) { owner, repo, branch, path ->
        if (owner.isBlank() || repo.isBlank()) null else GitHubConfig(owner, repo, branch, path)
    }.distinctUntilChanged()

    val githubValidatedAtFlow: Flow<Long?> =
        prefs.map { it[Keys.githubValidatedAt] }.distinctUntilChanged()

    val settingsFlow: Flow<AppSettings> get() {
        val base = combine(
            selectedProviderFlow,
            historyLimitFlow,
            syncPreferencesFlow,
            themeFlow,
            onboardingCompletedFlow,
        ) { provider, historyLimit, sync, theme, onboarding ->
            AppSettings(
                selectedProvider = provider,
                historyLimit = historyLimit,
                sync = sync,
                theme = theme,
                onboardingCompleted = onboarding,
            )
        }
        return combine(
            base,
            githubConfigFlow,
            githubValidatedAtFlow,
        ) { current, config, validatedAt ->
            current.copy(
                githubOwner = config?.owner.orEmpty(),
                githubRepo = config?.repo.orEmpty(),
                githubBranch = config?.branch ?: "main",
                githubPath = config?.path ?: "music/track.json",
                githubValidatedAt = validatedAt,
            )
        }.distinctUntilChanged()
    }

    suspend fun setSelectedProvider(provider: MusicProvider) = edit { it[Keys.selectedProvider] = provider.id }

    suspend fun setHistoryLimit(limit: Int) = edit {
        it[Keys.historyLimit] = limit.coerceIn(AppSettings.MIN_HISTORY_LIMIT, AppSettings.MAX_HISTORY_LIMIT)
    }

    suspend fun setSyncMode(mode: SyncMode) = edit { it[Keys.syncMode] = mode.storageValue }

    suspend fun setSyncInterval(interval: SyncInterval) = edit { it[Keys.syncInterval] = interval.minutes }

    suspend fun setAutomaticSync(enabled: Boolean) = edit { it[Keys.automaticSync] = enabled }

    suspend fun setImmediateSync(enabled: Boolean) = edit { it[Keys.immediateSync] = enabled }

    suspend fun setTheme(theme: AppTheme) = edit { it[Keys.theme] = theme.storageValue }

    suspend fun setOnboardingCompleted(completed: Boolean) = edit { it[Keys.onboardingCompleted] = completed }

    suspend fun saveGithubConfig(config: GitHubConfig) = edit {
        it[Keys.githubOwner] = config.owner.trim()
        it[Keys.githubRepo] = config.repo.trim()
        it[Keys.githubBranch] = config.branch.trim().ifBlank { "main" }
        it[Keys.githubPath] = normalizePath(config.path)
        it[Keys.githubValidatedAt] = System.currentTimeMillis()
    }

    suspend fun clearGithubConfig() = edit {
        it.remove(Keys.githubOwner)
        it.remove(Keys.githubRepo)
        it.remove(Keys.githubBranch)
        it.remove(Keys.githubPath)
        it.remove(Keys.githubValidatedAt)
    }

    suspend fun currentSettings(): AppSettings = settingsFlow.first()

    suspend fun currentGithubConfig(): GitHubConfig? = githubConfigFlow.first()

    suspend fun currentSyncPreferences(): SyncPreferences = syncPreferencesFlow.first()

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    companion object {
        fun normalizePath(path: String): String =
            path.trim().trim('/').ifBlank { "music/track.json" }
    }
}

typealias GitHubConfiguration = GitHubConfig
