package com.trackflow.app.core

/** Synchronisation modes exposed in Settings. */
enum class SyncMode(val storageValue: String, val label: String, val description: String) {
    TRACK_CHANGES(
        "track_changes",
        "Track changes",
        "Publish when a unique track starts.",
    ),
    TRACK_AND_STATE(
        "track_and_state",
        "Track and playback state",
        "Publish on track changes, pause, resume and stop.",
    ),
    MANUAL(
        "manual",
        "Manual only",
        "Only publish when you tap Sync Now.",
    ),
    ;

    companion object {
        fun fromStorage(value: String?): SyncMode =
            entries.firstOrNull { it.storageValue == value } ?: TRACK_CHANGES
    }
}

enum class SyncInterval(val minutes: Int) {
    FIVE(5),
    FIFTEEN(15),
    THIRTY(30),
    SIXTY(60),
    ;

    val label: String get() = "$minutes min"

    companion object {
        val DEFAULT = FIFTEEN

        fun fromMinutes(value: Int?): SyncInterval =
            entries.firstOrNull { it.minutes == value } ?: DEFAULT
    }
}

enum class AppTheme(val storageValue: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System"),
    ;

    companion object {
        val DEFAULT = DARK

        fun fromStorage(value: String?): AppTheme =
            entries.firstOrNull { it.storageValue == value } ?: DEFAULT
    }
}

data class SyncPreferences(
    val mode: SyncMode = SyncMode.TRACK_CHANGES,
    val interval: SyncInterval = SyncInterval.DEFAULT,
    val automaticSyncEnabled: Boolean = true,
    val immediateSyncEnabled: Boolean = false,
) {
    val automaticActive: Boolean
        get() = automaticSyncEnabled && mode != SyncMode.MANUAL
}
