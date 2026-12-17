package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SpotycraftDarkColorScheme = darkColorScheme(
    primary = SpotyOrange,
    onPrimary = SpotyOnBrand,
    primaryContainer = SpotyOrangeDeep,
    onPrimaryContainer = SonoraTextPrimary,
    secondary = SpotyAmber,
    onSecondary = SonoraOnCyan,
    secondaryContainer = SpotySurfaceHigh,
    onSecondaryContainer = SpotyAmber,
    tertiary = SpotyViolet,
    onTertiary = SonoraTextPrimary,
    tertiaryContainer = SpotySurfaceHigh,
    onTertiaryContainer = SpotyAmber,
    background = SpotyObsidian,
    onBackground = SonoraTextPrimary,
    surface = SpotySurface,
    onSurface = SonoraTextPrimary,
    surfaceVariant = SpotySurfaceContainer,
    onSurfaceVariant = SonoraTextSecondary,
    surfaceContainerLowest = SpotyObsidian,
    surfaceContainerLow = SpotySurfaceLow,
    surfaceContainer = SpotySurfaceContainer,
    surfaceContainerHigh = SpotySurfaceHigh,
    surfaceContainerHighest = SpotySurfaceHighest,
    outline = SonoraOutline,
    outlineVariant = SonoraOutlineSubtle,
    error = SpotyHeartCoral,
    onError = SonoraOnCoral
)

val SonoraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SonoraTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SpotycraftDarkColorScheme,
        typography = SonoraTypography,
        shapes = SonoraShapes,
        content = content
    )
}
