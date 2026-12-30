package com.dirtymangotini.babybook.core.design

import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    private fun check(name: String, foreground: Int, background: Int, minimum: Double = 4.5) {
        val ratio = Contrast.ratio(foreground, background)
        assertTrue("$name contrast $ratio is below $minimum", ratio >= minimum)
    }

    @Test
    fun lightThemeTextMeetsAa() {
        check("light onBackground/background", Palette.LIGHT_ON_BACKGROUND, Palette.LIGHT_BACKGROUND)
        check("light onSurface/surface", Palette.LIGHT_ON_SURFACE, Palette.LIGHT_SURFACE)
        check("light onSurface/surfaceVariant", Palette.LIGHT_ON_SURFACE, Palette.LIGHT_SURFACE_VARIANT)
        check("light onSurfaceVariant/surfaceVariant", Palette.LIGHT_ON_SURFACE_VARIANT, Palette.LIGHT_SURFACE_VARIANT)
        check("light onSurfaceVariant/background", Palette.LIGHT_ON_SURFACE_VARIANT, Palette.LIGHT_BACKGROUND)
        check("light onSurfaceVariant/surface", Palette.LIGHT_ON_SURFACE_VARIANT, Palette.LIGHT_SURFACE)
        check("light onSurfaceVariant/surfaceContainerLow", Palette.LIGHT_ON_SURFACE_VARIANT, Palette.LIGHT_SURFACE_CONTAINER_LOW)
        check("light onSurface/surfaceContainer", Palette.LIGHT_ON_SURFACE, Palette.LIGHT_SURFACE_CONTAINER)
        check("light onSurface/surfaceContainerHigh", Palette.LIGHT_ON_SURFACE, Palette.LIGHT_SURFACE_CONTAINER_HIGH)
        check("light onSurface/surfaceContainerHighest", Palette.LIGHT_ON_SURFACE, Palette.LIGHT_SURFACE_CONTAINER_HIGHEST)
        check("light onPrimary/primary", Palette.LIGHT_ON_PRIMARY, Palette.LIGHT_PRIMARY)
        check("light primary/background", Palette.LIGHT_PRIMARY, Palette.LIGHT_BACKGROUND)
        check("light primary/surfaceContainerLow", Palette.LIGHT_PRIMARY, Palette.LIGHT_SURFACE_CONTAINER_LOW)
        check("light onPrimaryContainer/primaryContainer", Palette.LIGHT_ON_PRIMARY_CONTAINER, Palette.LIGHT_PRIMARY_CONTAINER)
        check("light onSecondary/secondary", Palette.LIGHT_ON_SECONDARY, Palette.LIGHT_SECONDARY)
        check("light onSecondaryContainer/secondaryContainer", Palette.LIGHT_ON_SECONDARY_CONTAINER, Palette.LIGHT_SECONDARY_CONTAINER)
        check("light onTertiary/tertiary", Palette.LIGHT_ON_TERTIARY, Palette.LIGHT_TERTIARY)
        check("light onTertiaryContainer/tertiaryContainer", Palette.LIGHT_ON_TERTIARY_CONTAINER, Palette.LIGHT_TERTIARY_CONTAINER)
        check("light onError/error", Palette.LIGHT_ON_ERROR, Palette.LIGHT_ERROR)
        check("light onErrorContainer/errorContainer", Palette.LIGHT_ON_ERROR_CONTAINER, Palette.LIGHT_ERROR_CONTAINER)
        check("light inverseOnSurface/inverseSurface", Palette.LIGHT_INVERSE_ON_SURFACE, Palette.LIGHT_INVERSE_SURFACE)
        check("light inversePrimary/inverseSurface", Palette.LIGHT_INVERSE_PRIMARY, Palette.LIGHT_INVERSE_SURFACE)
        check("light primary/secondaryContainer", Palette.LIGHT_PRIMARY, Palette.LIGHT_SECONDARY_CONTAINER)
        check("light tertiaryContainer/primary", Palette.LIGHT_TERTIARY_CONTAINER, Palette.LIGHT_PRIMARY)
        check("light onSurface/surfaceContainer", Palette.LIGHT_ON_SURFACE, Palette.LIGHT_SURFACE_CONTAINER)
        check("light onSecondaryContainer/secondaryContainer", Palette.LIGHT_ON_SECONDARY_CONTAINER, Palette.LIGHT_SECONDARY_CONTAINER)
        check("light onTertiaryContainer/tertiaryContainer", Palette.LIGHT_ON_TERTIARY_CONTAINER, Palette.LIGHT_TERTIARY_CONTAINER)
        check("light outline/background", Palette.LIGHT_OUTLINE, Palette.LIGHT_BACKGROUND, 3.0)
    }

    @Test
    fun primaryButtonsMeetTheLargeTextThreshold() {
        check("light onPrimary/primary", Palette.LIGHT_ON_PRIMARY, Palette.LIGHT_PRIMARY, 4.5)
    }

    @Test
    fun schematicLinesMeetTheGraphicsThreshold() {
        check("light outline/surface", Palette.LIGHT_OUTLINE, Palette.LIGHT_SURFACE, 3.0)
    }
}
