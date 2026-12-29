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
        check("light onSurfaceVariant/surfaceVariant", Palette.LIGHT_ON_SURFACE_VARIANT, Palette.LIGHT_SURFACE_VARIANT)
        check("light onSurface/surfaceContainer", Palette.LIGHT_ON_SURFACE, Palette.LIGHT_SURFACE_CONTAINER)
        check("light onSurface/surfaceContainerHigh", Palette.LIGHT_ON_SURFACE, Palette.LIGHT_SURFACE_CONTAINER_HIGH)
        check("light onSurface/surfaceContainerHighest", Palette.LIGHT_ON_SURFACE, Palette.LIGHT_SURFACE_CONTAINER_HIGHEST)
        check("light onPrimary/primary", Palette.LIGHT_ON_PRIMARY, Palette.LIGHT_PRIMARY)
        check("light onPrimaryContainer/primaryContainer", Palette.LIGHT_ON_PRIMARY_CONTAINER, Palette.LIGHT_PRIMARY_CONTAINER)
        check("light onSecondary/secondary", Palette.LIGHT_ON_SECONDARY, Palette.LIGHT_SECONDARY)
        check("light onSecondaryContainer/secondaryContainer", Palette.LIGHT_ON_SECONDARY_CONTAINER, Palette.LIGHT_SECONDARY_CONTAINER)
        check("light onTertiary/tertiary", Palette.LIGHT_ON_TERTIARY, Palette.LIGHT_TERTIARY)
        check("light onTertiaryContainer/tertiaryContainer", Palette.LIGHT_ON_TERTIARY_CONTAINER, Palette.LIGHT_TERTIARY_CONTAINER)
        check("light onError/error", Palette.LIGHT_ON_ERROR, Palette.LIGHT_ERROR)
        check("light onErrorContainer/errorContainer", Palette.LIGHT_ON_ERROR_CONTAINER, Palette.LIGHT_ERROR_CONTAINER)
        check("light inverseOnSurface/inverseSurface", Palette.LIGHT_INVERSE_ON_SURFACE, Palette.LIGHT_INVERSE_SURFACE)
        check("light inversePrimary/inverseSurface", Palette.LIGHT_INVERSE_PRIMARY, Palette.LIGHT_INVERSE_SURFACE)
    }

    @Test
    fun darkThemeTextMeetsAa() {
        check("dark onBackground/background", Palette.DARK_ON_BACKGROUND, Palette.DARK_BACKGROUND)
        check("dark onSurface/surface", Palette.DARK_ON_SURFACE, Palette.DARK_SURFACE)
        check("dark onSurfaceVariant/surfaceVariant", Palette.DARK_ON_SURFACE_VARIANT, Palette.DARK_SURFACE_VARIANT)
        check("dark onSurface/surfaceContainer", Palette.DARK_ON_SURFACE, Palette.DARK_SURFACE_CONTAINER)
        check("dark onSurface/surfaceContainerHigh", Palette.DARK_ON_SURFACE, Palette.DARK_SURFACE_CONTAINER_HIGH)
        check("dark onSurface/surfaceContainerHighest", Palette.DARK_ON_SURFACE, Palette.DARK_SURFACE_CONTAINER_HIGHEST)
        check("dark onPrimary/primary", Palette.DARK_ON_PRIMARY, Palette.DARK_PRIMARY)
        check("dark onPrimaryContainer/primaryContainer", Palette.DARK_ON_PRIMARY_CONTAINER, Palette.DARK_PRIMARY_CONTAINER)
        check("dark onSecondary/secondary", Palette.DARK_ON_SECONDARY, Palette.DARK_SECONDARY)
        check("dark onSecondaryContainer/secondaryContainer", Palette.DARK_ON_SECONDARY_CONTAINER, Palette.DARK_SECONDARY_CONTAINER)
        check("dark onTertiary/tertiary", Palette.DARK_ON_TERTIARY, Palette.DARK_TERTIARY)
        check("dark onTertiaryContainer/tertiaryContainer", Palette.DARK_ON_TERTIARY_CONTAINER, Palette.DARK_TERTIARY_CONTAINER)
        check("dark onError/error", Palette.DARK_ON_ERROR, Palette.DARK_ERROR)
        check("dark onErrorContainer/errorContainer", Palette.DARK_ON_ERROR_CONTAINER, Palette.DARK_ERROR_CONTAINER)
        check("dark inverseOnSurface/inverseSurface", Palette.DARK_INVERSE_ON_SURFACE, Palette.DARK_INVERSE_SURFACE)
        check("dark inversePrimary/inverseSurface", Palette.DARK_INVERSE_PRIMARY, Palette.DARK_INVERSE_SURFACE)
    }

    @Test
    fun primaryButtonsMeetTheLargeTextThreshold() {
        check("light onPrimary/primary", Palette.LIGHT_ON_PRIMARY, Palette.LIGHT_PRIMARY, 4.5)
        check("dark onPrimary/primary", Palette.DARK_ON_PRIMARY, Palette.DARK_PRIMARY, 4.5)
    }
}
