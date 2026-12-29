package com.dirtymangotini.babybook.core.packs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScheduleResolverTest {
    private val date = LocalDate.of(2026, 6, 1)

    private fun item(id: String, min: Int, max: Int) = ScheduleItem(
        id = id,
        title = mapOf("en" to id),
        ageRange = AgeRange(min, max),
        sourceIds = listOf("s"),
        reviewDate = "2026-12-29",
    )

    private val pack = RegionPack(
        id = "test-pack",
        name = mapOf("en" to "Test"),
        version = "1",
        effectiveFrom = "2026-12-29",
        labels = PackLabels(
            nappy = mapOf("en" to "nappy"),
            centile = mapOf("en" to "centile"),
            healthProfessional = mapOf("en" to "health visitor"),
            recordBook = mapOf("en" to "red book"),
        ),
        sources = listOf(PackSource("s", "S", "P", "https://example.org", "2026-12-29", "2026-12-29")),
        reviews = listOf(item("early", 10, 14), item("later", 42, 56)),
        reviewCorrectionRules = listOf(ReviewCorrectionRule(31, 2), ReviewCorrectionRule(36, 1)),
        growth = GrowthInfo(
            charts = listOf(
                ChartRef("who2006-wfa-female", "weightForAge", "ageDays", "female", 0, 1826, sourceId = "s", lineSet = listOf("50")),
            ),
            notice = mapOf("en" to "n"),
            banner = mapOf("en" to "b"),
        ),
        emergency = EmergencyInfo("999", mapOf("en" to "e"), "https://example.org"),
        export = ExportInfo("a4", mapOf("en" to "t"), mapOf("en" to "d")),
    )

    @Test
    fun picksTheFirstReviewBandNotYetPassed() {
        val review = ScheduleResolver.nextReview(pack, date, null, 40, date.plusDays(12))
        assertNotNull(review)
        assertEquals("early", review!!.item.id)
        assertFalse(review.usesCorrectedAge)
        assertEquals(date.plusDays(10), review.windowStart)
        assertEquals(date.plusDays(14), review.windowEnd)
    }

    @Test
    fun returnsNullAfterTheLastBand() {
        val review = ScheduleResolver.nextReview(pack, date, null, 40, date.plusDays(100))
        assertTrue(review == null)
    }

    @Test
    fun correctedAgeExtendsTheReviewWindowForPretermBabies() {
        val due = LocalDate.of(2026, 8, 1)
        val born = LocalDate.of(2026, 6, 1)
        // 33 weeker, 14 days actual age. Corrected age is negative, so first band is upcoming.
        val review = ScheduleResolver.nextReview(pack, born, due, 33, born.plusDays(14))
        assertNotNull(review)
        assertTrue(review!!.usesCorrectedAge)
        assertEquals(due.plusDays(10), review.windowStart)
    }

    @Test
    fun correctionRulesComeFromThePack() {
        assertEquals(2, ScheduleResolver.correctionYears(pack, 30))
        assertEquals(1, ScheduleResolver.correctionYears(pack, 36))
        assertEquals(0, ScheduleResolver.correctionYears(pack, 40))
    }
}
