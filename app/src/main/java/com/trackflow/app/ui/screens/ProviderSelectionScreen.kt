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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.core.ProviderStatus
import com.trackflow.app.core.TimeFormat
import com.trackflow.app.di.AppContainer
import com.trackflow.app.ui.components.ProviderMark
import com.trackflow.app.ui.components.StatusPill
import com.trackflow.app.ui.theme.Amber
import com.trackflow.app.ui.theme.Aqua
import com.trackflow.app.ui.theme.Danger
import com.trackflow.app.ui.theme.Ink
import com.trackflow.app.ui.theme.OutlineDark
import com.trackflow.app.ui.theme.Success
import com.trackflow.app.ui.theme.SurfaceDark
import com.trackflow.app.ui.theme.TextPrimary
import com.trackflow.app.ui.theme.TextSecondary
import com.trackflow.app.ui.theme.TextTertiary
import com.trackflow.app.ui.theme.Violet
import com.trackflow.app.ui.viewmodel.ProviderItemState
import com.trackflow.app.ui.viewmodel.ProviderViewModel
import com.trackflow.app.ui.viewmodel.TrackFlowViewModelFactory

@Composable
fun ProviderSelectionScreen(
    container: AppContainer,
    factory: TrackFlowViewModelFactory,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val viewModel: ProviderViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 8.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextSecondary)
                }
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "Music provider",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDone) {
                    Text("Done", color = Violet)
                }
            }
        }

        item {
            Column {
                Text(
                    text = "One provider at a time.",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "TrackFlow reads playback metadata only from the provider you select. Notifications from every other app are discarded before parsing.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }

        if (!state.notificationAccess) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = Amber.copy(alpha = 0.10f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Amber.copy(alpha = 0.30f)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Amber,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Notification access is required. You can select a provider first, then grant access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                        )
                    }
                }
            }
        }

        items(state.items, key = { it.provider.id }) { item ->
            ProviderCard(
                item = item,
                notificationAccess = state.notificationAccess,
                onSelect = { viewModel.select(item.provider) },
                onGrant = viewModel::openNotificationSettings,
                onOpen = {
                    val opened = viewModel.openProvider(item.provider)
                    if (!opened) {
                        Toast.makeText(
                            context,
                            "${item.provider.displayName} could not be opened.",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = SurfaceDark,
                border = androidx.compose.foundation.BorderStroke(1.dp, OutlineDark),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Aqua,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Explicit package allow-list",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "com.spotify.music\ncom.apple.android.music\ncom.google.android.apps.youtube.music",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "No wildcard packages, no browser scraping and no developer API keys.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        item {
            Button(
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Ink),
            ) {
                Text(
                    text = if (state.selected == null) "Continue without a provider" else "Continue",
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun ProviderCard(
    item: ProviderItemState,
    notificationAccess: Boolean,
    onSelect: () -> Unit,
    onGrant: () -> Unit,
    onOpen: () -> Unit,
) {
    val accent = Color(item.provider.brandColor)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = SurfaceDark,
        border = androidx.compose.foundation.BorderStroke(
            width = if (item.selected) 1.5.dp else 1.dp,
            color = if (item.selected) Violet.copy(alpha = 0.65f) else OutlineDark,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProviderMark(provider = item.provider, size = 48.dp)
                Spacer(Modifier.width(13.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.provider.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.provider.shortDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                RadioButton(
                    selected = item.selected,
                    onClick = { if (item.installed) onSelect() },
                    enabled = item.installed,
                    colors = RadioButtonDefaults.colors(
                        selectedColor = Violet,
                        unselectedColor = TextTertiary,
                    ),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(
                    text = item.status.title,
                    tone = statusTone(item.status.status),
                )
                Spacer(Modifier.weight(1f))
                if (item.lastMetadataAt != null) {
                    Text(
                        text = "Metadata ${TimeFormat.relative(item.lastMetadataAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.status.detail,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            when {
                !item.installed -> {
                    Text(
                        text = "Not installed",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextTertiary,
                    )
                }
                !item.selected -> {
                    OutlinedButton(
                        onClick = onSelect,
                        shape = CircleShape,
                        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                    ) {
                        Text("Use this provider", color = TextPrimary)
                    }
                }
                item.selected && !notificationAccess -> {
                    Button(
                        onClick = onGrant,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Ink),
                    ) {
                        Text("Grant notification access", fontWeight = FontWeight.SemiBold)
                    }
                }
                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onOpen, shape = CircleShape) {
                            Icon(
                                Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Open ${item.provider.displayName}")
                        }
                        StatusPill(text = "Selected", tone = Violet, filled = true)
                    }
                }
            }
        }
    }
}

private fun statusTone(status: ProviderStatus): Color = when (status) {
    ProviderStatus.CONNECTED -> Success
    ProviderStatus.DETECTING_PLAYBACK -> Aqua
    ProviderStatus.WAITING_FOR_PLAYBACK -> Violet
    ProviderStatus.PERMISSION_REQUIRED -> Amber
    ProviderStatus.ERROR -> Danger
    ProviderStatus.NOT_INSTALLED -> TextTertiary
    ProviderStatus.INSTALLED -> TextSecondary
}
