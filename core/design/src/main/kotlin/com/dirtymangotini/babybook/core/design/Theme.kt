package com.dirtymangotini.babybook.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightScheme = lightColorScheme(
    primary = Color(Palette.LIGHT_PRIMARY),
    onPrimary = Color(Palette.LIGHT_ON_PRIMARY),
    primaryContainer = Color(Palette.LIGHT_PRIMARY_CONTAINER),
    onPrimaryContainer = Color(Palette.LIGHT_ON_PRIMARY_CONTAINER),
    inversePrimary = Color(Palette.LIGHT_INVERSE_PRIMARY),
    secondary = Color(Palette.LIGHT_SECONDARY),
    onSecondary = Color(Palette.LIGHT_ON_SECONDARY),
    secondaryContainer = Color(Palette.LIGHT_SECONDARY_CONTAINER),
    onSecondaryContainer = Color(Palette.LIGHT_ON_SECONDARY_CONTAINER),
    tertiary = Color(Palette.LIGHT_TERTIARY),
    onTertiary = Color(Palette.LIGHT_ON_TERTIARY),
    tertiaryContainer = Color(Palette.LIGHT_TERTIARY_CONTAINER),
    onTertiaryContainer = Color(Palette.LIGHT_ON_TERTIARY_CONTAINER),
    background = Color(Palette.LIGHT_BACKGROUND),
    onBackground = Color(Palette.LIGHT_ON_BACKGROUND),
    surface = Color(Palette.LIGHT_SURFACE),
    onSurface = Color(Palette.LIGHT_ON_SURFACE),
    surfaceVariant = Color(Palette.LIGHT_SURFACE_VARIANT),
    onSurfaceVariant = Color(Palette.LIGHT_ON_SURFACE_VARIANT),
    surfaceTint = Color(Palette.LIGHT_PRIMARY),
    inverseSurface = Color(Palette.LIGHT_INVERSE_SURFACE),
    inverseOnSurface = Color(Palette.LIGHT_INVERSE_ON_SURFACE),
    error = Color(Palette.LIGHT_ERROR),
    onError = Color(Palette.LIGHT_ON_ERROR),
    errorContainer = Color(Palette.LIGHT_ERROR_CONTAINER),
    onErrorContainer = Color(Palette.LIGHT_ON_ERROR_CONTAINER),
    outline = Color(Palette.LIGHT_OUTLINE),
    outlineVariant = Color(Palette.LIGHT_OUTLINE_VARIANT),
    scrim = Color.Black,
    surfaceBright = Color(Palette.LIGHT_SURFACE),
    surfaceDim = Color(Palette.LIGHT_SURFACE_CONTAINER_HIGH),
    surfaceContainer = Color(Palette.LIGHT_SURFACE_CONTAINER),
    surfaceContainerHigh = Color(Palette.LIGHT_SURFACE_CONTAINER_HIGH),
    surfaceContainerHighest = Color(Palette.LIGHT_SURFACE_CONTAINER_HIGHEST),
    surfaceContainerLow = Color(Palette.LIGHT_SURFACE_CONTAINER_LOW),
    surfaceContainerLowest = Color(Palette.LIGHT_SURFACE_CONTAINER_LOWEST),
)

private val DarkScheme = darkColorScheme(
    primary = Color(Palette.DARK_PRIMARY),
    onPrimary = Color(Palette.DARK_ON_PRIMARY),
    primaryContainer = Color(Palette.DARK_PRIMARY_CONTAINER),
    onPrimaryContainer = Color(Palette.DARK_ON_PRIMARY_CONTAINER),
    inversePrimary = Color(Palette.DARK_INVERSE_PRIMARY),
    secondary = Color(Palette.DARK_SECONDARY),
    onSecondary = Color(Palette.DARK_ON_SECONDARY),
    secondaryContainer = Color(Palette.DARK_SECONDARY_CONTAINER),
    onSecondaryContainer = Color(Palette.DARK_ON_SECONDARY_CONTAINER),
    tertiary = Color(Palette.DARK_TERTIARY),
    onTertiary = Color(Palette.DARK_ON_TERTIARY),
    tertiaryContainer = Color(Palette.DARK_TERTIARY_CONTAINER),
    onTertiaryContainer = Color(Palette.DARK_ON_TERTIARY_CONTAINER),
    background = Color(Palette.DARK_BACKGROUND),
    onBackground = Color(Palette.DARK_ON_BACKGROUND),
    surface = Color(Palette.DARK_SURFACE),
    onSurface = Color(Palette.DARK_ON_SURFACE),
    surfaceVariant = Color(Palette.DARK_SURFACE_VARIANT),
    onSurfaceVariant = Color(Palette.DARK_ON_SURFACE_VARIANT),
    surfaceTint = Color(Palette.DARK_PRIMARY),
    inverseSurface = Color(Palette.DARK_INVERSE_SURFACE),
    inverseOnSurface = Color(Palette.DARK_INVERSE_ON_SURFACE),
    error = Color(Palette.DARK_ERROR),
    onError = Color(Palette.DARK_ON_ERROR),
    errorContainer = Color(Palette.DARK_ERROR_CONTAINER),
    onErrorContainer = Color(Palette.DARK_ON_ERROR_CONTAINER),
    outline = Color(Palette.DARK_OUTLINE),
    outlineVariant = Color(Palette.DARK_OUTLINE_VARIANT),
    scrim = Color.Black,
    surfaceBright = Color(Palette.DARK_SURFACE_CONTAINER_HIGHEST),
    surfaceDim = Color(Palette.DARK_SURFACE),
    surfaceContainer = Color(Palette.DARK_SURFACE_CONTAINER),
    surfaceContainerHigh = Color(Palette.DARK_SURFACE_CONTAINER_HIGH),
    surfaceContainerHighest = Color(Palette.DARK_SURFACE_CONTAINER_HIGHEST),
    surfaceContainerLow = Color(Palette.DARK_SURFACE_CONTAINER_LOW),
    surfaceContainerLowest = Color(Palette.DARK_SURFACE_CONTAINER_LOWEST),
)

@Composable
fun BabyBookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        content = content,
    )
}
