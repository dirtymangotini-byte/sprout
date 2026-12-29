package com.dirtymangotini.babybook

import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.model.Units
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun localeOf(context: android.content.Context): Locale =
    context.resources.configuration.locales[0] ?: Locale.getDefault()

fun formatEpochDate(epochMillis: Long, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        .format(Instant.ofEpochMilli(epochMillis).atZone(zone))

fun formatEpochDateTime(epochMillis: Long, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
        .format(Instant.ofEpochMilli(epochMillis).atZone(zone))

fun formatEpochTime(epochMillis: Long, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
        .format(Instant.ofEpochMilli(epochMillis).atZone(zone))

fun formatIsoDate(isoDate: String, locale: Locale): String = try {
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(LocalDate.parse(isoDate))
} catch (_: Exception) {
    isoDate
}

fun formatNumber(value: BigDecimal, locale: Locale, maxFractionDigits: Int = 1): String {
    val format = NumberFormat.getNumberInstance(locale)
    format.minimumFractionDigits = 0
    format.maximumFractionDigits = maxFractionDigits
    return format.format(value)
}

fun formatNumber(value: Number, locale: Locale, maxFractionDigits: Int = 1): String =
    formatNumber(BigDecimal(value.toString()), locale, maxFractionDigits)

fun formatSignedNumber(value: Double, locale: Locale, maxFractionDigits: Int = 2): String {
    val format = NumberFormat.getNumberInstance(locale)
    format.minimumFractionDigits = 0
    format.maximumFractionDigits = maxFractionDigits
    val text = format.format(value)
    return if (value > 0.0) "+$text" else text
}

fun ageAtDateShort(context: android.content.Context, dateOfBirth: String, onDate: String): String? {
    val dob = runCatching { LocalDate.parse(dateOfBirth) }.getOrNull() ?: return null
    val date = runCatching { LocalDate.parse(onDate) }.getOrNull() ?: return null
    val parts = com.dirtymangotini.babybook.core.model.AgeRules.partsBetween(dob, date)
    val days = com.dirtymangotini.babybook.core.model.AgeRules.ageDays(dob, date)
    return when {
        parts.years == 0L && parts.months == 0L -> context.getString(R.string.age_short_days, days.toInt())
        parts.years == 0L -> context.getString(R.string.age_short_months, parts.months.toInt())
        else -> context.getString(R.string.age_short_years_months, parts.years.toInt(), parts.months.toInt())
    }
}

fun measurementValueText(type: MeasurementType, valueMilli: Long, imperial: Boolean, locale: Locale): String {
    val unit = Units.unitFor(type, imperial)
    val value = Units.displayValue(type, valueMilli, imperial)
    val maxFraction = if (type == MeasurementType.WEIGHT) {
        if (imperial) 2 else 2
    } else {
        if (imperial) 2 else 1
    }
    return "${formatNumber(value, locale, maxFraction)} $unit"
}

fun metricMeasurementText(type: MeasurementType, valueMilli: Long, locale: Locale): String {
    val unit = Units.canonicalMetricUnit(type)
    val value = Units.fromMetricMilli(type, valueMilli, unit)
    return "${formatNumber(value, locale, 2)} $unit"
}
