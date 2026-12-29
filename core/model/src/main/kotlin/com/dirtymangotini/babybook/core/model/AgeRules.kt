package com.dirtymangotini.babybook.core.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class AgeParts(val years: Long, val months: Long, val days: Long)

object AgeRules {
    private const val TERM_DAYS = 280L
    private const val PRETERM_BEFORE_DAYS = 37 * 7
    private const val CHART_START_PMA_DAYS = 50 * 7

    fun ageDays(dateOfBirth: LocalDate, onDate: LocalDate): Long =
        ChronoUnit.DAYS.between(dateOfBirth, onDate).coerceAtLeast(0)

    fun dueDateFor(dateOfBirth: LocalDate, dueDate: LocalDate?, gestationWeeks: Int?): LocalDate? {
        if (dueDate != null) return dueDate
        if (gestationWeeks != null) {
            val gestationDays = gestationWeeks * 7L
            return dateOfBirth.plusDays((TERM_DAYS - gestationDays).coerceAtLeast(0))
        }
        return null
    }

    fun isPreterm(dateOfBirth: LocalDate, dueDate: LocalDate?, gestationWeeks: Int?): Boolean {
        if (gestationWeeks != null) return gestationWeeks * 7L < PRETERM_BEFORE_DAYS
        val due = dueDate ?: return false
        return ChronoUnit.DAYS.between(dateOfBirth, due) > (TERM_DAYS - PRETERM_BEFORE_DAYS)
    }

    fun gestationDaysAtBirth(dateOfBirth: LocalDate, dueDate: LocalDate?, gestationWeeks: Int?): Long {
        if (gestationWeeks != null) return gestationWeeks * 7L
        val due = dueDate ?: return TERM_DAYS
        return (TERM_DAYS - ChronoUnit.DAYS.between(dateOfBirth, due)).coerceIn(154, 315)
    }

    fun correctedAgeDays(
        dateOfBirth: LocalDate,
        dueDate: LocalDate?,
        gestationWeeks: Int?,
        onDate: LocalDate,
    ): Long {
        if (!isPreterm(dateOfBirth, dueDate, gestationWeeks)) return ageDays(dateOfBirth, onDate)
        val due = dueDateFor(dateOfBirth, dueDate, gestationWeeks) ?: return ageDays(dateOfBirth, onDate)
        return ChronoUnit.DAYS.between(due, onDate)
    }

    fun postmenstrualAgeDays(
        dateOfBirth: LocalDate,
        dueDate: LocalDate?,
        gestationWeeks: Int?,
        onDate: LocalDate,
    ): Long = gestationDaysAtBirth(dateOfBirth, dueDate, gestationWeeks) + ageDays(dateOfBirth, onDate)

    /**
     * Age used on a growth chart, or null when the point must stay in the table only.
     *
     * Preterm babies are not plotted before 50 weeks postmenstrual age. Their chart age
     * is corrected until the corrected age window ends. Term babies use actual age.
     */
    fun chartAgeDays(
        dateOfBirth: LocalDate,
        dueDate: LocalDate?,
        gestationWeeks: Int?,
        onDate: LocalDate,
        correctionUntilYears: Int = 2,
    ): Long? {
        if (onDate < dateOfBirth) return null
        if (!isPreterm(dateOfBirth, dueDate, gestationWeeks)) return ageDays(dateOfBirth, onDate)
        if (postmenstrualAgeDays(dateOfBirth, dueDate, gestationWeeks, onDate) < CHART_START_PMA_DAYS) {
            return null
        }
        val due = dueDateFor(dateOfBirth, dueDate, gestationWeeks) ?: return ageDays(dateOfBirth, onDate)
        val correctedWindowEnd = due.plusYears(correctionUntilYears.toLong())
        return if (onDate.isBefore(correctedWindowEnd)) {
            ChronoUnit.DAYS.between(due, onDate)
        } else {
            ageDays(dateOfBirth, onDate)
        }
    }

    /**
     * Corrected age is used for review prompts up to 1 year for birth at 32 to 36+6
     * weeks, and up to 2 years for birth before 32 weeks.
     */
    fun reviewCorrectionYears(gestationWeeks: Int?): Int = when {
        gestationWeeks == null -> 2
        gestationWeeks < 32 -> 2
        gestationWeeks < 37 -> 1
        else -> 0
    }

    fun partsBetween(start: LocalDate, end: LocalDate): AgeParts {
        if (end.isBefore(start)) return AgeParts(0, 0, 0)
        val period = java.time.Period.between(start, end)
        return AgeParts(period.years.toLong(), period.months.toLong(), period.days.toLong())
    }
}
