package com.dirtymangotini.babybook

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

data class AppLanguage(
    val tag: String,
    @StringRes val labelRes: Int,
    val rtl: Boolean = false,
) {
    val language: String get() = tag.substringBefore('-')
}

val AppLanguages: List<AppLanguage> = listOf(
    AppLanguage("en-GB", R.string.language_en_gb),
    AppLanguage("en-US", R.string.language_en_us),
    AppLanguage("es", R.string.language_es),
    AppLanguage("fr", R.string.language_fr),
    AppLanguage("de", R.string.language_de),
    AppLanguage("pl", R.string.language_pl),
    AppLanguage("ur", R.string.language_ur, rtl = true),
    AppLanguage("ar", R.string.language_ar, rtl = true),
)

fun isRtlTag(tag: String): Boolean = AppLanguages.firstOrNull { it.tag.equals(tag, ignoreCase = true) }?.rtl
    ?: (tag.substringBefore('-').lowercase() in setOf("ar", "ur", "fa", "he", "ps", "sd", "ug", "yi"))

fun selectedLanguageTag(currentTag: String): String? {
    val exact = AppLanguages.firstOrNull { it.tag.equals(currentTag, ignoreCase = true) }
    if (exact != null) return exact.tag
    return AppLanguages.filter { it.tag.substringBefore('-').equals(currentTag.substringBefore('-'), ignoreCase = true) }
        .let { matches -> if (currentTag.startsWith("en", ignoreCase = true)) matches.firstOrNull { it.tag == "en-GB" || it.tag == "en-US" }?.tag else null }
        ?: currentTag
}

/**
 * Uses AndroidX per-app language support. The selection is stored by AppCompat and
 * survives restarts. On Android 13 and later the system language screen also sees it.
 * This is only the display language and never changes a child's region.
 */
fun setAppLanguage(tag: String) {
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
}
