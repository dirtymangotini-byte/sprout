package com.dirtymangotini.babybook.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AgeRulesTest {
    private val dob = LocalDate.of(2026, 1, 1)

    @Test
    fun termBabyPlotsFromBirthAtActualAge() {
        assertFalse(AgeRules.isPreterm(dob, null, 40))
        assertNull(AgeRules.chartAgeDays(dob, null, 40, dob.minusDays(1)))
        assertEquals(30L, AgeRules.chartAgeDays(dob, null, 40, dob.plusDays(30)))
    }

    @Test
    fun pretermBabyIsNotPlottedBefore50WeeksPostmenstrualAge() {
        val due = LocalDate.of(2026, 3, 12)
        val early = LocalDate.of(2026, 1, 1)
        assertTrue(AgeRules.isPreterm(early, due, 30))
        assertNull(AgeRules.chartAgeDays(early, due, 30, due.plusDays(69)))
        val start = due.plusDays(70)
        assertEquals(70L, AgeRules.chartAgeDays(early, due, 30, start))
    }

    @Test
    fun correctedAgeUsesDueDate() {
        val due = LocalDate.of(2026, 3, 12)
        val early = LocalDate.of(2026, 1, 1)
        assertEquals(-70L, AgeRules.correctedAgeDays(early, due, 30, early))
        assertEquals(0L, AgeRules.correctedAgeDays(early, due, 30, due))
        assertEquals(71L, AgeRules.correctedAgeDays(early, due, 30, due.plusDays(71)))
    }

    @Test
    fun reviewRulesMatchTheSpec() {
        assertEquals(2, AgeRules.reviewCorrectionYears(31))
        assertEquals(1, AgeRules.reviewCorrectionYears(32))
        assertEquals(1, AgeRules.reviewCorrectionYears(36))
        assertEquals(0, AgeRules.reviewCorrectionYears(37))
    }

    @Test
    fun reviewPromptsStopUsingCorrectedAgeAtTheWindowEnd() {
        val due = LocalDate.of(2026, 3, 12)
        val early = LocalDate.of(2026, 1, 1)
        // 1 year after the due date, the corrected window for 33 weeks ends.
        val before = AgeRules.chartAgeDays(early, due, 33, due.plusYears(1).minusDays(1))
        val after = AgeRules.chartAgeDays(early, due, 33, due.plusYears(1))
        assertTrue(after!! > before!!)
    }
}
