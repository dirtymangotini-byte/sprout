package com.dirtymangotini.babybook.core.packs

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackValidatorTest {
    private fun pack(
        sourceId: String = "who-2006",
        sourceUrl: String = "https://www.who.int/tools/child-growth-standards",
        chartId: String = "who2006-wfa-female",
        chartSource: String = "who-2006",
        reviews: List<ScheduleItem> = listOf(review("new-baby", AgeRange(7, 14), listOf("who-2006"), "2026-12-29")),
        immunisations: List<ScheduleItem> = listOf(review("8-weeks", AgeRange(56, 56), listOf("who-2006"), "2026-12-29")),
    ) = RegionPack(
        id = "test-pack",
        name = mapOf("en" to "Test pack"),
        version = "2026.12",
        effectiveFrom = "2026-12-29",
        labels = PackLabels(
            nappy = mapOf("en" to "nappy"),
            centile = mapOf("en" to "centile"),
            healthProfessional = mapOf("en" to "health visitor"),
            recordBook = mapOf("en" to "red book"),
        ),
        sources = listOf(
            PackSource(sourceId, "Source", "Publisher", sourceUrl, "2026-12-29", "2026-12-29"),
        ),
        reviews = reviews,
        immunisations = immunisations,
        growth = GrowthInfo(
            charts = listOf(
                ChartRef(
                    id = chartId,
                    measure = "weightForAge",
                    xAxis = "ageDays",
                    sex = "female",
                    minAgeDays = 0,
                    maxAgeDays = 1826,
                    sourceId = chartSource,
                    lineSet = listOf("3", "15", "50", "85", "97"),
                ),
            ),
            notice = mapOf("en" to "test notice"),
            banner = mapOf("en" to "test banner"),
        ),
        emergency = EmergencyInfo("999", mapOf("en" to "Call for an emergency"), "https://example.org/help"),
        export = ExportInfo("a4", mapOf("en" to "Summary"), mapOf("en" to "Parent-held summary")),
    )

    private fun review(id: String, age: AgeRange?, sources: List<String>, date: String) = ScheduleItem(
        id = id,
        title = mapOf("en" to "Item $id"),
        ageRange = age,
        sourceIds = sources,
        reviewDate = date,
    )

    @Test
    fun validPackPasses() {
        assertTrue(PackValidator.validate(pack()).isEmpty())
    }

    @Test
    fun missingAgeRangeFails() {
        val errors = PackValidator.validate(pack(reviews = listOf(review("new-baby", null, listOf("who-2006"), "2026-12-29"))))
        assertTrue(errors.any { it.contains("has no age range") })
    }

    @Test
    fun missingSourceReferenceFails() {
        val errors = PackValidator.validate(
            pack(reviews = listOf(review("new-baby", AgeRange(7, 14), listOf("missing-source"), "2026-12-29"))),
        )
        assertTrue(errors.any { it.contains("missing source") })
    }

    @Test
    fun emptySourceListFails() {
        val errors = PackValidator.validate(
            pack(immunisations = listOf(review("8-weeks", AgeRange(56, 56), emptyList(), "2026-12-29"))),
        )
        assertTrue(errors.any { it.contains("has no source") })
    }

    @Test
    fun duplicateIdsFail() {
        val duplicate = review("same", AgeRange(1, 2), listOf("who-2006"), "2026-12-29")
        val errors = PackValidator.validate(pack(reviews = listOf(duplicate, duplicate.copy(title = mapOf("en" to "Other")))))
        assertTrue(errors.any { it.contains("duplicate") })
    }

    @Test
    fun badLinksFail() {
        val errors = PackValidator.validate(pack(sourceUrl = "http://example.org/file"))
        assertTrue(errors.any { it.contains("https") })
    }

    @Test
    fun badReviewDateFails() {
        val errors = PackValidator.validate(
            pack(reviews = listOf(review("new-baby", AgeRange(7, 14), listOf("who-2006"), "29/12/2026"))),
        )
        assertTrue(errors.any { it.contains("iso date") })
    }

    @Test
    fun ukWhoChartIsRejected() {
        val errors = PackValidator.validate(pack(chartId = "uk-who-0-4-weight"))
        assertTrue(errors.any { it.contains("licensed uk chart") })
        assertTrue(errors.any { it.contains("free who2006") })
    }

    @Test
    fun chartFromNonFreeSourceIsRejected() {
        val badSource = pack(
            sourceId = "uk-who",
            chartSource = "uk-who",
            chartId = "who2006-wfa-female",
        )
        val errors = PackValidator.validate(badSource)
        assertTrue(errors.any { it.contains("not a free who or cdc source") })
    }

    @Test
    fun chartNeedsCompleteAgeRangeAndLines() {
        val badChart = pack().let { p ->
            p.copy(growth = p.growth.copy(charts = listOf(p.growth.charts.first().copy(maxAgeDays = null, lineSet = emptyList()))))
        }
        val errors = PackValidator.validate(badChart)
        assertTrue(errors.any { it.contains("complete age range") })
        assertTrue(errors.any { it.contains("no line set") })
    }

    @Test
    fun pooContentNeedsDisclaimerAndSource() {
        val withPoo = pack().let {
            it.copy(poo = PooInfo(colourWords = listOf("brown"), consistencyOptions = listOf("soft")))
        }
        val errors = PackValidator.validate(withPoo)
        assertTrue(errors.any { it.contains("poo disclaimer") })
        assertTrue(errors.any { it.contains("poo has no source") })
    }

    @Test
    fun duplicateSourceIdsFail() {
        val base = pack()
        val errors = PackValidator.validate(base.copy(sources = base.sources + base.sources.first()))
        assertTrue(errors.any { it.contains("duplicate source id") })
        assertFalse(errors.isEmpty())
    }
}
