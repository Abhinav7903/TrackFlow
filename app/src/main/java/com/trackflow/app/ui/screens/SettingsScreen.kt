package com.trackflow.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackflow.app.BuildConfig
import com.trackflow.app.data.prefs.AppSettings
import com.trackflow.app.core.AppTheme
import com.trackflow.app.core.SyncInterval
import com.trackflow.app.core.SyncMode
import com.trackflow.app.core.TimeFormat
import com.trackflow.app.di.AppContainer
import com.trackflow.app.ui.components.ProviderMark
import com.trackflow.app.ui.components.SectionHeader
import com.trackflow.app.ui.components.StatusPill
import com.trackflow.app.ui.components.TrackFlowCard
import com.trackflow.app.ui.theme.Amber
import com.trackflow.app.ui.theme.Aqua
import com.trackflow.app.ui.theme.Danger
import com.trackflow.app.ui.theme.Ink
import com.trackflow.app.ui.theme.OutlineDark
import com.trackflow.app.ui.theme.Success
import com.trackflow.app.ui.theme.SurfaceDark
import com.trackflow.app.ui.theme.SurfaceHigh
import com.trackflow.app.ui.theme.TextPrimary
import com.trackflow.app.ui.theme.TextSecondary
import com.trackflow.app.ui.theme.TextTertiary
import com.trackflow.app.ui.theme.Violet
import com.trackflow.app.ui.viewmodel.SettingsUiState
import com.trackflow.app.ui.viewmodel.SettingsViewModel
import com.trackflow.app.ui.viewmodel.TrackFlowViewModelFactory

@Composable
fun SettingsScreen(
    container: AppContainer,
    factory: TrackFlowViewModelFactory,
    onOpenProviders: () -> Unit,
    onOpenIntegrations: () -> Unit,
) {
    val viewModel: SettingsViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    val lastMetadataAt = state.lastMetadataAt
    val syncError = state.syncState?.lastError

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 16.dp,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Local-first controls for tracking, publishing and appearance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        item {
            SectionHeader(title = "Provider & permissions")
        }

        item {
            TrackFlowCard {
                val provider = state.settings.selectedProvider
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProviderMark(provider = provider, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = provider?.displayName ?: "No provider selected",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = provider?.packageName ?: "Choose exactly one supported app",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                            fontFamily = if (provider != null) FontFamily.Monospace else FontFamily.Default,
                        )
                    }
                    StatusPill(
                        text = if (state.providerInstalled) "Installed" else "Check install",
                        tone = if (state.providerInstalled) Success else TextTertiary,
                    )
                }
                Spacer(Modifier.height(14.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.MusicNote,
                    title = "Manage provider",
                    description = "Spotify, Apple Music or YouTube Music",
                    onClick = onOpenProviders,
                )
                Spacer(Modifier.height(8.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Notification access",
                    description = if (state.notificationAccess) {
                        "Granted · listener ${if (state.serviceConnected) "active" else "ready"}"
                    } else {
                        "Required to read playback metadata"
                    },
                    tone = if (state.notificationAccess) Success else Amber,
                    onClick = viewModel::openNotificationSettings,
                )
                if (lastMetadataAt != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Last metadata received ${TimeFormat.relative(lastMetadataAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "Synchronization",
                subtitle = "Automatic publishing is separate from recording. Recording never waits for GitHub.",
            )
        }

        item {
            TrackFlowCard {
                Text(
                    text = "Interval",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SyncInterval.entries.forEach { interval ->
                        ChoicePill(
                            label = interval.label,
                            selected = state.settings.sync.interval == interval,
                            onClick = { viewModel.setInterval(interval) },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Mode",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(8.dp))
                SyncMode.entries.forEach { mode ->
                    ModeRow(
                        mode = mode,
                        selected = state.settings.sync.mode == mode,
                        onClick = { viewModel.setMode(mode) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                ToggleRow(
                    title = "Automatic sync",
                    description = "Run the selected interval while GitHub is connected.",
                    checked = state.settings.sync.automaticSyncEnabled,
                    enabled = state.settings.sync.mode != SyncMode.MANUAL,
                    onCheckedChange = viewModel::setAutomaticSync,
                )
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "Immediate sync",
                    description = "Publish after a qualifying playback change, debounced briefly.",
                    checked = state.settings.sync.immediateSyncEnabled,
                    enabled = state.settings.sync.automaticActive,
                    onCheckedChange = viewModel::setImmediateSync,
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Track history limit",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = "${state.settings.historyLimit} recent tracks published",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Stepper(
                        value = state.settings.historyLimit,
                        minimum = AppSettings.MIN_HISTORY_LIMIT,
                        maximum = AppSettings.MAX_HISTORY_LIMIT,
                        step = 5,
                        onChange = viewModel::setHistoryLimit,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Last sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = state.syncState?.lastSuccessAt?.let { TimeFormat.absolute(it) } ?: "Never",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                        )
                        if (syncError != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = syncError,
                                style = MaterialTheme.typography.labelSmall,
                                color = Danger,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Next",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = if (state.settings.sync.mode == SyncMode.MANUAL) {
                                "Manual"
                            } else {
                                TimeFormat.nextScheduled(state.syncState?.nextScheduledAt)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        viewModel.syncNow()
                        Toast.makeText(context, "Manual sync queued", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Ink),
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sync now", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            SectionHeader(title = "GitHub integration")
        }

        item {
            TrackFlowCard {
                SettingsActionRow(
                    icon = Icons.Rounded.Hub,
                    title = if (state.githubConnected) {
                        "${state.settings.githubOwner}/${state.settings.githubRepo}"
                    } else {
                        "Connect a repository"
                    },
                    description = if (state.githubConnected) {
                        "${state.settings.githubBranch}:${state.settings.githubPath}"
                    } else {
                        "Publish JSON to a repository you own"
                    },
                    tone = if (state.githubConnected) Aqua else TextTertiary,
                    onClick = onOpenIntegrations,
                )
                if (state.githubConnected) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(text = "${state.pendingCount} pending", tone = if (state.pendingCount > 0) Amber else Success)
                        StatusPill(
                            text = "Validated ${state.settings.githubValidatedAt?.let { TimeFormat.relative(it) } ?: "recently"}",
                            tone = TextSecondary,
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Appearance")
        }

        item {
            TrackFlowCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = Violet, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeChoice(
                        label = "Dark",
                        icon = Icons.Rounded.DarkMode,
                        selected = state.settings.theme == AppTheme.DARK,
                        onClick = { viewModel.setTheme(AppTheme.DARK) },
                        modifier = Modifier.weight(1f),
                    )
                    ThemeChoice(
                        label = "Light",
                        icon = Icons.Rounded.LightMode,
                        selected = state.settings.theme == AppTheme.LIGHT,
                        onClick = { viewModel.setTheme(AppTheme.LIGHT) },
                        modifier = Modifier.weight(1f),
                    )
                    ThemeChoice(
                        label = "System",
                        icon = Icons.Rounded.SettingsBrightness,
                        selected = state.settings.theme == AppTheme.SYSTEM,
                        onClick = { viewModel.setTheme(AppTheme.SYSTEM) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            SectionHeader(title = "Local data")
        }

        item {
            TrackFlowCard {
                SettingsActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    title = "Clear current playback state",
                    description = "Removes the now-playing snapshot. History is untouched.",
                    tone = TextSecondary,
                    onClick = viewModel::clearNowPlaying,
                )
                Spacer(Modifier.height(10.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    title = "Clear listening history",
                    description = "Deletes local plays and queues an empty publishing sync.",
                    tone = Danger,
                    onClick = { confirmClear = true },
                )
            }
        }

        item {
            SectionHeader(title = "About")
        }

        item {
            TrackFlowCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = Aqua, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TrackFlow ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Debug build · local-first Android app",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(15.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "No analytics, no ads, no accounts. Playback metadata stays on this device until you explicitly publish it to your own GitHub repository.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = SurfaceDark,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Clear listening history?") },
            text = {
                Text("Every local play will be removed. If GitHub is connected, the published document will be updated on the next sync. This cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        viewModel.clearHistory()
                    },
                ) {
                    Text("Clear history", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun ChoicePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (selected) Violet.copy(alpha = 0.18f) else SurfaceHigh,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) Violet.copy(alpha = 0.6f) else OutlineDark,
        ),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Violet else TextSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun ModeRow(mode: SyncMode, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .background(if (selected) Violet.copy(alpha = 0.10f) else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) Violet else OutlineDark, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(Violet),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = mode.label,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
            Text(
                text = mode.description,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) TextPrimary else TextTertiary,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink,
                checkedTrackColor = Violet,
                uncheckedThumbColor = TextTertiary,
                uncheckedTrackColor = SurfaceHigh,
                uncheckedBorderColor = OutlineDark,
            ),
        )
    }
}

@Composable
private fun Stepper(
    value: Int,
    minimum: Int,
    maximum: Int,
    step: Int,
    onChange: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton(label = "−", enabled = value > minimum) {
            onChange((value - step).coerceAtLeast(minimum))
        }
        Text(
            text = "$value",
            modifier = Modifier.width(40.dp),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        StepButton(label = "+", enabled = value < maximum) {
            onChange((value + step).coerceAtMost(maximum))
        }
    }
}

@Composable
private fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = SurfaceHigh,
        border = androidx.compose.foundation.BorderStroke(1.dp, OutlineDark),
        modifier = Modifier
            .size(34.dp)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) TextPrimary else TextTertiary,
            )
        }
    }
}

@Composable
private fun ThemeChoice(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Violet.copy(alpha = 0.16f) else SurfaceHigh,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) Violet.copy(alpha = 0.55f) else OutlineDark,
        ),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) Violet else TextSecondary,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Violet else TextSecondary,
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    tone: Color = TextSecondary,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(tone.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}
