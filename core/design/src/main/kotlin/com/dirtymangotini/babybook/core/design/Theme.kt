package com.dirtymangotini.babybook.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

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
    surfaceTint = Color.Transparent,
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

/** Leaf shapes: one soft cut corner gives every card and button the same gentle leaf form. */
private val LeafShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 3.dp),
    medium = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 5.dp),
    large = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomEnd = 26.dp, bottomStart = 8.dp),
    extraLarge = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomEnd = 30.dp, bottomStart = 10.dp),
)

/** Modern print style: serif display headings paired with clean sans-serif body text. */
private val AppTypography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

/** Sprout uses one calm light leaf theme on every screen. */
@Composable
fun BabyBookTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightScheme,
        typography = AppTypography,
        shapes = LeafShapes,
        content = content,
    )
}
