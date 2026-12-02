package com.trackflow.app.di

import android.content.Context
import com.trackflow.app.data.local.TrackFlowDatabase
import com.trackflow.app.data.media.ArtworkStore
import com.trackflow.app.data.prefs.SettingsRepository
import com.trackflow.app.data.repository.GitHubConfigRepository
import com.trackflow.app.data.repository.HistoryRepository
import com.trackflow.app.data.repository.PlaybackRepository
import com.trackflow.app.data.repository.ProviderHealthRepository
import com.trackflow.app.data.repository.ProviderManager
import com.trackflow.app.data.security.KeystoreSecretStore
import com.trackflow.app.sync.GitHubApi
import com.trackflow.app.sync.RoomSyncStore
import com.trackflow.app.sync.SyncEngine
import com.trackflow.app.sync.SyncProgressRepository
import com.trackflow.app.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manual dependency container. Constructor injection is used throughout so the
 * sync engine, reducer and document builder remain unit-testable.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: TrackFlowDatabase = TrackFlowDatabase.get(context)
    val settings = SettingsRepository(context)
    val secretStore = KeystoreSecretStore(context)
    val gitHubConfigRepository = GitHubConfigRepository(settings, secretStore)
    val syncStore = RoomSyncStore(database)
    val syncProgress = SyncProgressRepository()
    val githubApi = GitHubApi()
    val syncEngine = SyncEngine(syncStore, githubApi, artworkPublisher = githubApi)
    val syncScheduler = SyncScheduler(
        context = context,
        settings = settings,
        githubConfig = gitHubConfigRepository,
        syncStore = syncStore,
        progress = syncProgress,
        scope = applicationScope,
    )
    val providerHealth = ProviderHealthRepository()
    val artworkStore = ArtworkStore(context)
    val playbackRepository = PlaybackRepository(
        database = database,
        settings = settings,
        health = providerHealth,
        artworkStore = artworkStore,
        syncTrigger = syncScheduler,
    )
    val providerManager = ProviderManager(settings, database, providerHealth)
    val historyRepository = HistoryRepository(database, settings, artworkStore)

    fun start() {
        applicationScope.launch {
            syncStore.ensureState()
            syncStore.trim(settings.currentSettings().historyLimit)
        }
        syncScheduler.start()
    }
}
