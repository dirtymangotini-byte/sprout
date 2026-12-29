package com.dirtymangotini.babybook.core.packs

import com.dirtymangotini.babybook.core.model.AgeRules
import java.time.LocalDate

object ScheduleResolver {
    fun correctionYears(pack: RegionPack, gestationWeeks: Int?): Int {
        val weeks = gestationWeeks ?: return 0
        return pack.reviewCorrectionRules
            .sortedBy { it.maxGestationWeeks }
            .firstOrNull { weeks <= it.maxGestationWeeks }
            ?.years
            ?: 0
    }

    fun nextReview(
        pack: RegionPack,
        dateOfBirth: LocalDate,
        dueDate: LocalDate?,
        gestationWeeks: Int?,
        today: LocalDate,
    ): NextReview? {
        val years = correctionYears(pack, gestationWeeks)
        val preterm = AgeRules.isPreterm(dateOfBirth, dueDate, gestationWeeks)
        val due = AgeRules.dueDateFor(dateOfBirth, dueDate, gestationWeeks)
        val useCorrected = preterm && years > 0 && due != null && today.isBefore(due.plusYears(years.toLong()))
        val ageDays = if (useCorrected) {
            AgeRules.correctedAgeDays(dateOfBirth, dueDate, gestationWeeks, today).coerceAtLeast(0)
        } else {
            AgeRules.ageDays(dateOfBirth, today)
        }
        val anchor = if (useCorrected) due!! else dateOfBirth
        val next = pack.reviews
            .filter { it.ageRange?.maxDays != null }
            .sortedBy { it.ageRange?.minDays ?: 0 }
            .firstOrNull { (it.ageRange?.maxDays ?: -1) >= ageDays }
            ?: return null
        val start = anchor.plusDays((next.ageRange?.minDays ?: 0).toLong())
        val end = next.ageRange?.maxDays?.let { anchor.plusDays(it.toLong()) }
        return NextReview(next, start, end, useCorrected)
    }
}
