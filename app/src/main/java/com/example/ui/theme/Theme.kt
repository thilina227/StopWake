package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StopWakeDarkColorScheme = darkColorScheme(
    primary = SignalAmber,
    onPrimary = OnSignalAmber,
    primaryContainer = SignalAmberContainer,
    onPrimaryContainer = OnSignalAmberContainer,
    secondary = RadarTeal,
    onSecondary = OnRadarTeal,
    secondaryContainer = RadarTealContainer,
    onSecondaryContainer = OnRadarTealContainer,
    tertiary = TransitCoral,
    onTertiary = OnTransitCoral,
    tertiaryContainer = TransitCoralContainer,
    onTertiaryContainer = OnTransitCoralContainer,
    background = MidnightBg,
    onBackground = TextOnDark,
    surface = MidnightSurface,
    onSurface = TextOnDark,
    surfaceVariant = MidnightSurfaceHigh,
    onSurfaceVariant = TextSecondaryOnDark,
    surfaceContainerLowest = MidnightBg,
    surfaceContainerLow = MidnightSurfaceLow,
    surfaceContainer = MidnightSurfaceContainer,
    surfaceContainerHigh = MidnightSurfaceHigh,
    surfaceContainerHighest = MidnightSurfaceHighest,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineVariant,
    error = TransitCoral,
    onError = OnTransitCoral,
)

private val StopWakeLightColorScheme = lightColorScheme(
    primary = AmberDark,
    onPrimary = DawnSurface,
    primaryContainer = AmberLightContainer,
    onPrimaryContainer = OnAmberLightContainer,
    secondary = TealDark,
    onSecondary = DawnSurface,
    secondaryContainer = TealLightContainer,
    onSecondaryContainer = OnTealLightContainer,
    tertiary = CoralDark,
    onTertiary = DawnSurface,
    tertiaryContainer = CoralLightContainer,
    onTertiaryContainer = OnCoralLightContainer,
    background = DawnBg,
    onBackground = TextOnLight,
    surface = DawnSurface,
    onSurface = TextOnLight,
    surfaceVariant = DawnSurfaceHigh,
    onSurfaceVariant = TextSecondaryOnLight,
    surfaceContainerLowest = DawnSurface,
    surfaceContainerLow = DawnBg,
    surfaceContainer = DawnSurfaceContainer,
    surfaceContainerHigh = DawnSurfaceHigh,
    surfaceContainerHighest = DawnSurfaceHighest,
    outline = DawnOutline,
    outlineVariant = DawnOutlineVariant,
    error = CoralDark,
    onError = DawnSurface,
)

val StopWakeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun StopWakeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) StopWakeDarkColorScheme else StopWakeLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = StopWakeTypography,
        shapes = StopWakeShapes,
        content = content,
    )
}
