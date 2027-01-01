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

/** Pure Obsidian OLED dark palette — neutral charcoal cards, pure Apple-style blue & warm coral. */
private val DarkYinjiColors =
    YinjiExtendedColors(
        wearing = Color(0xFF4A9EFF),
        wearingGradientStart = Color(0xFF60A5FA),
        wearingGradientEnd = Color(0xFF2563EB),
        wearingContainer = Color(0xFF172554),
        onWearingContainer = Color(0xFFBFDBFE),
        wearingBorder = Color(0xFF1E3A8A),
        removed = Color(0xFFFF7849),
        removedGradientStart = Color(0xFFFB923C),
        removedGradientEnd = Color(0xFFEA580C),
        removedContainer = Color(0xFF3A1D14),
        onRemovedContainer = Color(0xFFFED7AA),
        removedBorder = Color(0xFF7C2D12),
        goalMet = Color(0xFF30D158),
        goalMetContainer = Color(0xFF122E1C),
        onGoalMetContainer = Color(0xFFA7F3D0),
        ringTrack = Color(0xFF27272A),
        cardSurface = Color(0xFF161618),
        cardBorder = Color(0xFF27272A),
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
        primary = Color(0xFF4A9EFF),
        onPrimary = Color(0xFF081B33),
        primaryContainer = Color(0xFF172554),
        onPrimaryContainer = Color(0xFFBFDBFE),
        secondary = Color(0xFFA1A1AA),
        onSecondary = Color(0xFF18181B),
        secondaryContainer = Color(0xFF202024),
        onSecondaryContainer = Color(0xFFE4E4E7),
        tertiary = Color(0xFFFF7849),
        onTertiary = Color(0xFF3B1205),
        tertiaryContainer = Color(0xFF3A1D14),
        onTertiaryContainer = Color(0xFFFED7AA),
        surfaceTint = Color(0xFF4A9EFF),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF161618),
        surfaceContainer = Color(0xFF1C1C1F),
        surfaceContainerHigh = Color(0xFF232327),
        surfaceContainerHighest = Color(0xFF2C2C31),
        inverseSurface = Color(0xFFF4F4F5),
        inverseOnSurface = Color(0xFF18181B),
        inversePrimary = Color(0xFF2563EB),
        outlineVariant = Color(0xFF27272A),
        background = Color(0xFF000000),
        onBackground = Color(0xFFF4F4F5),
        surface = Color(0xFF000000),
        onSurface = Color(0xFFF4F4F5),
        surfaceVariant = Color(0xFF232327),
        onSurfaceVariant = Color(0xFFA1A1AA),
        outline = Color(0xFF71717A),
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
