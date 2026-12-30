package org.alignertracker.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class YinjiExtendedColors(
    val wearing: Color,
    val wearingGradientStart: Color,
    val wearingGradientEnd: Color,
    val wearingContainer: Color,
    val onWearingContainer: Color,
    val wearingBorder: Color,
    val removed: Color,
    val removedGradientStart: Color,
    val removedGradientEnd: Color,
    val removedContainer: Color,
    val onRemovedContainer: Color,
    val removedBorder: Color,
    val goalMet: Color,
    val goalMetContainer: Color,
    val onGoalMetContainer: Color,
    val ringTrack: Color,
    val cardSurface: Color,
    val cardBorder: Color,
)

private val LightYinjiColors =
    YinjiExtendedColors(
        wearing = Color(0xFF0284C7),
        wearingGradientStart = Color(0xFF38BDF8),
        wearingGradientEnd = Color(0xFF0284C7),
        wearingContainer = Color(0xFFE0F2FE),
        onWearingContainer = Color(0xFF0C4A6E),
        wearingBorder = Color(0xFFBAE6FD),
        removed = Color(0xFFEA580C),
        removedGradientStart = Color(0xFFFB923C),
        removedGradientEnd = Color(0xFFEA580C),
        removedContainer = Color(0xFFFFF1EB),
        onRemovedContainer = Color(0xFF9A3412),
        removedBorder = Color(0xFFFDBA74),
        goalMet = Color(0xFF0D9488),
        goalMetContainer = Color(0xFFCCFBF1),
        onGoalMetContainer = Color(0xFF115E59),
        ringTrack = Color(0xFFE5EEF6),
        cardSurface = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFE4ECF3),
    )

private val DarkYinjiColors =
    YinjiExtendedColors(
        wearing = Color(0xFF38BDF8),
        wearingGradientStart = Color(0xFF7DD3FC),
        wearingGradientEnd = Color(0xFF0284C7),
        wearingContainer = Color(0xFF0C324B),
        onWearingContainer = Color(0xFFBAE6FD),
        wearingBorder = Color(0xFF1A4B6E),
        removed = Color(0xFFFB923C),
        removedGradientStart = Color(0xFFFDBA74),
        removedGradientEnd = Color(0xFFEA580C),
        removedContainer = Color(0xFF3B1F15),
        onRemovedContainer = Color(0xFFFED7AA),
        removedBorder = Color(0xFF7C2D12),
        goalMet = Color(0xFF2DD4BF),
        goalMetContainer = Color(0xFF103B38),
        onGoalMetContainer = Color(0xFF99F6E4),
        ringTrack = Color(0xFF22303F),
        cardSurface = Color(0xFF151F2B),
        cardBorder = Color(0xFF243446),
    )

internal val LocalYinjiColors = staticCompositionLocalOf { LightYinjiColors }

internal object YinjiTheme {
    val colors: YinjiExtendedColors
        @Composable get() = LocalYinjiColors.current
}

internal val LightColors =
    lightColorScheme(
        primary = Color(0xFF0284C7),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE0F2FE),
        onPrimaryContainer = Color(0xFF0C4A6E),
        secondary = Color(0xFF475569),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE6F3FC),
        onSecondaryContainer = Color(0xFF0C4A6E),
        tertiary = Color(0xFFEA580C),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFF1EB),
        onTertiaryContainer = Color(0xFF9A3412),
        surfaceTint = Color(0xFF0284C7),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFF1F5F9),
        surfaceContainerHigh = Color(0xFFE8EFF6),
        surfaceContainerHighest = Color(0xFFDCE6F0),
        inverseSurface = Color(0xFF1E293B),
        inverseOnSurface = Color(0xFFF8FAFC),
        inversePrimary = Color(0xFF38BDF8),
        outlineVariant = Color(0xFFE2E8F0),
        background = Color(0xFFF4F7FA),
        onBackground = Color(0xFF0F172A),
        surface = Color(0xFFF4F7FA),
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE8EFF6),
        onSurfaceVariant = Color(0xFF526275),
        outline = Color(0xFF94A3B8),
        error = Color(0xFFDC2626),
        onError = Color.White,
    )

internal val DarkColors =
    darkColorScheme(
        primary = Color(0xFF38BDF8),
        onPrimary = Color(0xFF082F49),
        primaryContainer = Color(0xFF0C324B),
        onPrimaryContainer = Color(0xFFBAE6FD),
        secondary = Color(0xFF94A3B8),
        onSecondary = Color(0xFF0F172A),
        secondaryContainer = Color(0xFF14354F),
        onSecondaryContainer = Color(0xFFBAE6FD),
        tertiary = Color(0xFFFB923C),
        onTertiary = Color(0xFF431407),
        tertiaryContainer = Color(0xFF3B1F15),
        onTertiaryContainer = Color(0xFFFED7AA),
        surfaceTint = Color(0xFF38BDF8),
        surfaceContainerLowest = Color(0xFF091017),
        surfaceContainerLow = Color(0xFF151F2B),
        surfaceContainer = Color(0xFF1B2736),
        surfaceContainerHigh = Color(0xFF233244),
        surfaceContainerHighest = Color(0xFF2D3F54),
        inverseSurface = Color(0xFFF1F5F9),
        inverseOnSurface = Color(0xFF0F172A),
        inversePrimary = Color(0xFF0284C7),
        outlineVariant = Color(0xFF263648),
        background = Color(0xFF0C131B),
        onBackground = Color(0xFFF1F5F9),
        surface = Color(0xFF0C131B),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF233244),
        onSurfaceVariant = Color(0xFF94A3B8),
        outline = Color(0xFF64748B),
        error = Color(0xFFF87171),
        onError = Color(0xFF450A0A),
    )

internal val TrackerTypography =
    Typography(
        displaySmall =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                lineHeight = 38.sp,
                fontFeatureSettings = "tnum",
            ),
        headlineLarge =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp,
                lineHeight = 36.sp,
                fontFeatureSettings = "tnum",
            ),
        headlineMedium =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 23.sp,
                lineHeight = 30.sp,
                fontFeatureSettings = "tnum",
            ),
        headlineSmall =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 28.sp,
                fontFeatureSettings = "tnum",
            ),
        titleLarge =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp,
                lineHeight = 26.sp,
                fontFeatureSettings = "tnum",
            ),
        titleMedium =
            TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 23.sp),
        titleSmall =
            TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp),
        labelLarge =
            TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium =
            TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    )

internal val TrackerShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(26.dp),
    )

@Composable
fun AlignerTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val extended = if (darkTheme) DarkYinjiColors else LightYinjiColors
    CompositionLocalProvider(LocalYinjiColors provides extended) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = TrackerTypography,
            shapes = TrackerShapes,
            content = content,
        )
    }
}
