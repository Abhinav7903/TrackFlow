package com.trackflow.app.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackflow.app.core.TimeFormat
import com.trackflow.app.di.AppContainer
import com.trackflow.app.ui.components.NoticeBanner
import com.trackflow.app.ui.components.SectionHeader
import com.trackflow.app.ui.components.StatusPill
import com.trackflow.app.ui.components.TrackFlowCard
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
import com.trackflow.app.ui.viewmodel.GitHubUiState
import com.trackflow.app.ui.viewmodel.GitHubViewModel
import com.trackflow.app.ui.viewmodel.TrackFlowViewModelFactory

@Composable
fun GitHubScreen(
    container: AppContainer,
    factory: TrackFlowViewModelFactory,
    onOpenTokenGuide: () -> Unit,
    onBack: (() -> Unit)?,
) {
    val viewModel: GitHubViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDisconnect by remember { mutableStateOf(false) }
    val notice = state.notice
    val validationResult = state.lastResult

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = if (onBack != null) 8.dp else 16.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextSecondary)
                    }
                    Spacer(Modifier.width(2.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GitHub integration",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Publish your listening JSON to a repository you own.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        if (state.connected) {
            item { ConnectedCard(state = state) }
        }

        if (notice != null) {
            item {
                NoticeBanner(
                    message = notice.text,
                    isError = notice.isError,
                )
            }
        }

        item {
            TrackFlowCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (state.connected) "Repository destination" else "Connect a repository",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.weight(1f))
                    if (state.hasToken) {
                        StatusPill(text = "Token stored", tone = Success)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "The token is validated against GitHub before it is saved. It is encrypted with an Android Keystore key and never logged.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GitHubField(
                        value = state.form.owner,
                        onValueChange = viewModel::updateOwner,
                        label = "Owner",
                        placeholder = "your-username",
                        modifier = Modifier.weight(1f),
                    )
                    GitHubField(
                        value = state.form.repo,
                        onValueChange = viewModel::updateRepo,
                        label = "Repository",
                        placeholder = "listening-data",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GitHubField(
                        value = state.form.branch,
                        onValueChange = viewModel::updateBranch,
                        label = "Branch",
                        placeholder = "main",
                        modifier = Modifier.weight(0.85f),
                    )
                    GitHubField(
                        value = state.form.path,
                        onValueChange = viewModel::updatePath,
                        label = "File path",
                        placeholder = "music/track.json",
                        modifier = Modifier.weight(1.15f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                GitHubField(
                    value = state.form.token,
                    onValueChange = viewModel::updateToken,
                    label = "Personal access token",
                    placeholder = if (state.hasToken) "Stored token • leave blank to reuse" else "github_pat_…",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardType = KeyboardType.Password,
                    visualTransformation = if (state.form.tokenVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailing = {
                        IconButton(onClick = viewModel::toggleTokenVisibility) {
                            Icon(
                                if (state.form.tokenVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (state.form.tokenVisible) "Hide token" else "Show token",
                                tint = TextTertiary,
                            )
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Fine-grained: Contents read and write. Classic: repo for a private repository, public_repo for a public one.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = viewModel::validateAndSave,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.validating && !state.saving,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Ink),
                ) {
                    if (state.validating || state.saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(17.dp),
                            strokeWidth = 2.dp,
                            color = Ink,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (state.validating) "Validating…" else "Saving…")
                    } else {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            if (state.connected) "Save repository" else "Validate & connect",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onOpenTokenGuide) {
                        Icon(
                            Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("How to create a token", color = Violet)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Aqua,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "AES-256-GCM via Android Keystore · backup excluded",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
            }
        }

        if (validationResult != null && validationResult.success) {
            item { ValidationResultCard(state) }
        }

        if (state.connected) {
            item {
                SyncDetailsCard(
                    state = state,
                    onSyncNow = viewModel::syncNow,
                    onTestConnection = viewModel::testConnection,
                )
            }
            item {
                OutlinedButton(
                    onClick = { confirmDisconnect = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Danger.copy(alpha = 0.45f)),
                ) {
                    Text("Disconnect GitHub", color = Danger)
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Hub,
                            contentDescription = null,
                            tint = Violet,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "What TrackFlow writes",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "schema_version, last_updated (ISO-8601 UTC), provider, currently_playing and a newest-first recently_played array. Unchanged content never creates a commit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    TextButton(
                        onClick = { onOpenTokenGuide() },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    ) {
                        Text("Read the GitHub setup guide", color = Violet)
                    }
                }
            }
        }
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            containerColor = SurfaceDark,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Disconnect GitHub?") },
            text = {
                Text("The encrypted token and repository settings are removed from this device. Local listening history is kept and automatic sync stops.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDisconnect = false
                        viewModel.disconnect()
                    },
                ) {
                    Text("Disconnect", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnect = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun ConnectedCard(state: GitHubUiState) {
    val config = state.config
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.linearGradient(
                    listOf(Violet.copy(alpha = 0.24f), SurfaceDark, Aqua.copy(alpha = 0.07f)),
                ),
            )
            .border(1.dp, Violet.copy(alpha = 0.30f), MaterialTheme.shapes.large)
            .padding(18.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Success.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = Success)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = config?.repositoryLabel ?: "Repository connected",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = config?.fileLabel ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StatusPill(text = "Active", tone = Success)
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                MiniStat(
                    label = "Last sync",
                    value = state.syncState?.lastSuccessAt?.let { TimeFormat.relative(it) } ?: "Not yet",
                    modifier = Modifier.weight(1f),
                )
                MiniStat(
                    label = "Pending",
                    value = "${state.pendingCount}",
                    modifier = Modifier.weight(1f),
                )
                MiniStat(
                    label = "Validated",
                    value = state.validatedAt?.let { TimeFormat.relative(it) } ?: "This session",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Repository changes are validated on demand. Tap Test in the sync panel below.",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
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
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ValidationResultCard(state: GitHubUiState) {
    val result = state.lastResult ?: return
    TrackFlowCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Success, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Token verified",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Spacer(Modifier.weight(1f))
            StatusPill(
                text = if (result.isPrivate) "Private" else "Public",
                tone = if (result.isPrivate) Aqua else TextSecondary,
            )
        }
        Spacer(Modifier.height(10.dp))
        InfoRow("GitHub account", result.login ?: "Verified")
        InfoRow("Repository", result.repoFullName ?: state.form.repo)
        InfoRow("Branch", result.branch ?: state.form.branch)
        InfoRow("Contents write", if (result.canWrite) "Allowed" else "Not allowed")
        InfoRow(
            "JSON file",
            if (result.fileExists) "Exists — SHA read for safe update" else "Will be created on first sync",
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SyncDetailsCard(
    state: GitHubUiState,
    onSyncNow: () -> Unit,
    onTestConnection: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    TrackFlowCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Sync, contentDescription = null, tint = Violet, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Synchronization",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Spacer(Modifier.weight(1f))
            StatusPill(
                text = if (state.live.active) "Syncing" else "Ready",
                tone = if (state.live.active) Aqua else TextTertiary,
            )
        }
        Spacer(Modifier.height(10.dp))
        InfoRow("Last success", state.syncState?.lastSuccessAt?.let { TimeFormat.absolute(it) } ?: "Never")
        InfoRow("Next scheduled", TimeFormat.nextScheduled(state.syncState?.nextScheduledAt))
        InfoRow("Failures", "${state.syncState?.consecutiveFailures ?: 0}")
        val commitSha = state.syncState?.lastCommitSha
        if (!commitSha.isNullOrBlank()) {
            InfoRow("Last commit", commitSha.take(10))
        }
        val error = state.syncState?.lastError
        if (error != null) {
            Spacer(Modifier.height(10.dp))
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
                text = state.live.message ?: "Working…",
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
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sync now", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onTestConnection,
                modifier = Modifier.weight(1f),
                shape = CircleShape,
                enabled = !state.validating,
            ) {
                Text(if (state.validating) "Testing…" else "Test connection")
            }
        }
        val commitUrl = state.syncState?.lastCommitUrl
        if (!commitUrl.isNullOrBlank()) {
            TextButton(
                onClick = {
                    runCatching { uriHandler.openUri(commitUrl) }
                },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open last commit", color = Violet)
            }
        }
    }
}

@Composable
private fun GitHubField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label, color = TextTertiary) },
        placeholder = { Text(placeholder, color = TextTertiary.copy(alpha = 0.7f)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        trailingIcon = trailing,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Violet,
            unfocusedBorderColor = OutlineDark,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            cursorColor = Violet,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
        ),
    )
}
