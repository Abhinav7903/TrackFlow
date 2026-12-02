package com.trackflow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackflow.app.core.AppTheme
import com.trackflow.app.core.SyncInterval
import com.trackflow.app.core.SyncMode
import com.trackflow.app.data.local.SyncStateEntity
import com.trackflow.app.data.prefs.AppSettings
import com.trackflow.app.data.repository.NotificationAccess
import com.trackflow.app.data.repository.ProviderHealth
import com.trackflow.app.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val syncState: SyncStateEntity? = null,
    val pendingCount: Int = 0,
    val notificationAccess: Boolean = false,
    val serviceConnected: Boolean = false,
    val lastMetadataAt: Long? = null,
    val githubConnected: Boolean = false,
    val providerInstalled: Boolean = false,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val context = container.appContext
    private val access = MutableStateFlow(NotificationAccess.isGranted(context))

    val state = combine(
        container.settings.settingsFlow,
        container.database.syncStateDao().observe(),
        container.database.trackEventDao().observePendingCount(),
        access,
        container.providerHealth.all(),
    ) { settings, syncState, pending, granted, health ->
        val selectedHealth: ProviderHealth? = settings.selectedProvider?.let { health[it] }
        SettingsUiState(
            settings = settings,
            syncState = syncState,
            pendingCount = pending,
            notificationAccess = granted,
            serviceConnected = selectedHealth?.serviceConnected == true,
            lastMetadataAt = selectedHealth?.lastMetadataAt,
            githubConnected = settings.githubOwner.isNotBlank() && settings.githubRepo.isNotBlank(),
            providerInstalled = settings.selectedProvider?.let {
                NotificationAccess.isAppInstalled(context, it.packageName)
            } == true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun refresh() {
        access.value = NotificationAccess.isGranted(context)
    }

    fun setInterval(interval: SyncInterval) {
        viewModelScope.launch { container.settings.setSyncInterval(interval) }
    }

    fun setMode(mode: SyncMode) {
        viewModelScope.launch { container.settings.setSyncMode(mode) }
    }

    fun setAutomaticSync(enabled: Boolean) {
        viewModelScope.launch { container.settings.setAutomaticSync(enabled) }
    }

    fun setImmediateSync(enabled: Boolean) {
        viewModelScope.launch { container.settings.setImmediateSync(enabled) }
    }

    fun setTheme(theme: AppTheme) {
        viewModelScope.launch { container.settings.setTheme(theme) }
    }

    fun setHistoryLimit(limit: Int) {
        viewModelScope.launch { container.historyRepository.updateHistoryLimit(limit) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            container.historyRepository.clearHistory()
            container.syncScheduler.requestManualSync()
        }
    }

    fun clearNowPlaying() {
        viewModelScope.launch { container.providerManager.clearNowPlaying() }
    }

    fun openNotificationSettings() {
        runCatching {
            context.startActivity(
                NotificationAccess.settingsIntent(context).addFlags(
                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK,
                ),
            )
        }
    }

    fun syncNow() {
        container.syncScheduler.requestManualSync()
    }

    fun disconnectGitHub() {
        viewModelScope.launch {
            container.gitHubConfigRepository.disconnect()
            container.syncScheduler.clearScheduledPeriodic()
        }
    }
}
