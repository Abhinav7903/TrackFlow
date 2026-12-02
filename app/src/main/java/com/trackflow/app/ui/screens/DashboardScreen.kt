package com.trackflow.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.core.TimeFormat
import com.trackflow.app.data.prefs.GitHubConfig
import com.trackflow.app.data.repository.TrackEventEntityView
import com.trackflow.app.di.AppContainer
import com.trackflow.app.ui.components.NoticeBanner
import com.trackflow.app.ui.components.ProviderMark
import com.trackflow.app.ui.components.ProviderPill
import com.trackflow.app.ui.components.SectionHeader
import com.trackflow.app.ui.components.StatusPill
import com.trackflow.app.ui.components.TrackArtwork
import com.trackflow.app.ui.components.TrackFlowCard
import com.trackflow.app.ui.components.TrackRow
import com.trackflow.app.ui.components.artworkModel
import com.trackflow.app.ui.theme.Amber
import com.trackflow.app.ui.theme.Aqua
import com.trackflow.app.ui.theme.Danger
import com.trackflow.app.ui.theme.Ink
import com.trackflow.app.ui.theme.InkElevated
import com.trackflow.app.ui.theme.OutlineDark
import com.trackflow.app.ui.theme.Success
import com.trackflow.app.ui.theme.SurfaceHigh
import com.trackflow.app.ui.theme.TextPrimary
import com.trackflow.app.ui.theme.TextSecondary
import com.trackflow.app.ui.theme.TextTertiary
import com.trackflow.app.ui.theme.Violet
import com.trackflow.app.ui.viewmodel.DashboardUiState
import com.trackflow.app.ui.viewmodel.DashboardViewModel
import com.trackflow.app.ui.viewmodel.NowPlayingView
import com.trackflow.app.ui.viewmodel.TrackFlowViewModelFactory

@Composable
fun DashboardScreen(
    container: AppContainer,
    factory: TrackFlowViewModelFactory,
    onOpenProviders: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val viewModel: DashboardViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val providerError = state.providerError

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { DashboardHeader(state = state, onOpenSettings = onOpenSettings) }

        if (state.provider == null) {
            item { NoProviderCard(onOpenProviders = onOpenProviders) }
        } else {
            item {
                NowPlayingCard(
                    state = state,
                    onOpenProviders = onOpenProviders,
                    onOpenProvider = {
                        val opened = viewModel.openProvider(context)
                        if (!opened) {
                            Toast.makeText(
                                context,
                                "${state.provider?.displayName ?: "The provider"} could not be opened.",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
            }
            if (!state.providerInstalled) {
                item {
                    NoticeBanner(
                        message = "${state.provider?.displayName ?: "This provider"} is not installed on this device. Install it, then return here.",
                        isError = true,
                    )
                }
            }
            if (state.permissionRequired) {
                item {
                    PermissionCard(onOpenNotificationSettings = viewModel::openNotificationSettings)
                }
            }
            if (providerError != null) {
                item {
                    Column {
                        NoticeBanner(message = providerError, isError = true)
                        TextButton(onClick = viewModel::dismissProviderError) {
                            Text("Dismiss", color = TextSecondary)
                        }
                    }
                }
            }
        }

        item {
            SyncOverviewCard(
                state = state,
                onSyncNow = viewModel::syncNow,
                onOpenIntegrations = onOpenIntegrations,
            )
        }

        item {
            SectionHeader(
                title = "Recently played",
                subtitle = if (state.totalCount == 0) {
                    "Unique tracks appear here as you listen"
                } else {
                    "${state.totalCount} plays recorded · ${state.pendingCount} waiting to sync"
                },
                action = {
                    if (state.recent.isNotEmpty()) {
                        TextButton(onClick = onOpenHistory) { Text("See all", color = Violet) }
                    }
                },
            )
        }

        if (state.recent.isEmpty()) {
            item {
                EmptyRecentCard()
            }
        } else {
            items(state.recent.take(4), key = { it.id }) { track ->
                RecentTrackRow(track)
            }
        }
    }
}

@Composable
private fun DashboardHeader(state: DashboardUiState, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(Violet, Aqua))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "TrackFlow",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = when {
                    state.provider == null -> "Choose a provider to begin"
                    state.permissionRequired -> "Notification access required"
                    state.serviceConnected -> "Listening live"
                    else -> "Waiting for the listener service"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (state.serviceConnected && !state.permissionRequired) Aqua else TextTertiary,
            )
        }
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextSecondary)
        }
    }
}

@Composable
private fun NoProviderCard(onOpenProviders: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.linearGradient(
                    listOf(Violet.copy(alpha = 0.22f), SurfaceHigh, InkElevated),
                ),
            )
            .border(1.dp, Violet.copy(alpha = 0.30f), MaterialTheme.shapes.large)
            .padding(22.dp),
    ) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MusicProvider.entries.forEach { ProviderMark(provider = it, size = 38.dp) }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Pick the music app you actually use.",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "TrackFlow monitors exactly one supported provider. No generic media history, no guessing.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onOpenProviders,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Ink),
            ) {
                Text("Choose a provider", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun NowPlayingCard(
    state: DashboardUiState,
    onOpenProviders: () -> Unit,
    onOpenProvider: () -> Unit,
) {
    val current = state.nowPlaying
    val provider = state.provider
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.linearGradient(
                    listOf(
                        Violet.copy(alpha = 0.26f),
                        SurfaceHigh,
                        provider?.let { Color(it.brandColor).copy(alpha = 0.10f) } ?: InkElevated,
                    ),
                ),
            )
            .border(1.dp, Violet.copy(alpha = 0.22f), MaterialTheme.shapes.large)
            .padding(18.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProviderPill(provider = provider)
                Spacer(Modifier.weight(1f))
                EqualizerBars(playing = current?.isPlaying == true, modifier = Modifier.padding(end = 10.dp))
                StatusPill(
                    text = when {
                        current == null -> "Waiting"
                        current.isPlaying -> "Playing"
                        else -> "Paused"
                    },
                    tone = if (current?.isPlaying == true) Success else Amber,
                )
            }
            Spacer(Modifier.height(16.dp))
            if (current == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrackArtwork(model = null, provider = provider, size = 76.dp, corner = 20.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Waiting for playback",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Start a track in ${provider?.displayName ?: "your provider"}. TrackFlow never invents a now-playing entry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onOpenProvider,
                        enabled = state.providerInstalled,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Ink),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open ${provider?.displayName ?: "provider"}")
                    }
                    OutlinedButton(onClick = onOpenProviders, shape = CircleShape) {
                        Text("Change")
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrackArtwork(
                        model = artworkModel(current.artworkLocalPath, current.artworkUrl),
                        provider = current.provider,
                        size = 84.dp,
                        corner = 22.dp,
                    )
                    Spacer(Modifier.width(15.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = current.artist ?: "Unknown artist",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!current.album.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = current.album,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (current.durationMs != null && current.positionMs != null && current.durationMs > 0) {
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = {
                            (current.positionMs.toFloat() / current.durationMs.toFloat()).coerceIn(0f, 1f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape),
                        color = Aqua,
                        trackColor = Color(0xFF2A2F3B),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            TimeFormat.duration(current.positionMs) ?: "0:00",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            TimeFormat.duration(current.durationMs) ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Started ${TimeFormat.relative(current.startedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(onOpenNotificationSettings: () -> Unit) {
    TrackFlowCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Amber.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.NotificationsOff,
                    contentDescription = null,
                    tint = Amber,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Notification access is off",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = "Required to read playback metadata from the selected provider.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onOpenNotificationSettings,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Ink),
        ) {
            Text("Open notification access", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SyncOverviewCard(
    state: DashboardUiState,
    onSyncNow: () -> Unit,
    onOpenIntegrations: () -> Unit,
) {
    TrackFlowCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Violet.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (state.githubConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = if (state.githubConnected) Violet else TextTertiary,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "GitHub sync",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = if (state.githubConnected) {
                        state.githubConfig?.repositoryLabel ?: "Connected"
                    } else {
                        "Not connected — plays are stored locally"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            StatusPill(
                text = if (state.githubConnected) "Connected" else "Local only",
                tone = if (state.githubConnected) Success else TextTertiary,
            )
        }

        if (state.githubConnected) {
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                SyncStat(
                    label = "Last sync",
                    value = state.syncState?.lastSuccessAt?.let { TimeFormat.relative(it) } ?: "Not yet",
                    modifier = Modifier.weight(1f),
                )
                SyncStat(
                    label = "Pending",
                    value = "${state.pendingCount}",
                    modifier = Modifier.weight(1f),
                    tone = if (state.pendingCount > 0) Amber else TextPrimary,
                )
                SyncStat(
                    label = "Next",
                    value = when {
                        state.syncPreferences.mode == com.trackflow.app.core.SyncMode.MANUAL -> "Manual"
                        state.syncState?.nextScheduledAt != null ->
                            TimeFormat.nextScheduled(state.syncState?.nextScheduledAt)
                        else -> "Waiting"
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            val syncState = state.syncState
            val error = syncState?.lastError
            if (error != null && !state.live.active) {
                Spacer(Modifier.height(12.dp))
                NoticeBanner(message = error, isError = true)
            }
            if (state.live.active || state.live.queued) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape),
                    color = Aqua,
                    trackColor = Color(0xFF2A2F3B),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.live.message ?: state.live.lastMessage ?: "Syncing…",
                    style = MaterialTheme.typography.labelSmall,
                    color = Aqua,
                )
            } else if (state.live.lastMessage != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = state.live.lastMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.live.lastFailed) Danger else TextTertiary,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onSyncNow,
                    modifier = Modifier.weight(1f),
                    enabled = !state.live.active,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Ink),
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sync now", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onOpenIntegrations,
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                ) {
                    Text("Manage")
                }
            }
        } else {
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Publish a clean JSON document to your own repository. Every play is saved before any network call.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onOpenIntegrations,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Ink),
            ) {
                Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Connect GitHub", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SyncStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    tone: Color = TextPrimary,
) {
    Column(modifier = modifier) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = tone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RecentTrackRow(track: TrackEventEntityView) {
    TrackRow(
        title = track.title,
        artist = track.artist,
        album = track.album,
        artwork = artworkModel(track.artworkLocalPath, track.artworkUrl),
        provider = MusicProvider.fromId(track.provider),
        trailingTitle = TimeFormat.relative(track.playedAt),
        trailingSubtitle = if (track.synced) "Synced" else "Local",
        trailingTone = if (track.synced) TextTertiary else Amber,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun EmptyRecentCard() {
    TrackFlowCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(SurfaceHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = Violet,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(13.dp))
            Column {
                Text(
                    text = "No plays recorded yet",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = "Play a track in your selected provider and it will appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
    }
}
