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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.trackflow.app.ui.components.StatusPill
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

@Composable
fun GitHubTokenGuideScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current

    fun open(url: String) {
        runCatching { uriHandler.openUri(url) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 8.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextSecondary)
                }
                Spacer(Modifier.width(2.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GitHub token guide",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Create the smallest token that can write one JSON file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(
                        Brush.linearGradient(
                            listOf(Violet.copy(alpha = 0.26f), SurfaceHigh, Ink),
                        ),
                    )
                    .padding(20.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Violet.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = Violet)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Fine-grained token recommended",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Scope it to one repository and one permission.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { open("https://github.com/settings/personal-access-tokens/new") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Ink),
                    ) {
                        Text("Open fine-grained token page", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        item {
            GuideStep(
                number = "1",
                title = "Open the token page",
                body = "Sign in to GitHub and create a fine-grained personal access token. You can also use a classic token if your account or organization requires it.",
            )
        }

        item {
            GuideStep(
                number = "2",
                title = "Limit repository access",
                body = "Choose Only select repositories and pick the repository that will hold your listening JSON. TrackFlow does not need access to any other repository.",
            )
        }

        item {
            GuideStep(
                number = "3",
                title = "Grant Contents: Read and write",
                body = "Under Repository permissions, set Contents to Read and write. Metadata stays Read-only automatically. No Actions, Issues, Workflows or organization permissions are required.",
                extra = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(text = "Contents · Read & write", tone = Success)
                        StatusPill(text = "Metadata · Read", tone = TextSecondary)
                        StatusPill(text = "Nothing else", tone = Danger.copy(alpha = 0.8f))
                    }
                },
            )
        }

        item {
            GuideStep(
                number = "4",
                title = "Generate and copy once",
                body = "GitHub shows the token a single time. Copy it into TrackFlow, validate the connection, and store the original in a password manager. TrackFlow encrypts it with Android Keystore and never displays it again.",
            )
        }

        item {
            SectionBlock(
                icon = Icons.Rounded.CheckCircle,
                tone = Aqua,
                title = "Classic tokens (LLC alternative)",
                body = "Use the classic token page only if fine-grained tokens are unavailable. Select repo for a private repository, or public_repo for a public repository. TrackFlow updates file contents; it does not need admin, delete or workflow scopes.",
                action = {
                    TextButton(onClick = { open("https://github.com/settings/tokens/new") }) {
                        Text("Open classic token page", color = Aqua)
                    }
                },
            )
        }

        item {
            SectionBlock(
                icon = Icons.Rounded.Warning,
                tone = Amber,
                title = "If validation fails",
                body = "404 usually means the token cannot see the repository (private repo without access) or the owner/name is wrong. 403 means Contents write is missing. 401 means the token is expired or revoked. The JSON path must be a file, not a directory.",
            )
        }

        item {
            SectionBlock(
                icon = Icons.Rounded.Lock,
                tone = Aqua,
                title = "What TrackFlow never does",
                body = "It never logs the token, places it in a URL or JSON document, includes it in crash reports, or stores a plaintext copy. Android backup explicitly excludes the encrypted token file. Revoking the token in GitHub immediately disables publishing.",
            )
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = SurfaceDark,
                border = androidx.compose.foundation.BorderStroke(1.dp, OutlineDark),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Token header format",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Authorization: Bearer ••••••••\nAccept: application/vnd.github+json\nX-GitHub-Api-Version: 2022-11-28",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        fontFamily = FontFamily.Monospace,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "The token is only ever sent in this header over HTTPS.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = {
                    open("https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens")
                },
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Official GitHub token documentation")
            }
        }
    }
}

@Composable
private fun GuideStep(
    number: String,
    title: String,
    body: String,
    extra: (@Composable () -> Unit)? = null,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Violet.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelLarge,
                color = Violet,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            if (extra != null) {
                Spacer(Modifier.height(10.dp))
                extra()
            }
        }
    }
}

@Composable
private fun SectionBlock(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tone: Color,
    title: String,
    body: String,
    action: (@Composable () -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfaceDark,
        border = androidx.compose.foundation.BorderStroke(1.dp, OutlineDark),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            action?.let {
                Spacer(Modifier.height(4.dp))
                it()
            }
        }
    }
}
