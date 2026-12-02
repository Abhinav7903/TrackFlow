package com.trackflow.app.data.repository

import com.trackflow.app.core.MusicProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

data class ProviderHealth(
    val serviceConnected: Boolean = false,
    val lastMetadataAt: Long? = null,
    val lastError: String? = null,
)

/**
 * Ephemeral, in-process health signals from the notification listener.
 * Historical playback remains in Room; this only powers connection badges.
 */
class ProviderHealthRepository {
    private val health = MutableStateFlow<Map<MusicProvider, ProviderHealth>>(
        MusicProvider.entries.associateWith { ProviderHealth() },
    )

    val serviceConnected: Boolean
        get() = health.value.values.firstOrNull()?.serviceConnected == true

    fun observe(provider: MusicProvider): Flow<ProviderHealth> =
        health.map { it[provider] ?: ProviderHealth() }

    fun all(): Flow<Map<MusicProvider, ProviderHealth>> = health

    fun setServiceConnected(connected: Boolean) = health.update { current ->
        current.mapValues { (_, value) -> value.copy(serviceConnected = connected) }
    }

    fun onMetadata(provider: MusicProvider, at: Long = System.currentTimeMillis()) = health.update { current ->
        current + (provider to (current[provider] ?: ProviderHealth()).copy(
            lastMetadataAt = at,
            lastError = null,
        ))
    }

    fun onError(provider: MusicProvider, message: String) = health.update { current ->
        current + (provider to (current[provider] ?: ProviderHealth()).copy(lastError = message))
    }

    fun clearError(provider: MusicProvider) = health.update { current ->
        current + (provider to (current[provider] ?: ProviderHealth()).copy(lastError = null))
    }

    fun reset(provider: MusicProvider) = health.update { current ->
        current + (provider to (current[provider] ?: ProviderHealth()).copy(
            lastMetadataAt = null,
            lastError = null,
        ))
    }
}
