package com.dirtymangotini.babybook.core.design

/**
 * Fixed, tested light colours: warm ivory surfaces, terracotta primary, sage secondary and
 * a soft iris accent. Dynamic colour and dark theme are not used because the app is a
 * light, calm record book and the contrast guarantees must hold. Values are argb.
 * Keep in step with Theme.kt and ThemeContrastTest.
 */
object Palette {
    const val LIGHT_PRIMARY = 0xFFA64B2A.toInt()
    const val LIGHT_ON_PRIMARY = 0xFFFFFFFF.toInt()
    const val LIGHT_PRIMARY_CONTAINER = 0xFFFFE0D0.toInt()
    const val LIGHT_ON_PRIMARY_CONTAINER = 0xFF3C1406.toInt()
    const val LIGHT_SECONDARY = 0xFF3F6B58.toInt()
    const val LIGHT_ON_SECONDARY = 0xFFFFFFFF.toInt()
    const val LIGHT_SECONDARY_CONTAINER = 0xFFD3EADE.toInt()
    const val LIGHT_ON_SECONDARY_CONTAINER = 0xFF0E2A1F.toInt()
    const val LIGHT_TERTIARY = 0xFF6A5A8F.toInt()
    const val LIGHT_ON_TERTIARY = 0xFFFFFFFF.toInt()
    const val LIGHT_TERTIARY_CONTAINER = 0xFFE9E2F7.toInt()
    const val LIGHT_ON_TERTIARY_CONTAINER = 0xFF241B3B.toInt()
    const val LIGHT_ERROR = 0xFFB3261E.toInt()
    const val LIGHT_ON_ERROR = 0xFFFFFFFF.toInt()
    const val LIGHT_ERROR_CONTAINER = 0xFFF9DEDC.toInt()
    const val LIGHT_ON_ERROR_CONTAINER = 0xFF410E0B.toInt()
    const val LIGHT_BACKGROUND = 0xFFFAF4EC.toInt()
    const val LIGHT_ON_BACKGROUND = 0xFF2E2824.toInt()
    const val LIGHT_SURFACE = 0xFFFFFBF6.toInt()
    const val LIGHT_ON_SURFACE = 0xFF2E2824.toInt()
    const val LIGHT_SURFACE_VARIANT = 0xFFF3E7DB.toInt()
    const val LIGHT_ON_SURFACE_VARIANT = 0xFF6B5D54.toInt()
    const val LIGHT_OUTLINE = 0xFF8B7A6D.toInt()
    const val LIGHT_OUTLINE_VARIANT = 0xFFDCCBC0.toInt()
    const val LIGHT_SURFACE_CONTAINER_LOWEST = 0xFFFFFFFF.toInt()
    const val LIGHT_SURFACE_CONTAINER_LOW = 0xFFFFF7F0.toInt()
    const val LIGHT_SURFACE_CONTAINER = 0xFFF8EFE6.toInt()
    const val LIGHT_SURFACE_CONTAINER_HIGH = 0xFFF3E7DB.toInt()
    const val LIGHT_SURFACE_CONTAINER_HIGHEST = 0xFFEDDFD2.toInt()
    const val LIGHT_INVERSE_SURFACE = 0xFF332D29.toInt()
    const val LIGHT_INVERSE_ON_SURFACE = 0xFFFFF7F0.toInt()
    const val LIGHT_INVERSE_PRIMARY = 0xFFFFB59A.toInt()
}
