package com.dynobyte.mindscroll.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class MindScrollColorTokens(
    val background: Color = MindScrollBackground,
    val surface: Color = MindScrollSurface,
    val surfaceLip: Color = MindScrollSurfaceLip,
    val surfaceElevated: Color = MindScrollSurfaceElevated,
    val surfaceElevatedLip: Color = MindScrollSurfaceElevatedLip,
    val surfaceHighest: Color = MindScrollSurfaceHighest,
    val border: Color = MindScrollBorder,
    val borderSubtle: Color = MindScrollBorderSubtle,
    val textPrimary: Color = MindScrollTextPrimary,
    val textSecondary: Color = MindScrollTextSecondary,
    val amber: Color = MindScrollAmber,
    val amberLip: Color = MindScrollAmberLip,
    val amberContainer: Color = MindScrollAmberContainer,
    val onAmberContainer: Color = MindScrollOnAmberContainer,
    val coral: Color = MindScrollCoral,
    val coralLip: Color = MindScrollCoralLip,
    val coralContainer: Color = MindScrollCoralContainer,
    val onCoralContainer: Color = MindScrollOnCoralContainer,
    val lime: Color = MindScrollLime,
    val limeLip: Color = MindScrollLimeLip,
    val limeContainer: Color = MindScrollLimeContainer,
    val onLimeContainer: Color = MindScrollOnLimeContainer
)

val LocalMindScrollColors = staticCompositionLocalOf { MindScrollColorTokens() }

private val MindScrollDarkColorScheme = darkColorScheme(
    primary = MindScrollAmber,
    onPrimary = MindScrollOnAmber,
    primaryContainer = MindScrollAmberContainer,
    onPrimaryContainer = MindScrollOnAmberContainer,
    secondary = MindScrollCoral,
    onSecondary = MindScrollOnCoral,
    secondaryContainer = MindScrollCoralContainer,
    onSecondaryContainer = MindScrollOnCoralContainer,
    tertiary = MindScrollLime,
    onTertiary = MindScrollOnLime,
    tertiaryContainer = MindScrollLimeContainer,
    onTertiaryContainer = MindScrollOnLimeContainer,
    background = MindScrollBackground,
    onBackground = MindScrollTextPrimary,
    surface = MindScrollSurface,
    onSurface = MindScrollTextPrimary,
    surfaceVariant = MindScrollSurfaceElevated,
    onSurfaceVariant = MindScrollTextSecondary,
    surfaceContainerLowest = MindScrollBackground,
    surfaceContainerLow = MindScrollSurface,
    surfaceContainer = MindScrollSurface,
    surfaceContainerHigh = MindScrollSurfaceElevated,
    surfaceContainerHighest = MindScrollSurfaceHighest,
    surfaceTint = Color.Transparent,
    outline = MindScrollBorder,
    outlineVariant = MindScrollBorderSubtle,
    error = MindScrollError,
    onError = MindScrollOnError,
    errorContainer = MindScrollErrorContainer,
    onErrorContainer = MindScrollOnErrorContainer
)

object MindScrollThemeTokens {
    val colors: MindScrollColorTokens
        @Composable get() = LocalMindScrollColors.current
}

/**
 * MindScroll uses a fixed dark-charcoal visual identity aligned to Google Stitch design tokens.
 */
@Composable
fun MindScrollTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalMindScrollColors provides MindScrollColorTokens()) {
        MaterialTheme(
            colorScheme = MindScrollDarkColorScheme,
            typography = Typography,
            shapes = MindScrollShapes,
            content = content
        )
    }
}
