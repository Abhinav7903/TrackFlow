package com.trackflow.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.trackflow.app.TrackFlowApplication
import kotlinx.coroutines.flow.first

class SyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val application = applicationContext as? TrackFlowApplication ?: return Result.failure()
        val container = application.container
        val trigger = runCatching {
            SyncTrigger.valueOf(inputData.getString(KEY_TRIGGER) ?: SyncTrigger.MANUAL.name)
        }.getOrDefault(SyncTrigger.MANUAL)
        val isPeriodicChain = inputData.getBoolean(KEY_PERIODIC_CHAIN, false)

        container.syncProgress.started()
        val appSettings = container.settings.currentSettings()
        val config = container.gitHubConfigRepository.configFlow.first()
        val token = container.secretStore.token()
        if (config == null || token.isNullOrBlank()) {
            container.syncProgress.finished("GitHub is not connected. Local tracking continues.", failed = true)
            if (isPeriodicChain) container.syncStore.setNextScheduledAt(null)
            return Result.success()
        }

        val result = container.syncEngine.sync(
            request = SyncRequest(
                config = config,
                token = token,
                provider = appSettings.selectedProvider,
                historyLimit = appSettings.historyLimit,
                trigger = trigger,
            ),
            onStage = container.syncProgress::stage,
        )

        return when (result) {
            is SyncResult.Success -> {
                val message = if (result.committed) {
                    val sha = result.commit?.sha.orEmpty().take(7)
                    "Published to GitHub${if (sha.isNotBlank()) " (commit $sha)" else ""}"
                } else {
                    "Already up to date — no commit created"
                }
                container.syncProgress.finished(message)
                reschedulePeriodicIfNeeded(container, appSettings.sync.interval.minutes, isPeriodicChain)
                if (result.followUpRequired) container.syncScheduler.requestFollowUp()
                Result.success()
            }

            is SyncResult.Busy -> {
                container.syncProgress.finished(result.message)
                reschedulePeriodicIfNeeded(container, appSettings.sync.interval.minutes, isPeriodicChain)
                Result.success()
            }

            is SyncResult.Failure -> {
                if (result.retryable) {
                    container.syncProgress.finished(
                        "${result.message} Retrying with exponential backoff.",
                        failed = true,
                    )
                    if (isPeriodicChain) container.syncStore.setNextScheduledAt(null)
                    Result.retry()
                } else {
                    container.syncProgress.finished(result.message, failed = true)
                    reschedulePeriodicIfNeeded(container, appSettings.sync.interval.minutes, isPeriodicChain)
                    Result.failure()
                }
            }
        }
    }

    private suspend fun reschedulePeriodicIfNeeded(
        container: com.trackflow.app.di.AppContainer,
        intervalMinutes: Int,
        isPeriodicChain: Boolean,
    ) {
        if (!isPeriodicChain) return
        val latest = container.settings.currentSettings()
        val connected = container.gitHubConfigRepository.isConnectedFlow.first()
        if (latest.sync.automaticActive && connected) {
            container.syncScheduler.scheduleNextPeriodic(intervalMinutes * 60_000L)
        } else {
            container.syncStore.setNextScheduledAt(null)
        }
    }

    companion object {
        const val KEY_TRIGGER = "trigger"
        const val KEY_PERIODIC_CHAIN = "periodic_chain"
    }
}
