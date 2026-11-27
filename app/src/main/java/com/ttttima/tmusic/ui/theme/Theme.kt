package com.ttttima.tmusic.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.ui.components.BrightnessIndication

/**
 * Material 3 is only a base: every colour, shape and type slot is overridden so no default purple,
 * tonal tint or ripple can leak through. Dark only; the system light/dark setting is ignored.
 */
private val TmusicColorScheme = darkColorScheme(
    primary = TmusicColors.TextPrimary,
    onPrimary = TmusicColors.Background,
    primaryContainer = TmusicColors.SurfaceRaised,
    onPrimaryContainer = TmusicColors.TextPrimary,
    inversePrimary = TmusicColors.Background,
    secondary = TmusicColors.TextSecondary,
    onSecondary = TmusicColors.Background,
    secondaryContainer = TmusicColors.SurfaceRaised,
    onSecondaryContainer = TmusicColors.TextPrimary,
    tertiary = TmusicColors.TextSecondary,
    onTertiary = TmusicColors.Background,
    tertiaryContainer = TmusicColors.SurfaceRaised,
    onTertiaryContainer = TmusicColors.TextPrimary,
    background = TmusicColors.Background,
    onBackground = TmusicColors.TextPrimary,
    surface = TmusicColors.Surface,
    onSurface = TmusicColors.TextPrimary,
    surfaceVariant = TmusicColors.SurfaceRaised,
    onSurfaceVariant = TmusicColors.TextSecondary,
    surfaceTint = Color.Transparent,
    inverseSurface = TmusicColors.ButtonPrimary,
    inverseOnSurface = TmusicColors.Background,
    error = TmusicColors.StatusFailed,
    onError = TmusicColors.Background,
    errorContainer = TmusicColors.SurfaceRaised,
    onErrorContainer = TmusicColors.TextPrimary,
    outline = TmusicColors.Border,
    outlineVariant = TmusicColors.BorderSubtle,
    scrim = TmusicColors.Scrim,
    surfaceBright = TmusicColors.SurfaceRaised,
    surfaceDim = TmusicColors.Background,
    surfaceContainerLowest = TmusicColors.Background,
    surfaceContainerLow = TmusicColors.Surface,
    surfaceContainer = TmusicColors.Surface,
    surfaceContainerHigh = TmusicColors.SurfaceRaised,
    surfaceContainerHighest = TmusicColors.SurfaceRaised,
)

private val TmusicTypography = Typography(
    displayLarge = TmusicType.ScreenTitle,
    displayMedium = TmusicType.ScreenTitle,
    displaySmall = TmusicType.ScreenTitle,
    headlineLarge = TmusicType.ScreenTitle,
    headlineMedium = TmusicType.ScreenTitle,
    headlineSmall = TmusicType.SectionHeading,
    titleLarge = TmusicType.SectionHeading,
    titleMedium = TmusicType.RowTitle,
    titleSmall = TmusicType.RowTitle,
    bodyLarge = TmusicType.Body,
    bodyMedium = TmusicType.Body,
    bodySmall = TmusicType.Label,
    labelLarge = TmusicType.LabelMedium,
    labelMedium = TmusicType.Label,
    labelSmall = TmusicType.Eyebrow,
)

val TmusicShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TmusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TmusicColorScheme,
        typography = TmusicTypography,
        shapes = TmusicShapes,
    ) {
        CompositionLocalProvider(
            // No ripples anywhere: Material components get none, and every clickable gets the
            // brightness-only press feedback instead.
            LocalRippleConfiguration provides null,
            LocalIndication provides BrightnessIndication.Light,
            LocalContentColor provides TmusicColors.TextPrimary,
            LocalTextStyle provides TmusicType.Body,
            content = content,
        )
    }
}
