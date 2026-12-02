package com.trackflow.app.core

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProviderStatusResolverTest {

    private fun input(
        installed: Boolean = true,
        notificationAccessGranted: Boolean = true,
        selected: Boolean = true,
        hasCurrentTrack: Boolean = false,
        isPlaying: Boolean = false,
        hasRecentMetadata: Boolean = false,
        serviceConnected: Boolean = false,
        errorMessage: String? = null,
    ) = ProviderStatusInput(
        installed = installed,
        notificationAccessGranted = notificationAccessGranted,
        selected = selected,
        hasCurrentTrack = hasCurrentTrack,
        isPlaying = isPlaying,
        hasRecentMetadata = hasRecentMetadata,
        serviceConnected = serviceConnected,
        errorMessage = errorMessage,
    )

    @Test
    fun `not installed wins over every other signal`() {
        val result = input(
            installed = false,
            selected = true,
            hasCurrentTrack = true,
            isPlaying = true,
            serviceConnected = true,
        ).resolve()
        assertThat(result.status).isEqualTo(ProviderStatus.NOT_INSTALLED)
    }

    @Test
    fun `installed but unselected is only installed, never connected`() {
        val result = input(installed = true, selected = false, serviceConnected = true).resolve()
        assertThat(result.status).isEqualTo(ProviderStatus.INSTALLED)
    }

    @Test
    fun `selected without notification access requires permission`() {
        val result = input(
            selected = true,
            notificationAccessGranted = false,
            hasCurrentTrack = true,
            isPlaying = true,
        ).resolve()
        assertThat(result.status).isEqualTo(ProviderStatus.PERMISSION_REQUIRED)
    }

    @Test
    fun `metadata for a selected provider is connected only while playing`() {
        val playing = input(hasCurrentTrack = true, isPlaying = true).resolve()
        val paused = input(hasCurrentTrack = true, isPlaying = false).resolve()
        assertThat(playing.status).isEqualTo(ProviderStatus.CONNECTED)
        assertThat(paused.status).isEqualTo(ProviderStatus.DETECTING_PLAYBACK)
    }

    @Test
    fun `recent metadata is detection, not connection`() {
        val result = input(hasRecentMetadata = true, serviceConnected = true).resolve()
        assertThat(result.status).isEqualTo(ProviderStatus.DETECTING_PLAYBACK)
    }

    @Test
    fun `no playback yet waits without claiming connection`() {
        val result = input(selected = true, serviceConnected = true).resolve()
        assertThat(result.status).isEqualTo(ProviderStatus.WAITING_FOR_PLAYBACK)
    }

    @Test
    fun `explicit detection error is surfaced`() {
        val result = input(serviceConnected = true, errorMessage = "No track title in the notification").resolve()
        assertThat(result.status).isEqualTo(ProviderStatus.ERROR)
        assertThat(result.detail).contains("title")
    }
}
