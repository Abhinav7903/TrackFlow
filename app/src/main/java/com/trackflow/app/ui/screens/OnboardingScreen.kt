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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.ui.components.ProviderMark
import com.trackflow.app.ui.theme.Aqua
import com.trackflow.app.ui.theme.Ink
import com.trackflow.app.ui.theme.SurfaceHigh
import com.trackflow.app.ui.theme.TextPrimary
import com.trackflow.app.ui.theme.TextSecondary
import com.trackflow.app.ui.theme.TextTertiary
import com.trackflow.app.ui.theme.Violet
import kotlinx.coroutines.launch

private data class OnboardingPage(
    val icon: ImageVector,
    val eyebrow: String,
    val title: String,
    val body: String,
    val points: List<String>,
    val accent: Color,
)

private val pages = listOf(
    OnboardingPage(
        icon = Icons.Rounded.GraphicEq,
        eyebrow = "PRIVATE BY DESIGN",
        title = "Your listening, in motion.",
        body = "TrackFlow turns the music you actually play into a clean, live history that belongs to you — not to a streaming platform.",
        points = listOf(
            "Works with Spotify, Apple Music and YouTube Music",
            "One provider at a time — never a generic media scraper",
            "Everything is recorded locally first, even offline",
        ),
        accent = Violet,
    ),
    OnboardingPage(
        icon = Icons.Rounded.Notifications,
        eyebrow = "ONE CLEAR PERMISSION",
        title = "Read playback, nothing else.",
        body = "Android's notification listener gives TrackFlow access to media notifications. TrackFlow filters immediately to the provider you choose.",
        points = listOf(
            "Only the three supported packages are considered",
            "No cookies, tokens or private APIs are scraped",
            "You can revoke access at any time in system settings",
        ),
        accent = Aqua,
    ),
    OnboardingPage(
        icon = Icons.Rounded.Cloud,
        eyebrow = "YOUR GITHUB, YOUR JSON",
        title = "Publish on your schedule.",
        body = "Optionally publish a valid JSON document to a GitHub repository. Sync every 5 to 60 minutes, on track changes, or only when you tap the button.",
        points = listOf(
            "Token encrypted with Android Keystore AES-256-GCM",
            "No-op syncs never create empty commits",
            "Offline plays stay queued until GitHub is reachable",
        ),
        accent = Color(0xFFFF7BA2),
    ),
)

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == pages.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(Violet, Aqua))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = Ink,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "TrackFlow",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onFinished) {
                Text("Skip", color = TextSecondary)
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) { index ->
            val page = pages[index]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    page.accent.copy(alpha = 0.30f),
                                    SurfaceHigh,
                                    Ink,
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(page.accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            page.icon,
                            contentDescription = null,
                            tint = page.accent,
                            modifier = Modifier.size(46.dp),
                        )
                    }
                    if (index == 0) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 22.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MusicProvider.entries.forEach { provider ->
                                ProviderMark(provider = provider, size = 32.dp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
                Text(
                    text = page.eyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = page.accent,
                    letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = page.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(18.dp))
                page.points.forEach { point ->
                    Row(
                        modifier = Modifier.padding(vertical = 5.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = page.accent,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(17.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = point,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            pages.indices.forEach { index ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(6.dp)
                        .width(if (index == pagerState.currentPage) 24.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (index == pagerState.currentPage) Violet else Color(0xFF2A2F3B),
                        ),
                )
            }
        }

        Button(
            onClick = {
                if (isLast) {
                    onFinished()
                } else {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Violet,
                contentColor = Ink,
            ),
        ) {
            Text(
                text = if (isLast) "Start with TrackFlow" else "Continue",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "No account. No ads. No developer API keys required.",
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
    }
}
