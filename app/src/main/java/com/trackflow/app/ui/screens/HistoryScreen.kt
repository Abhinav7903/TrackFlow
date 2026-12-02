package com.trackflow.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.core.TimeFormat
import com.trackflow.app.data.repository.TrackEventEntityView
import com.trackflow.app.di.AppContainer
import com.trackflow.app.ui.components.EmptyState
import com.trackflow.app.ui.components.StatusPill
import com.trackflow.app.ui.components.TrackRow
import com.trackflow.app.ui.components.artworkModel
import com.trackflow.app.ui.theme.Amber
import com.trackflow.app.ui.theme.Aqua
import com.trackflow.app.ui.theme.Danger
import com.trackflow.app.ui.theme.Ink
import com.trackflow.app.ui.theme.OutlineDark
import com.trackflow.app.ui.theme.SurfaceDark
import com.trackflow.app.ui.theme.TextPrimary
import com.trackflow.app.ui.theme.TextSecondary
import com.trackflow.app.ui.theme.TextTertiary
import com.trackflow.app.ui.theme.Violet
import com.trackflow.app.ui.viewmodel.HistoryViewModel
import com.trackflow.app.ui.viewmodel.TrackFlowViewModelFactory

@Composable
fun HistoryScreen(
    container: AppContainer,
    factory: TrackFlowViewModelFactory,
) {
    val viewModel: HistoryViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    val dayGroups = remember(state.tracks) {
        state.tracks.groupBy { TimeFormat.dayLabel(it.playedAt) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 16.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Listening history",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Recorded locally first. Deduplicated by provider, title, artist and album.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search title, artist or album", color = TextTertiary) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = TextTertiary)
                },
                trailingIcon = {
                    if (state.query.isNotBlank()) {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextTertiary)
                        }
                    }
                },
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Violet,
                    unfocusedBorderColor = OutlineDark,
                    focusedContainerColor = SurfaceDark,
                    unfocusedContainerColor = SurfaceDark,
                    cursorColor = Violet,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(text = "${state.tracks.size} shown", tone = Violet)
                StatusPill(text = "${state.totalCount} plays", tone = Aqua)
                StatusPill(
                    text = "${state.pendingCount} pending",
                    tone = if (state.pendingCount > 0) Amber else TextTertiary,
                )
                Spacer(Modifier.weight(1f))
                StatusPill(text = "Keep ${state.historyLimit}", tone = TextSecondary)
            }
        }

        if (state.tracks.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.History,
                    title = if (state.query.isBlank()) "No plays recorded yet" else "No matches",
                    message = if (state.query.isBlank()) {
                        "Select a provider, grant notification access and play a track. It will appear here within seconds."
                    } else {
                        "Try a different title, artist or album. Search only looks at recorded history."
                    },
                )
            }
        } else {
            dayGroups.forEach { (day, tracks) ->
                item(key = "day-header-$day") {
                    DayHeader(day = day, count = tracks.size)
                }
                items(tracks, key = { it.id }) { track ->
                    HistoryTrackCard(track)
                }
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = SurfaceDark,
                border = androidx.compose.foundation.BorderStroke(1.dp, OutlineDark),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "How deduplication works",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Replaying the same track updates its timestamp instead of adding a duplicate. Notification refreshes are ignored. A real stop/start session is a new play, and every pending play is retried until GitHub confirms it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { confirmClear = true },
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, Danger.copy(alpha = 0.45f)),
            ) {
                Text("Clear all history", color = Danger)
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
                Text("This removes every locally stored play. If GitHub is connected, an empty document will be published on the next sync. This cannot be undone.")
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
private fun DayHeader(day: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = day.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(OutlineDark.copy(alpha = 0.6f)),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = if (count == 1) "1 play" else "$count plays",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
        )
    }
}

@Composable
private fun HistoryTrackCard(track: TrackEventEntityView) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceDark.copy(alpha = 0.72f),
        border = androidx.compose.foundation.BorderStroke(1.dp, OutlineDark.copy(alpha = 0.7f)),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            TrackRow(
                title = track.title,
                artist = track.artist,
                album = track.album,
                artwork = artworkModel(track.artworkLocalPath, track.artworkUrl),
                provider = MusicProvider.fromId(track.provider),
                trailingTitle = TimeFormat.relative(track.playedAt),
                trailingSubtitle = if (track.synced) "Synced" else "Local only",
                trailingTone = if (track.synced) TextTertiary else Amber,
            )
        }
    }
}
