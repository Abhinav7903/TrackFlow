package com.trackflow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.core.ProviderStatusInput
import com.trackflow.app.core.ProviderStatusState
import com.trackflow.app.data.repository.NotificationAccess
import com.trackflow.app.data.repository.ProviderHealth
import com.trackflow.app.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProviderItemState(
    val provider: MusicProvider,
    val installed: Boolean,
    val selected: Boolean,
    val status: ProviderStatusState,
    val lastMetadataAt: Long?,
)

data class ProviderUiState(
    val items: List<ProviderItemState> = emptyList(),
    val selected: MusicProvider? = null,
    val notificationAccess: Boolean = false,
    val serviceConnected: Boolean = false,
)

class ProviderViewModel(private val container: AppContainer) : ViewModel() {

    private val context = container.appContext
    private val access = MutableStateFlow(NotificationAccess.isGranted(context))
    private val installed = MutableStateFlow(NotificationAccess.installedProviders(context))

    val state = combine(
        container.settings.settingsFlow,
        container.database.nowPlayingDao().observe(),
        access,
        installed,
        container.providerHealth.all(),
    ) { settings, nowPlaying, granted, packages, health ->
        val items = MusicProvider.entries.map { provider ->
            val providerHealth: ProviderHealth = health[provider] ?: ProviderHealth()
            val selected = settings.selectedProvider == provider
            val current = nowPlaying?.takeIf { it.provider == provider.id }
            val status = ProviderStatusInput(
                installed = packages[provider.packageName] == true,
                notificationAccessGranted = granted,
                selected = selected,
                hasCurrentTrack = current != null,
                isPlaying = current?.isPlaying == true,
                hasRecentMetadata = providerHealth.lastMetadataAt != null,
                serviceConnected = providerHealth.serviceConnected,
                errorMessage = providerHealth.lastError,
            ).resolve()
            ProviderItemState(
                provider = provider,
                installed = packages[provider.packageName] == true,
                selected = selected,
                status = status,
                lastMetadataAt = providerHealth.lastMetadataAt,
            )
        }
        ProviderUiState(
            items = items,
            selected = settings.selectedProvider,
            notificationAccess = granted,
            serviceConnected = items.any { it.status.status == com.trackflow.app.core.ProviderStatus.CONNECTED },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProviderUiState())

    fun refresh() {
        access.value = NotificationAccess.isGranted(context)
        installed.value = NotificationAccess.installedProviders(context)
    }

    fun select(provider: MusicProvider) {
        viewModelScope.launch {
            container.providerManager.select(provider)
            refresh()
        }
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

    fun openProvider(provider: MusicProvider): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(provider.packageName)
            ?: return false
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
