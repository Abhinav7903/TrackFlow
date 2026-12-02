package com.trackflow.app.data.repository

import com.trackflow.app.data.prefs.GitHubConfig
import com.trackflow.app.data.prefs.SettingsRepository
import com.trackflow.app.data.security.SecretStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

class GitHubConfigRepository(
    private val settings: SettingsRepository,
    private val secretStore: SecretStore,
) {
    val configFlow: Flow<GitHubConfig?> = settings.githubConfigFlow

    val isConnectedFlow: Flow<Boolean> = combine(settings.githubConfigFlow, secretStore.hasToken) { config, hasToken ->
        config != null && hasToken
    }.distinctUntilChanged()

    suspend fun save(config: GitHubConfig, token: String) {
        secretStore.saveToken(token.trim())
        settings.saveGithubConfig(config)
    }

    suspend fun disconnect() {
        settings.clearGithubConfig()
        secretStore.clear()
    }
}
