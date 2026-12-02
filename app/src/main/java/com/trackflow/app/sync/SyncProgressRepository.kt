package com.trackflow.app.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SyncLiveStatus(
    val active: Boolean = false,
    val queued: Boolean = false,
    val stage: SyncStage = SyncStage.IDLE,
    val message: String? = null,
    val lastMessage: String? = null,
    val lastFailed: Boolean = false,
    val updatedAt: Long = 0L,
)

/** In-process progress shown on the synchronization dashboard. */
class SyncProgressRepository {
    private val state = MutableStateFlow(SyncLiveStatus())
    val status: StateFlow<SyncLiveStatus> = state.asStateFlow()

    fun queued(message: String) {
        state.value = SyncLiveStatus(
            active = false,
            queued = true,
            stage = SyncStage.QUEUED,
            message = message,
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun started() {
        state.value = state.value.copy(
            active = true,
            queued = false,
            stage = SyncStage.LOCKING,
            message = "Starting synchronization",
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun stage(stage: SyncStage) {
        state.value = state.value.copy(
            active = true,
            queued = false,
            stage = stage,
            message = stage.label,
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun finished(message: String, failed: Boolean = false) {
        state.value = SyncLiveStatus(
            active = false,
            queued = false,
            stage = SyncStage.IDLE,
            lastMessage = message,
            lastFailed = failed,
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun reset() {
        state.value = SyncLiveStatus()
    }
}
