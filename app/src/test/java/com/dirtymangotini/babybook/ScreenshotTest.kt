package com.dirtymangotini.babybook

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.dirtymangotini.babybook.core.data.HealthRecordEntity
import com.dirtymangotini.babybook.core.data.RecordDetails
import com.dirtymangotini.babybook.core.design.BabyBookTheme
import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.model.RecordKind
import com.dirtymangotini.babybook.core.model.Sex
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp-xhdpi")
class ScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tables = TestFixtures.tables()
    private val uk = TestFixtures.pack("uk-eng")
    private val usa = TestFixtures.pack("usa")
    private val locale = Locale.UK

    private fun screenshotDir(): File {
        val candidates = listOf(File("src/test/screenshots"), File("app/src/test/screenshots"))
        return candidates.firstOrNull { it.isDirectory } ?: candidates.first()
    }

    private fun capture(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            val width = rule.activity.resources.displayMetrics.widthPixels
            val height = rule.activity.resources.displayMetrics.heightPixels
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, width, height)
        }
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        var first = bitmap.getPixel(0, 0)
        var varies = false
        for (y in 0 until bitmap.height step 17) {
            for (x in 0 until bitmap.width step 17) {
                if (bitmap.getPixel(x, y) != first) {
                    varies = true
                    break
                }
            }
            if (varies) break
        }
        assertTrue("$name screenshot is a single flat colour", varies)
        val file = File(screenshotDir(), "$name.png")
        val record = System.getProperty("screenshot.record") == "true"
        if (record || !file.exists()) {
            file.parentFile?.mkdirs()
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (!record) error("missing screenshot baseline $file. run with -Pscreenshot.record=true")
            return
        }
        val expected = BitmapFactory.decodeFile(file.absolutePath)
        assertTrue("$name baseline size differs: expected ${expected.width}x${expected.height}, got ${bitmap.width}x${bitmap.height}", expected.width == bitmap.width && expected.height == bitmap.height)
        var changed = 0
        val total = bitmap.width * bitmap.height
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val a = expected.getPixel(x, y)
                val b = bitmap.getPixel(x, y)
                val dr = kotlin.math.abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF))
                val dg = kotlin.math.abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF))
                val db = kotlin.math.abs((a and 0xFF) - (b and 0xFF))
                if (dr > 16 || dg > 16 || db > 16) changed++
            }
        }
        val allowed = (total * 0.003).toInt().coerceAtLeast(8)
        assertTrue("$name differs from baseline: $changed pixels changed (allowed $allowed). rerun with -Pscreenshot.record=true to update the baseline", changed <= allowed)
    }

    private fun setContent(content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            BabyBookTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    content()
                }
            }
        }
    }

    @Test
    fun growthScreenUkWhoChart() {
        val child = TestFixtures.child(sex = Sex.FEMALE, dob = "2025-01-01", regionId = "uk-eng")
        val measurements = listOf(
            TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2025, 3, 1), 5_400L),
            TestFixtures.measurement("w2", MeasurementType.WEIGHT, LocalDate.of(2025, 7, 1), 7_300L),
            TestFixtures.measurement("w3", MeasurementType.WEIGHT, LocalDate.of(2026, 1, 1), 9_600L),
            TestFixtures.measurement("h1", MeasurementType.LENGTH, LocalDate.of(2025, 7, 1), 68_000L),
        )
        setContent {
            GrowthContent(
                child = child,
                pack = uk,
                measurements = measurements,
                tables = tables,
                imperial = false,
                locale = locale,
                langTag = locale.toLanguageTag(),
                onAddMeasurement = {},
                onDeleteMeasurement = {},
            )
        }
        capture("growth_uk_who")
    }

    @Test
    fun growthScreenUsaCdcSwitch() {
        val child = TestFixtures.child(sex = Sex.MALE, dob = "2025-01-01", regionId = "usa")
        val measurements = listOf(
            TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2025, 7, 1), 7_900L),
            TestFixtures.measurement("w2", MeasurementType.WEIGHT, LocalDate.of(2027, 1, 1), 12_200L),
            TestFixtures.measurement("w3", MeasurementType.WEIGHT, LocalDate.of(2028, 1, 15), 14_500L),
        )
        setContent {
            GrowthContent(
                child = child,
                pack = usa,
                measurements = measurements,
                tables = tables,
                imperial = true,
                locale = Locale.US,
                langTag = "en-US",
                onAddMeasurement = {},
                onDeleteMeasurement = {},
            )
        }
        capture("growth_usa_cdc")
    }

    @Test
    fun chartCardWithSelectedPoint() {
        val child = TestFixtures.child(sex = Sex.FEMALE, dob = "2025-01-01", regionId = "uk-eng")
        val measurements = listOf(
            TestFixtures.measurement("w1", MeasurementType.WEIGHT, LocalDate.of(2025, 7, 1), 7_300L),
            TestFixtures.measurement("w2", MeasurementType.WEIGHT, LocalDate.of(2026, 1, 1), 9_600L),
        )
        val geometry = ChartResolver.geometry(uk, tables, child, measurements, ChartMeasure.WEIGHT, false, LocalDate.of(2026, 2, 1))!!
        setContent {
            GrowthChartCard(geometry = geometry, imperial = false, locale = locale)
        }
        rule.onNodeWithTag("growth_chart_WEIGHT").assertExists()
        capture("chart_card_who_weight")
    }

    @Test
    fun immunisationRecordsList() {
        val child = TestFixtures.child(sex = Sex.FEMALE, dob = "2025-01-01", regionId = "uk-eng")
        val records = listOf(
            HealthRecordEntity(
                id = "r1",
                childId = child.id,
                details = RecordDetails(createdAt = 10L, updatedAt = 10L),
                kind = RecordKind.IMMUNISATION,
                itemId = "8-weeks",
                itemTitle = "8 week immunisations",
                done = true,
                occurredDate = "2025-02-26",
                notes = "left thigh",
            ),
            HealthRecordEntity(
                id = "r2",
                childId = child.id,
                details = RecordDetails(createdAt = 20L, updatedAt = 20L),
                kind = RecordKind.IMMUNISATION,
                itemId = "12-weeks",
                itemTitle = "12 week immunisations",
                done = false,
                occurredDate = null,
                reason = "baby was unwell",
            ),
        )
        setContent {
            RecordListContent(
                kind = RecordKind.IMMUNISATION,
                child = child,
                pack = uk,
                records = records,
                langTag = "en-GB",
                locale = locale,
                onSave = {},
                onDelete = {},
                onBack = {},
            )
        }
        capture("records_immunisations")
    }

    @Test
    fun immunisationEmptyStateAndForm() {
        val child = TestFixtures.child(sex = Sex.FEMALE, dob = "2025-01-01", regionId = "uk-eng")
        setContent {
            RecordListContent(
                kind = RecordKind.IMMUNISATION,
                child = child,
                pack = uk,
                records = emptyList(),
                langTag = "en-GB",
                locale = locale,
                onSave = {},
                onDelete = {},
                onBack = {},
            )
        }
        capture("records_immunisations_empty")
    }

    @Test
    fun milestoneForm() {
        val child = TestFixtures.child(sex = Sex.FEMALE, dob = "2025-01-01", regionId = "uk-eng")
        setContent {
            RecordListContent(
                kind = RecordKind.MILESTONE,
                child = child,
                pack = uk,
                records = emptyList(),
                langTag = "en-GB",
                locale = locale,
                onSave = {},
                onDelete = {},
                onBack = {},
            )
        }
        rule.onNodeWithText("Add milestone").performClick()
        capture("records_milestone_form")
    }
}
