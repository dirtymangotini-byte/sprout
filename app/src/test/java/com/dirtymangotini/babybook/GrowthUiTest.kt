package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.dirtymangotini.babybook.core.data.ChildEntity
import com.dirtymangotini.babybook.core.data.MeasurementEntity
import com.dirtymangotini.babybook.core.model.AgeRules
import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.model.Sex
import com.dirtymangotini.babybook.core.packs.RegionPack
import com.dirtymangotini.babybook.core.design.BabyBookTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h1600dp-xhdpi")
class GrowthUiTest {
    @get:Rule
    val rule = createComposeRule()

    private val tables = TestFixtures.tables()
    private val uk = TestFixtures.pack("uk-eng")
    private val usa = TestFixtures.pack("usa")
    private val locale = Locale.UK

    private fun setGrowth(
        pack: RegionPack?,
        child: ChildEntity,
        measurements: List<MeasurementEntity>,
        imperial: Boolean = false,
    ) {
        rule.setContent {
            BabyBookTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    GrowthContent(
                        child = child,
                        pack = pack,
                        measurements = measurements,
                        tables = tables,
                        imperial = imperial,
                        locale = locale,
                        langTag = locale.toLanguageTag(),
                        onAddMeasurement = {},
                        onDeleteMeasurement = {},
                    )
                }
            }
        }
    }

    @Test
    fun ukChartShowsWhoBannerCentileLabelsAndTableStats() {
        val child = TestFixtures.child(sex = Sex.FEMALE, dob = "2025-01-01", regionId = "uk-eng")
        val measurements = listOf(
            TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2025, 7, 1), 7_300L),
            TestFixtures.measurement("w2", MeasurementType.WEIGHT, LocalDate.of(2026, 1, 1), 9_600L),
            TestFixtures.measurement("h1", MeasurementType.LENGTH, LocalDate.of(2025, 7, 1), 68_000L),
        )
        setGrowth(uk, child, measurements)

        rule.onAllNodesWithContentDescription("More info")[0].performClick()
        rule.waitForIdle()
        rule.onNodeWithText("This is the WHO standard, not the UK-WHO chart in your red book.").assertExists()
        rule.onAllNodesWithText("Weight for age").onFirst().assertExists()
        rule.onAllNodesWithText("Percentile: ", substring = true).onFirst().assertExists()
        rule.onAllNodesWithText("Z-score: ", substring = true).onFirst().assertExists()
        rule.onNodeWithTag("growth_chart_WEIGHT")
            .assertExists()
            .assertContentDescriptionContains("centile lines", substring = true)
        rule.onAllNodesWithText("Length and height for age").onFirst().assertExists()
    }

    @Test
    fun tappingADotShowsValueDateCentileAndZScore() {
        val child = TestFixtures.child(sex = Sex.FEMALE, dob = "2025-01-01", regionId = "uk-eng")
        val measurement = TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2026, 1, 1), 9_600L)
        setGrowth(uk, child, listOf(measurement))

        val today = LocalDate.now()
        val geometry = ChartResolver.geometry(
            pack = uk,
            tables = tables,
            child = child,
            measurements = listOf(measurement),
            group = ChartMeasure.WEIGHT,
            imperial = false,
            today = today,
        )!!
        val factor = ChartResolver.displayFactor(ChartMeasure.WEIGHT, false)
        val curves = geometry.segments.map { segment ->
            segment.lineFractions.map { fraction ->
                ChartResolver.curveValues(segment, fraction, 72).map { (x, value) -> x to value * factor }
            }
        }
        val values = curves.flatten().flatten().map { it.second }.toMutableList()
        geometry.points.forEach { values += it.displayValue }
        val low = values.min()
        val high = values.max()
        val span = maxOf(high - low, 1.0)
        val pad = span * 0.06
        val yStart = low - pad
        val yEnd = high + pad

        val node = rule.onNodeWithTag("growth_chart_WEIGHT").fetchSemanticsNode()
        val width = node.size.width.toFloat()
        val height = node.size.height.toFloat()
        val density = rule.density.density
        val left = (56.0 * density).toFloat().coerceAtMost(width * 0.28f)
        val right = width - (72.0 * density).toFloat()
        val top = (40.0 * density).toFloat()
        val bottom = height - (36.0 * density).toFloat()
        val point = geometry.points.first()
        val xSpan = geometry.xMax - geometry.xMin
        val px = left + ((point.x - geometry.xMin) / xSpan * (right - left)).toFloat()
        val py = bottom - ((point.displayValue - yStart) / (yEnd - yStart) * (bottom - top)).toFloat()

        rule.onNodeWithTag("growth_chart_WEIGHT").performTouchInput { click(Offset(px, py)) }
        rule.waitForIdle()
        rule.onNodeWithTag("growth_chart_WEIGHT")
            .assertContentDescriptionContains("Selected:", substring = true)
        assertTrue(rule.onAllNodesWithText("9.6 kg").fetchSemanticsNodes().size >= 2)
        rule.onAllNodesWithText("Percentile: ", substring = true).onFirst().assertExists()
        rule.onAllNodesWithText("Z-score: ", substring = true).onFirst().assertExists()
    }

    @Test
    fun usaChartShowsTheSwitchNoteAtTwoYears() {
        val child = TestFixtures.child(sex = Sex.MALE, dob = "2025-01-01", regionId = "usa")
        val measurements = listOf(
            TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2026, 7, 1), 10_000L),
            TestFixtures.measurement("w2", MeasurementType.WEIGHT, LocalDate.of(2028, 1, 15), 14_500L),
        )
        setGrowth(usa, child, measurements)

        rule.onAllNodesWithContentDescription("More info")[0].performClick()
        rule.waitForIdle()
        rule.onAllNodesWithContentDescription("More info")[0].performClick()
        rule.waitForIdle()
        rule.onNodeWithText("The WHO chart stops at 2 years. The CDC chart starts at 2 years. Points are not joined across the change.").assertExists()
        rule.onNodeWithText(
            "Chart source changes at 2 years: WHO 2006 before, CDC 2000 after. Points are not joined across the change.",
        ).assertExists()
        rule.onNodeWithText("Sources: WHO 2006 · CDC 2000").assertExists()
    }

    @Test
    fun pretermChildShowsTheCorrectedAgeNote() {
        val child = TestFixtures.child(
            sex = Sex.FEMALE,
            dob = "2025-01-01",
            dueDate = "2025-03-01",
            gestationWeeks = 31,
            regionId = "uk-eng",
        )
        val measurement = TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.now().minusDays(30), 6_500L)
        setGrowth(uk, child, listOf(measurement))

        rule.onAllNodesWithContentDescription("More info")[0].performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Born early. The chart uses corrected age", substring = true).assertExists()
        val corrected = AgeRules.chartAgeDays(
            LocalDate.parse(child.dateOfBirth),
            LocalDate.parse(child.dueDate),
            child.gestationWeeks,
            ChartResolver.measurementDate(measurement),
            2,
        )
        assertTrue(corrected != null)
        assertTrue(corrected!! < AgeRules.ageDays(LocalDate.parse(child.dateOfBirth), ChartResolver.measurementDate(measurement)))
    }

    @Test
    fun weightTableOmitsStatWhenThereIsNoChartForTheAge() {
        val child = TestFixtures.child(sex = Sex.MALE, dob = "2020-01-01", regionId = "usa")
        val weight = TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2039, 6, 1), 55_000L)
        setGrowth(usa, child, listOf(weight))
        rule.onNodeWithText("Not on a chart for this age").assertExists()
        assertEquals(2, ChartResolver.segments(usa, tables, Sex.MALE, ChartMeasure.WEIGHT).size)
    }
}
