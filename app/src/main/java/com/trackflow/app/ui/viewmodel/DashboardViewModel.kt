package com.trackflow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.core.SyncPreferences
import com.trackflow.app.data.local.SyncStateEntity
import com.trackflow.app.data.prefs.GitHubConfig
import com.trackflow.app.data.repository.NotificationAccess
import com.trackflow.app.data.repository.ProviderHealth
import com.trackflow.app.data.repository.TrackEventEntityView
import com.trackflow.app.di.AppContainer
import com.trackflow.app.sync.SyncLiveStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class NowPlayingView(
    val provider: MusicProvider?,
    val title: String,
    val artist: String?,
    val album: String?,
    val artworkUrl: String?,
    val artworkLocalPath: String?,
    val isPlaying: Boolean,
    val positionMs: Long?,
    val durationMs: Long?,
    val startedAt: Long,
)

data class DashboardUiState(
    val provider: MusicProvider? = null,
    val providerInstalled: Boolean = false,
    val notificationAccess: Boolean = false,
    val nowPlaying: NowPlayingView? = null,
    val recent: List<TrackEventEntityView> = emptyList(),
    val totalCount: Int = 0,
    val pendingCount: Int = 0,
    val syncState: SyncStateEntity? = null,
    val syncPreferences: SyncPreferences = SyncPreferences(),
    val githubConnected: Boolean = false,
    val githubConfig: GitHubConfig? = null,
    val live: SyncLiveStatus = SyncLiveStatus(),
    val serviceConnected: Boolean = false,
    val lastMetadataAt: Long? = null,
    val providerError: String? = null,
) {
    val permissionRequired: Boolean get() = provider != null && !notificationAccess
}

private data class DashboardCore(
    val provider: MusicProvider?,
    val nowPlaying: NowPlayingView?,
    val syncPreferences: SyncPreferences,
    val syncState: SyncStateEntity?,
    val pendingCount: Int,
    val live: SyncLiveStatus,
)

private data class DashboardExtras(
    val githubConnected: Boolean,
    val githubConfig: GitHubConfig?,
    val recent: List<TrackEventEntityView>,
    val totalCount: Int,
)

class DashboardViewModel(private val container: AppContainer) : ViewModel() {

    private val context = container.appContext
    private val access = MutableStateFlow(NotificationAccess.isGranted(context))
    private val installed = MutableStateFlow(NotificationAccess.installedProviders(context))

    private val settings = container.settings.settingsFlow
    @OptIn(ExperimentalCoroutinesApi::class)
    private val recent = settings.flatMapLatest { container.historyRepository.recent(it.historyLimit) }

    private val core = combine(
        settings,
        container.database.nowPlayingDao().observe(),
        container.database.syncStateDao().observe(),
        container.database.trackEventDao().observePendingCount(),
        container.syncProgress.status,
    ) { appSettings, current, state, pending, live ->
        val selected = appSettings.selectedProvider
        val trimmedNowPlaying = current?.takeIf { selected == null || it.provider == selected.id }
        DashboardCore(
            provider = selected,
            nowPlaying = trimmedNowPlaying?.let {
                NowPlayingView(
                    provider = MusicProvider.fromId(it.provider),
                    title = it.title,
                    artist = it.artist,
                    album = it.album,
                    artworkUrl = it.artworkUrl,
                    artworkLocalPath = it.artworkLocalPath,
                    isPlaying = it.isPlaying,
                    positionMs = it.positionMs,
                    durationMs = it.durationMs,
                    startedAt = it.startedAt,
                )
            },
            syncPreferences = appSettings.sync,
            syncState = state,
            pendingCount = pending,
            live = live,
        )
    }

    private val extras = combine(
        container.gitHubConfigRepository.isConnectedFlow,
        container.gitHubConfigRepository.configFlow,
        recent,
        container.database.trackEventDao().observeTotalCount(),
    ) { connected, config, recentEvents, total ->
        DashboardExtras(connected, config, recentEvents, total)
    }

    private val healthInfo = combine(settings, container.providerHealth.all()) { appSettings, health ->
        appSettings.selectedProvider to health
    }

    val state = combine(core, extras, access, installed, healthInfo) { current, extra, granted, packages, health ->
        val providerHealth: ProviderHealth? = current.provider?.let { health.second[it] }
        DashboardUiState(
            provider = current.provider,
            providerInstalled = current.provider?.let { packages[it.packageName] == true } == true,
            notificationAccess = granted,
            nowPlaying = current.nowPlaying,
            recent = extra.recent,
            totalCount = extra.totalCount,
            pendingCount = current.pendingCount,
            syncState = current.syncState,
            syncPreferences = current.syncPreferences,
            githubConnected = extra.githubConnected,
            githubConfig = extra.githubConfig,
            live = current.live,
            serviceConnected = providerHealth?.serviceConnected == true,
            lastMetadataAt = providerHealth?.lastMetadataAt,
            providerError = providerHealth?.lastError,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    fun refresh() {
        access.value = NotificationAccess.isGranted(context)
        installed.value = NotificationAccess.installedProviders(context)
    }

    fun syncNow() {
        container.syncScheduler.requestManualSync()
    }

    fun dismissProviderError() {
        state.value.provider?.let { container.providerHealth.clearError(it) }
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

    fun openProvider(context: android.content.Context): Boolean {
        val provider = state.value.provider ?: return false
        val intent = context.packageManager.getLaunchIntentForPackage(provider.packageName)
            ?: return false
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
