package com.dirtymangotini.babybook.core.exchange

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

enum class CsvTarget { FEED, NAPPY, SLEEP, GROWTH, NOTE }

enum class CsvField {
    OCCURRED_AT,
    ENDED_AT,
    DURATION_MINUTES,
    AMOUNT_ML,
    NAPPY_KIND,
    MEASURE_VALUE,
    MEASURE_UNIT,
    NOTE,
}

object CsvImport {
    fun fieldsFor(target: CsvTarget): List<CsvField> = when (target) {
        CsvTarget.FEED -> listOf(CsvField.OCCURRED_AT, CsvField.AMOUNT_ML, CsvField.NOTE)
        CsvTarget.NAPPY -> listOf(CsvField.OCCURRED_AT, CsvField.NAPPY_KIND, CsvField.NOTE)
        CsvTarget.SLEEP -> listOf(CsvField.OCCURRED_AT, CsvField.ENDED_AT, CsvField.DURATION_MINUTES, CsvField.NOTE)
        CsvTarget.GROWTH -> listOf(CsvField.OCCURRED_AT, CsvField.MEASURE_VALUE, CsvField.MEASURE_UNIT, CsvField.NOTE)
        CsvTarget.NOTE -> listOf(CsvField.OCCURRED_AT, CsvField.NOTE)
    }

    private val synonyms: Map<CsvField, List<String>> = mapOf(
        CsvField.OCCURRED_AT to listOf("occurredat", "startedat", "start", "datetime", "timestamp", "when", "date", "time", "at"),
        CsvField.ENDED_AT to listOf("endedat", "end", "endtime", "finish", "to"),
        CsvField.DURATION_MINUTES to listOf("durationminutes", "duration", "minutes", "mins"),
        CsvField.AMOUNT_ML to listOf("amountml", "amount", "ml", "volume", "quantity"),
        CsvField.NAPPY_KIND to listOf("nappykind", "nappy", "diaper", "type", "kind"),
        CsvField.MEASURE_VALUE to listOf("measurevalue", "value", "weight", "length", "height", "head", "amount"),
        CsvField.MEASURE_UNIT to listOf("measureunit", "unit", "units"),
        CsvField.NOTE to listOf("note", "notes", "comment", "comments", "text", "details"),
    )

    private fun normalize(header: String): String = header.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    fun autoMap(headers: List<String>, target: CsvTarget): Map<CsvField, Int?> {
        val normalized = headers.map { normalize(it) }
        val result = mutableMapOf<CsvField, Int?>()
        fieldsFor(target).forEach { field ->
            val match = synonyms.getValue(field).firstNotNullOfOrNull { token ->
                val exact = normalized.indexOf(token)
                if (exact >= 0) exact else normalized.indexOfFirst { it.contains(token) && it.isNotBlank() }.takeIf { it >= 0 }
            }
            result[field] = match
        }
        return result
    }

    fun parseDateTime(text: String, defaultZone: ZoneId): Long? {
        val value = text.trim()
        if (value.isEmpty()) return null
        try {
            return Instant.parse(value).toEpochMilli()
        } catch (_: DateTimeParseException) { /* try next */ }
        try {
            return OffsetDateTime.parse(value).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) { /* try next */ }
        try {
            return ZonedDateTime.parse(value).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) { /* try next */ }
        val zone = try { ZoneId.of(value.substringAfterLast(' ', "").takeIf { it.contains('/') } ?: defaultZone.id) } catch (_: Exception) { defaultZone }
        val withoutZone = if (zone.id != defaultZone.id && value.endsWith(zone.id)) value.removeSuffix(zone.id).trim() else value

        val localDate = try { LocalDate.parse(withoutZone) } catch (_: DateTimeParseException) { null }
        if (localDate != null) return localDate.atStartOfDay(zone).toInstant().toEpochMilli()

        val formats = listOf(
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.ROOT),
            DateTimeFormatter.ofPattern("d/M/yyyy H:mm", Locale.ROOT),
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT),
            DateTimeFormatter.ofPattern("MM/dd/yyyy h:mm a", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("M/d/yyyy h:mm a", Locale.ENGLISH),
        )
        formats.forEach { formatter ->
            try {
                return LocalDateTime.parse(withoutZone, formatter).atZone(zone).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) { /* try next */ }
        }
        return null
    }

    fun millisecondsToLocalDate(epochMillis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    fun startOfDay(date: LocalDate, zone: ZoneId): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()

    fun withTime(date: LocalDate, time: LocalTime, zone: ZoneId): Long = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
}
