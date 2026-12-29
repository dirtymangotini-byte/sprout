package com.dirtymangotini.babybook

import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.model.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ChartResolverTest {
    private val tables = TestFixtures.tables()
    private val uk = TestFixtures.pack("uk-eng")
    private val usa = TestFixtures.pack("usa")
    private val nineLines = listOf("0.4", "2", "9", "25", "50", "75", "91", "98", "99.6")

    @Test
    fun chartDataCoversEverySupportedPackChart() {
        assertEquals(16, tables.size)
        val supported = setOf("weightForAge", "lengthForAge", "heightForAge", "headForAge")
        listOf(uk, usa).forEach { pack ->
            pack.growth.charts.forEach { chart ->
                assertEquals("${pack.id}/${chart.id} needs nine centile lines", nineLines, chart.lineSet)
                if (chart.measure in supported && chart.xAxis == "ageDays") {
                    assertTrue(
                        "${pack.id}/${chart.id} has no lms data",
                        tables.containsKey(ChartResolver.tableKey(chart)),
                    )
                }
            }
        }
    }

    @Test
    fun growthTableCalculatesCentileAndZScoreFromLms() {
        val child = TestFixtures.child(sex = Sex.FEMALE, dob = "2025-01-01", regionId = "uk-eng")
        val weight = TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2026, 1, 1), 9_600L)
        val stat = ChartResolver.growthStat(uk, tables, child, weight)
        assertNotNull(stat)
        assertTrue(stat!!.centile in 0.0..1.0)
        assertTrue(stat.zScore in -4.0..4.0)
        // WHO girls weight-for-age at 12 months: median 8.9 kg, so 9.6 kg is above the 50th.
        assertTrue(stat.centile > 0.5)
    }

    @Test
    fun ukChartsUseWho2006ThenWho2007() {
        val child = TestFixtures.child(sex = Sex.FEMALE, dob = "2025-01-01", regionId = "uk-eng")
        val measurements = listOf(
            TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2025, 7, 1), 7_300L),
            TestFixtures.measurement("w2", MeasurementType.WEIGHT, LocalDate.of(2031, 1, 1), 20_000L),
        )
        val geometry = ChartResolver.geometry(
            pack = uk,
            tables = tables,
            child = child,
            measurements = measurements,
            group = ChartMeasure.WEIGHT,
            imperial = false,
            today = LocalDate.of(2031, 2, 1),
        )!!
        assertEquals(listOf("who-2006", "who-2007"), geometry.segments.map { it.sourceId })
        assertEquals(2, geometry.points.size)
        assertEquals(0, geometry.points[0].segmentIndex)
        assertEquals(1, geometry.points[1].segmentIndex)
        assertTrue(ChartResolver.joinAcross(geometry.segments, geometry.points[0], geometry.points[1]))
        assertNotNull(geometry.switch)
        assertEquals(1826.0, geometry.switch!!.x, 0.01)
        assertEquals("who-2006", geometry.switch!!.fromSourceId)
        assertEquals("who-2007", geometry.switch!!.toSourceId)

        val height = ChartResolver.geometry(
            pack = uk,
            tables = tables,
            child = child,
            measurements = listOf(
                TestFixtures.measurement("l1", MeasurementType.LENGTH, LocalDate.of(2027, 1, 1), 86_000L),
                TestFixtures.measurement("h1", MeasurementType.HEIGHT, LocalDate.of(2032, 1, 1), 118_000L),
            ),
            group = ChartMeasure.LENGTH_HEIGHT,
            imperial = false,
            today = LocalDate.of(2032, 2, 1),
        )!!
        assertEquals(listOf("lengthForAge", "heightForAge"), height.segments.map { it.chart.measure })
        assertEquals(2, height.points.size)
    }

    @Test
    fun usaChartsSwitchFromWhoToCdcAtTwoYearsAndDoNotJoinPoints() {
        val child = TestFixtures.child(sex = Sex.MALE, dob = "2025-01-01", regionId = "usa")
        val measurements = listOf(
            TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2026, 7, 1), 10_000L),
            TestFixtures.measurement("w2", MeasurementType.WEIGHT, LocalDate.of(2026, 12, 15), 11_200L),
            TestFixtures.measurement("w3", MeasurementType.WEIGHT, LocalDate.of(2028, 1, 15), 14_500L),
        )
        val geometry = ChartResolver.geometry(
            pack = usa,
            tables = tables,
            child = child,
            measurements = measurements,
            group = ChartMeasure.WEIGHT,
            imperial = false,
            today = LocalDate.of(2028, 2, 1),
        )!!
        assertEquals(listOf("who-2006", "cdc-2000"), geometry.segments.map { it.sourceId })
        assertEquals(730.0, geometry.switch!!.x, 0.01)
        assertEquals("who-2006", geometry.switch!!.fromSourceId)
        assertEquals("cdc-2000", geometry.switch!!.toSourceId)
        assertEquals(0, geometry.points[0].segmentIndex)
        assertEquals(0, geometry.points[1].segmentIndex)
        assertEquals(1, geometry.points[2].segmentIndex)
        assertTrue(ChartResolver.joinAcross(geometry.segments, geometry.points[0], geometry.points[1]))
        assertFalse(ChartResolver.joinAcross(geometry.segments, geometry.points[1], geometry.points[2]))

        val head = ChartResolver.geometry(
            pack = usa,
            tables = tables,
            child = child,
            measurements = listOf(
                TestFixtures.measurement("h1", MeasurementType.HEAD, LocalDate.of(2026, 1, 1), 46_000L),
                TestFixtures.measurement("h2", MeasurementType.HEAD, LocalDate.of(2027, 7, 1), 48_000L),
                TestFixtures.measurement("h3", MeasurementType.HEAD, LocalDate.of(2029, 1, 1), 50_000L),
            ),
            group = ChartMeasure.HEAD,
            imperial = false,
            today = LocalDate.of(2029, 2, 1),
        )!!
        assertEquals(listOf("who-2006", "cdc-2000"), head.segments.map { it.sourceId })
        assertEquals(2, head.segments.size)
        assertEquals(0, head.points[0].segmentIndex)
        assertEquals(1, head.points[1].segmentIndex)
        val outOfRange = ChartResolver.growthStat(usa, tables, child, head.points.getOrNull(2)?.measurement ?: TestFixtures.measurement("h3", MeasurementType.HEAD, LocalDate.of(2029, 1, 1), 50_000L))
        assertNull(outOfRange)
    }

    @Test
    fun centileLinesAreOrderedAndLabelsMapToResources() {
        val segment = ChartResolver.segments(uk, tables, Sex.FEMALE, ChartMeasure.WEIGHT).first()
        val low = ChartResolver.curveValues(segment, 0.004, 24)
        val mid = ChartResolver.curveValues(segment, 0.5, 24)
        val high = ChartResolver.curveValues(segment, 0.996, 24)
        assertTrue(low.size >= 20)
        assertEquals(low.size, mid.size)
        for (i in low.indices) {
            assertTrue(low[i].second < mid[i].second)
            assertTrue(mid[i].second < high[i].second)
        }
        assertEquals(R.string.chart_line_0_4, centileLineLabelRes(0.004))
        assertEquals(R.string.chart_line_99_6, centileLineLabelRes(0.996))
        assertEquals(R.string.chart_line_50, centileLineLabelRes(0.5))
    }

    @Test
    fun pretermChildrenUseCorrectedAgeAndEarlyPointsStayInTable() {
        val preterm = TestFixtures.child(
            sex = Sex.FEMALE,
            dob = "2025-01-01",
            dueDate = "2025-03-01",
            gestationWeeks = 31,
            regionId = "uk-eng",
        )
        val sixMonths = TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2025, 7, 1), 6_500L)
        val geometry = ChartResolver.geometry(
            pack = uk,
            tables = tables,
            child = preterm,
            measurements = listOf(sixMonths),
            group = ChartMeasure.WEIGHT,
            imperial = false,
            today = LocalDate.of(2025, 8, 1),
        )!!
        assertTrue(geometry.correctedAgeUsed)
        assertEquals(1, geometry.points.size)
        val actualDays = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 7, 1)).toDouble()
        assertEquals(actualDays - 59.0, geometry.points[0].x, 1.0)

        val veryPreterm = TestFixtures.child(
            sex = Sex.FEMALE,
            dob = "2025-01-01",
            dueDate = "2025-04-20",
            gestationWeeks = 26,
            regionId = "uk-eng",
        )
        val early = TestFixtures.measurement("w0", MeasurementType.WEIGHT, LocalDate.of(2025, 1, 20), 1_000L)
        val earlyGeometry = ChartResolver.geometry(
            pack = uk,
            tables = tables,
            child = veryPreterm,
            measurements = listOf(early),
            group = ChartMeasure.WEIGHT,
            imperial = false,
            today = LocalDate.of(2025, 2, 1),
        )!!
        assertEquals(0, earlyGeometry.points.size)
        assertEquals(1, earlyGeometry.notPlotted)
        assertTrue(earlyGeometry.pretermNotPlotted)
    }

    @Test
    fun unknownSexHasNoCharts() {
        val child = TestFixtures.child(sex = Sex.UNKNOWN)
        assertTrue(ChartResolver.availableMeasures(uk, tables, child.sex).isEmpty())
        assertNull(
            ChartResolver.geometry(
                uk, tables, child,
                listOf(TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2025, 6, 1), 7_000L)),
                ChartMeasure.WEIGHT, false, LocalDate.of(2025, 7, 1),
            ),
        )
    }
}
