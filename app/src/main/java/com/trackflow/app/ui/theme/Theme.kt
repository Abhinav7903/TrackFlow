package com.trackflow.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackflow.app.core.AppTheme

val Ink = Color(0xFF08090C)
val InkElevated = Color(0xFF101218)
val SurfaceDark = Color(0xFF151820)
val SurfaceHigh = Color(0xFF1C202A)
val SurfaceHigher = Color(0xFF242935)
val TextPrimary = Color(0xFFF4F5FA)
val TextSecondary = Color(0xFF9DA3B2)
val TextTertiary = Color(0xFF6E7483)
val OutlineDark = Color(0xFF2A2F3B)
val Violet = Color(0xFF8E7CFF)
val VioletSoft = Color(0xFFB4A8FF)
val Aqua = Color(0xFF3FE3C1)
val Rose = Color(0xFFFF7BA2)
val Amber = Color(0xFFFFC46B)
val Success = Color(0xFF5BE28F)
val Danger = Color(0xFFFF6B7D)

private val DarkColors = darkColorScheme(
    primary = Violet,
    onPrimary = Color(0xFF100B28),
    primaryContainer = Color(0xFF2A2254),
    onPrimaryContainer = VioletSoft,
    secondary = Aqua,
    onSecondary = Color(0xFF00201A),
    secondaryContainer = Color(0xFF10332C),
    onSecondaryContainer = Aqua,
    tertiary = Rose,
    onTertiary = Color(0xFF2A0711),
    background = Ink,
    onBackground = TextPrimary,
    surface = InkElevated,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = SurfaceDark,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHigher,
    outline = OutlineDark,
    outlineVariant = Color(0xFF20242E),
    error = Danger,
    onError = Color(0xFF2A0509),
    errorContainer = Color(0xFF3B1218),
    onErrorContainer = Color(0xFFFFB3BC),
    inverseSurface = TextPrimary,
    inverseOnSurface = Ink,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B48E8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8E4FF),
    onPrimaryContainer = Color(0xFF1A0D68),
    secondary = Color(0xFF0B8F78),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC9F5EA),
    onSecondaryContainer = Color(0xFF00382D),
    tertiary = Color(0xFFB72F5C),
    onTertiary = Color.White,
    background = Color(0xFFF7F7FB),
    onBackground = Color(0xFF15161C),
    surface = Color.White,
    onSurface = Color(0xFF15161C),
    surfaceVariant = Color(0xFFEDEEF4),
    onSurfaceVariant = Color(0xFF5B6070),
    surfaceContainer = Color(0xFFF1F2F7),
    surfaceContainerHigh = Color(0xFFEAEBF2),
    surfaceContainerHighest = Color(0xFFE2E4EC),
    outline = Color(0xFFD5D8E2),
    outlineVariant = Color(0xFFE6E8EF),
    error = Color(0xFFBA1A1A),
)

private val BaseTypography = Typography()
private val font = FontFamily.SansSerif
private val lineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

val TrackFlowTypography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = font, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = font, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = font, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.8).sp, lineHeightStyle = lineHeightStyle),
    headlineMedium = TextStyle(fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp, lineHeightStyle = lineHeightStyle),
    headlineSmall = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = (-0.3).sp, lineHeightStyle = lineHeightStyle),
    titleLarge = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
    titleSmall = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontFamily = font, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.1.sp),
    bodyMedium = TextStyle(fontFamily = font, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp, letterSpacing = 0.1.sp),
    bodySmall = TextStyle(fontFamily = font, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontFamily = font, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.8.sp),
)

val TrackFlowShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun TrackFlowTheme(theme: AppTheme = AppTheme.DARK, content: @Composable () -> Unit) {
    val dark = when (theme) {
        AppTheme.DARK -> true
        AppTheme.LIGHT -> false
        AppTheme.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = TrackFlowTypography,
        shapes = TrackFlowShapes,
        content = content,
    )
}

object TrackFlowGradients {
    val brand = listOf(Violet, Aqua)
    val brandRose = listOf(Violet, Rose)
    val artworkPlaceholder = listOf(Color(0xFF232838), Color(0xFF14161D))
}
