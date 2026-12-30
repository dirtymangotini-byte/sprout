package com.dirtymangotini.babybook

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.dirtymangotini.babybook.core.data.ChildEntity
import com.dirtymangotini.babybook.core.model.AgeRules
import com.dirtymangotini.babybook.core.model.LogType
import com.dirtymangotini.babybook.core.packs.RegionPack
import com.dirtymangotini.babybook.core.packs.resolve
import java.time.LocalDate
import java.util.Locale

fun nappyWordInSentence(word: String, locale: Locale): String {
    if (word.isEmpty() || locale.language == "de") return word
    return word.replaceFirstChar { it.lowercase(locale) }
}

fun logTypeLabel(context: Context, type: LogType, nappyWord: String): String {
    val word = nappyWordInSentence(nappyWord, context.resources.configuration.locales[0])
    return when (type) {
        LogType.BREAST_FEED -> context.getString(R.string.log_breast_feed)
        LogType.BOTTLE_FEED, LogType.EXPRESSED_FEED -> context.getString(R.string.log_bottle_feed)
        LogType.NAPPY_WET -> context.getString(R.string.quick_wet_nappy, word)
        LogType.NAPPY_DIRTY -> context.getString(R.string.quick_dirty_nappy, word)
        LogType.NAPPY_BOTH -> "${context.getString(R.string.nappy_wet)} + ${context.getString(R.string.nappy_dirty)} $word"
        LogType.SLEEP -> context.getString(R.string.log_sleep)
        LogType.MEDICINE, LogType.VITAMIN_D -> context.getString(R.string.log_medicine)
        LogType.SOLIDS, LogType.PUMPING, LogType.TEMPERATURE -> context.getString(R.string.log_other)
    }
}

@Composable
fun regionWordNappy(pack: RegionPack?): String {
    val tag = LocalConfiguration.current.locales[0].toLanguageTag()
    val fromPack = pack?.labels?.nappy?.resolve(tag).orEmpty()
    return fromPack.ifBlank { stringResource(R.string.nappy_default) }
}

@Composable
fun ageText(child: ChildEntity, today: LocalDate = LocalDate.now()): String {
    val dob = runCatching { LocalDate.parse(child.dateOfBirth) }.getOrNull() ?: return ""
    val days = AgeRules.ageDays(dob, today)
    return when {
        days < 28 -> stringResource(R.string.age_days, days.toInt())
        days < 730 -> stringResource(R.string.age_months, (days / 30).toInt())
        else -> {
            val parts = AgeRules.partsBetween(dob, today)
            if (parts.months == 0L) stringResource(R.string.age_years, parts.years.toInt())
            else stringResource(R.string.age_years_months, parts.years.toInt(), parts.months.toInt())
        }
    }
}

fun ageTextForPdf(context: Context, dateOfBirth: LocalDate, onDate: LocalDate): String {
    val days = AgeRules.ageDays(dateOfBirth, onDate)
    return when {
        days < 31 -> context.getString(R.string.pdf_age_days, days.toInt())
        days < 730 -> context.getString(R.string.pdf_age_months, (days / 30).toInt())
        else -> context.getString(R.string.pdf_age_years, (days / 365).toInt())
    }
}

fun regionDisplayName(pack: RegionPack?, regionId: String?, localeTag: String, notSet: String): String =
    if (regionId == null) notSet else pack?.name?.resolve(localeTag)?.takeIf { it.isNotBlank() } ?: regionId
