package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = CareTeal,
    onPrimary = Color.White,
    primaryContainer = CareTealContainer,
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = CareAmber,
    onSecondary = Color.White,
    secondaryContainer = CareAmberContainer,
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = CareSky,
    onTertiary = Color.White,
    background = SurfaceLight,
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColorScheme = darkColorScheme(
    primary = CareTealLight,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = CareTealContainerDark,
    onPrimaryContainer = CareTealContainer,
    secondary = CareAmberLight,
    onSecondary = Color(0xFF451A03),
    secondaryContainer = CareAmberContainerDark,
    onSecondaryContainer = CareAmberContainer,
    tertiary = CareSkyLight,
    onTertiary = Color(0xFF082F49),
    background = SurfaceDark,
    onBackground = Color(0xFFE2E8F0),
    surface = SurfaceContainerDark,
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainer = Color(0xFF1E293B),
    surfaceContainerLow = Color(0xFF111A2B),
    surfaceContainerHigh = Color(0xFF273449),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF334155),
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
)

private val CareShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalCareStatusColors = staticCompositionLocalOf { LightStatusColors }

/** Status colours (success / warning / danger / info) for the current light or dark theme. */
object CareTheme {
    val status: CareStatusColors
        @Composable @ReadOnlyComposable get() = LocalCareStatusColors.current
}

/**
 * App theme. Uses the brand colours (not the wallpaper colours) so alerts look the same
 * on every phone. [textScale] enlarges all text on top of the system font size, for
 * people who need bigger text.
 */
@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    textScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalCareStatusColors provides if (darkTheme) DarkStatusColors else LightStatusColors,
        LocalDensity provides Density(density.density, density.fontScale * textScale),
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = Typography, shapes = CareShapes, content = content)
    }
}
