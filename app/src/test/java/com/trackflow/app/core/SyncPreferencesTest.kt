package com.trackflow.app.core

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SyncPreferencesTest {

    @Test
    fun `sync mode round-trips every storage value`() {
        SyncMode.entries.forEach { mode ->
            assertThat(SyncMode.fromStorage(mode.storageValue)).isEqualTo(mode)
        }
    }

    @Test
    fun `unknown or missing sync mode falls back to track changes`() {
        assertThat(SyncMode.fromStorage(null)).isEqualTo(SyncMode.TRACK_CHANGES)
        assertThat(SyncMode.fromStorage("something-else")).isEqualTo(SyncMode.TRACK_CHANGES)
    }

    @Test
    fun `interval resolves known minutes and falls back to the default`() {
        assertThat(SyncInterval.fromMinutes(5)).isEqualTo(SyncInterval.FIVE)
        assertThat(SyncInterval.fromMinutes(15)).isEqualTo(SyncInterval.FIFTEEN)
        assertThat(SyncInterval.fromMinutes(30)).isEqualTo(SyncInterval.THIRTY)
        assertThat(SyncInterval.fromMinutes(60)).isEqualTo(SyncInterval.SIXTY)
        assertThat(SyncInterval.fromMinutes(null)).isEqualTo(SyncInterval.DEFAULT)
        assertThat(SyncInterval.fromMinutes(7)).isEqualTo(SyncInterval.DEFAULT)
    }

    @Test
    fun `theme round-trips and falls back to dark`() {
        AppTheme.entries.forEach { theme ->
            assertThat(AppTheme.fromStorage(theme.storageValue)).isEqualTo(theme)
        }
        assertThat(AppTheme.fromStorage(null)).isEqualTo(AppTheme.DARK)
        assertThat(AppTheme.fromStorage("sepia")).isEqualTo(AppTheme.DARK)
    }

    @Test
    fun `automatic sync is active only when enabled and not manual`() {
        assertThat(SyncPreferences().automaticActive).isTrue()
        assertThat(SyncPreferences(automaticSyncEnabled = false).automaticActive).isFalse()
        assertThat(SyncPreferences(mode = SyncMode.MANUAL).automaticActive).isFalse()
        assertThat(
            SyncPreferences(mode = SyncMode.MANUAL, automaticSyncEnabled = true).automaticActive,
        ).isFalse()
        assertThat(
            SyncPreferences(mode = SyncMode.TRACK_AND_STATE, automaticSyncEnabled = true).automaticActive,
        ).isTrue()
    }
}
