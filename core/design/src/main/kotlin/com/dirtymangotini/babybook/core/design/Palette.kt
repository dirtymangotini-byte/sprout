package com.dirtymangotini.babybook.core.design

/**
 * Fixed, tested light colours for the fresh leaf style: cool paper background, deep leaf
 * green primary, indigo secondary and warm amber accent. Dynamic colour and dark theme are
 * not used because the app is a light, calm record book and the contrast guarantees must
 * hold. Values are argb. Keep in step with Theme.kt and ThemeContrastTest.
 */
object Palette {
    const val LIGHT_PRIMARY = 0xFF0A6B4E.toInt()
    const val LIGHT_ON_PRIMARY = 0xFFFFFFFF.toInt()
    const val LIGHT_PRIMARY_CONTAINER = 0xFFC9EADB.toInt()
    const val LIGHT_ON_PRIMARY_CONTAINER = 0xFF04281C.toInt()
    const val LIGHT_SECONDARY = 0xFF3A4A9F.toInt()
    const val LIGHT_ON_SECONDARY = 0xFFFFFFFF.toInt()
    const val LIGHT_SECONDARY_CONTAINER = 0xFFDCE2FF.toInt()
    const val LIGHT_ON_SECONDARY_CONTAINER = 0xFF111B4D.toInt()
    const val LIGHT_TERTIARY = 0xFF8F5200.toInt()
    const val LIGHT_ON_TERTIARY = 0xFFFFFFFF.toInt()
    const val LIGHT_TERTIARY_CONTAINER = 0xFFFFE0B8.toInt()
    const val LIGHT_ON_TERTIARY_CONTAINER = 0xFF341B00.toInt()
    const val LIGHT_ERROR = 0xFFB3261E.toInt()
    const val LIGHT_ON_ERROR = 0xFFFFFFFF.toInt()
    const val LIGHT_ERROR_CONTAINER = 0xFFF9DEDC.toInt()
    const val LIGHT_ON_ERROR_CONTAINER = 0xFF410E0B.toInt()
    const val LIGHT_BACKGROUND = 0xFFF2F7F3.toInt()
    const val LIGHT_ON_BACKGROUND = 0xFF16241D.toInt()
    const val LIGHT_SURFACE = 0xFFFFFFFF.toInt()
    const val LIGHT_ON_SURFACE = 0xFF16241D.toInt()
    const val LIGHT_SURFACE_VARIANT = 0xFFEBF3ED.toInt()
    const val LIGHT_ON_SURFACE_VARIANT = 0xFF52645B.toInt()
    const val LIGHT_OUTLINE = 0xFF58695F.toInt()
    const val LIGHT_OUTLINE_VARIANT = 0xFFC5D5CB.toInt()
    const val LIGHT_SURFACE_CONTAINER_LOWEST = 0xFFFFFFFF.toInt()
    const val LIGHT_SURFACE_CONTAINER_LOW = 0xFFF8FBF8.toInt()
    const val LIGHT_SURFACE_CONTAINER = 0xFFEBF3ED.toInt()
    const val LIGHT_SURFACE_CONTAINER_HIGH = 0xFFE2EEE6.toInt()
    const val LIGHT_SURFACE_CONTAINER_HIGHEST = 0xFFD8E8DD.toInt()
    const val LIGHT_INVERSE_SURFACE = 0xFF12261D.toInt()
    const val LIGHT_INVERSE_ON_SURFACE = 0xFFEEF6F0.toInt()
    const val LIGHT_INVERSE_PRIMARY = 0xFF7ADBB3.toInt()
}
