package com.trackflow.app.data.repository

import com.trackflow.app.core.MusicProvider
import com.trackflow.app.data.local.TrackFlowDatabase
import com.trackflow.app.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.first

/**
 * Changing provider clears only the previous provider's live state.
 * History is always preserved and no unrelated package is ever subscribed to.
 */
class ProviderManager(
    private val settings: SettingsRepository,
    private val database: TrackFlowDatabase,
    private val health: ProviderHealthRepository,
) {
    suspend fun select(provider: MusicProvider) {
        val previous = settings.selectedProviderFlow.first()
        settings.setSelectedProvider(provider)
        if (previous != provider) {
            if (previous != null) {
                database.nowPlayingDao().clearForProvider(previous.id)
                health.clearError(previous)
            }
            health.reset(provider)
            database.syncStateDao().bumpRevision()
        }
    }

    suspend fun clearNowPlaying() {
        database.nowPlayingDao().clear()
        database.syncStateDao().bumpRevision()
    }
}
