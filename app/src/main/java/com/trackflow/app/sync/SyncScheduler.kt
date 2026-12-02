package com.trackflow.app.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.trackflow.app.core.SyncMode
import com.trackflow.app.core.SyncPreferences
import com.trackflow.app.data.prefs.SettingsRepository
import com.trackflow.app.data.repository.GitHubConfigRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * WorkManager-backed scheduling.
 *
 * WorkManager's periodic minimum is 15 minutes, so TrackFlow uses a persisted
 * one-time chain for all intervals (including 5 minutes). Each successful run
 * enqueues the next one. WorkManager and Room state both survive process death
 * and reboot; catch-up scheduling happens whenever the app starts.
 */
class SyncScheduler(
    context: Context,
    private val settings: SettingsRepository,
    private val githubConfig: GitHubConfigRepository,
    private val syncStore: SyncStore,
    private val progress: SyncProgressRepository,
    private val scope: CoroutineScope,
) : com.trackflow.app.data.repository.PlaybackSyncTrigger {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    fun start() {
        scope.launch {
            combine(
                settings.settingsFlow,
                githubConfig.isConnectedFlow,
            ) { appSettings, connected -> appSettings.sync to connected }
                .distinctUntilChanged()
                .collect { (sync, connected) -> reconcile(sync, connected) }
        }
    }

    override suspend fun onPlaybackChanged(
        trackChanged: Boolean,
        stateChanged: Boolean,
        metadataChanged: Boolean,
    ) {
        val appSettings = settings.currentSettings()
        if (!appSettings.sync.automaticActive || !appSettings.sync.immediateSyncEnabled) return
        if (!githubConfig.isConnectedFlow.first()) return
        val shouldPublish = when (appSettings.sync.mode) {
            SyncMode.TRACK_CHANGES -> trackChanged
            SyncMode.TRACK_AND_STATE -> trackChanged || stateChanged
            SyncMode.MANUAL -> false
        }
        if (!shouldPublish) return
        progress.queued("Playback change queued for sync")
        enqueueOneTime(
            name = EVENT_WORK,
            trigger = SyncTrigger.EVENT,
            delayMillis = EVENT_DEBOUNCE_MILLIS,
            policy = ExistingWorkPolicy.APPEND_OR_REPLACE,
        )
    }

    fun requestManualSync() {
        progress.queued("Manual sync queued. It will start when a network is available.")
        enqueueOneTime(
            name = MANUAL_WORK,
            trigger = SyncTrigger.MANUAL,
            delayMillis = 0,
            policy = ExistingWorkPolicy.KEEP,
        )
    }

    fun requestFollowUp() {
        scope.launch {
            progress.queued("New listening activity detected; follow-up sync queued")
            enqueueOneTime(
                name = FOLLOW_UP_WORK,
                trigger = SyncTrigger.FOLLOW_UP,
                delayMillis = 2_000,
                policy = ExistingWorkPolicy.REPLACE,
            )
        }
    }

    suspend fun scheduleNextPeriodic(delayMillis: Long) {
        val now = System.currentTimeMillis()
        syncStore.setNextScheduledAt(now + delayMillis)
        enqueueOneTime(
            name = PERIODIC_WORK,
            trigger = SyncTrigger.PERIODIC,
            delayMillis = delayMillis,
            policy = ExistingWorkPolicy.APPEND_OR_REPLACE,
        )
    }

    suspend fun clearScheduledPeriodic() {
        workManager.cancelUniqueWork(PERIODIC_WORK)
        workManager.cancelUniqueWork(EVENT_WORK)
        workManager.cancelUniqueWork(FOLLOW_UP_WORK)
        syncStore.setNextScheduledAt(null)
    }

    private suspend fun reconcile(sync: SyncPreferences, connected: Boolean) {
        val shouldSchedule = connected && sync.automaticActive
        if (!shouldSchedule) {
            clearScheduledPeriodic()
            return
        }
        val state = syncStore.state()
        val now = System.currentTimeMillis()
        val nextScheduled = state.nextScheduledAt
        if (nextScheduled != null && nextScheduled > now) return
        if (state.nextRetryAt != null && state.nextRetryAt > now) return

        val intervalMillis = sync.interval.minutes * 60_000L
        val lastSuccess = state.lastSuccessAt
        val desiredDelay = if (lastSuccess == null) {
            0L
        } else {
            (lastSuccess + intervalMillis - now).coerceAtLeast(0L)
        }
        syncStore.setNextScheduledAt(now + desiredDelay)
        enqueueOneTime(
            name = PERIODIC_WORK,
            trigger = SyncTrigger.PERIODIC,
            delayMillis = desiredDelay,
            policy = ExistingWorkPolicy.KEEP,
        )
    }

    private fun enqueueOneTime(
        name: String,
        trigger: SyncTrigger,
        delayMillis: Long,
        policy: ExistingWorkPolicy,
    ) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setInputData(
                workDataOf(
                    SyncWorker.KEY_TRIGGER to trigger.name,
                    SyncWorker.KEY_PERIODIC_CHAIN to (trigger == SyncTrigger.PERIODIC),
                ),
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .addTag(TAG_SYNC)
            .build()
        workManager.enqueueUniqueWork(name, policy, request)
    }

    companion object {
        const val TAG_SYNC = "trackflow-sync"
        const val PERIODIC_WORK = "trackflow-periodic-sync"
        const val EVENT_WORK = "trackflow-event-sync"
        const val MANUAL_WORK = "trackflow-manual-sync"
        const val FOLLOW_UP_WORK = "trackflow-followup-sync"
        const val EVENT_DEBOUNCE_MILLIS = 10_000L
    }
}
