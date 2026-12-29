package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.dirtymangotini.babybook.core.data.HealthRecordEntity
import com.dirtymangotini.babybook.core.data.RecordDetails
import com.dirtymangotini.babybook.core.design.BabyBookTheme
import com.dirtymangotini.babybook.core.model.RecordKind
import com.dirtymangotini.babybook.core.model.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
class RecordUiTest {
    @get:Rule
    val rule = createComposeRule()

    private val uk = TestFixtures.pack("uk-eng")
    private val usa = TestFixtures.pack("usa")
    private val child = TestFixtures.child(sex = Sex.FEMALE, dob = "2025-01-01", regionId = "uk-eng")

    private var saved: HealthRecordInput? = null
    private var deleted: String? = null

    private fun setRecords(
        kind: RecordKind,
        pack: com.dirtymangotini.babybook.core.packs.RegionPack? = uk,
        records: List<HealthRecordEntity> = emptyList(),
        childEntity: com.dirtymangotini.babybook.core.data.ChildEntity = child,
    ) {
        saved = null
        deleted = null
        rule.setContent {
            BabyBookTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    RecordListContent(
                        kind = kind,
                        child = childEntity,
                        pack = pack,
                        records = records,
                        langTag = "en-GB",
                        locale = Locale.UK,
                        onSave = { saved = it },
                        onDelete = { deleted = it },
                        onBack = {},
                    )
                }
            }
        }
    }

    private fun record(
        id: String,
        kind: RecordKind = RecordKind.IMMUNISATION,
        itemId: String = "8-weeks",
        title: String = "8 week immunisations",
        done: Boolean = true,
        date: String? = "2025-02-26",
        reason: String = "",
        notes: String = "",
    ) = HealthRecordEntity(
        id = id,
        childId = child.id,
        details = RecordDetails(createdAt = 10L, updatedAt = 10L),
        kind = kind,
        itemId = itemId,
        itemTitle = title,
        done = done,
        occurredDate = date,
        reason = reason,
        notes = notes,
    )

    @Test
    fun emptyStateAndAddGivenImmunisation() {
        setRecords(RecordKind.IMMUNISATION)
        rule.onNodeWithText("no immunisations recorded yet.").assertExists()

        rule.onNodeWithText("add immunisation").performClick()
        rule.onNodeWithText("save record").performClick()

        val result = saved!!
        assertEquals(RecordKind.IMMUNISATION, result.kind)
        assertEquals("8-weeks", result.itemId)
        assertEquals("8 week immunisations", result.itemTitle)
        assertTrue(result.done)
        assertEquals(LocalDate.now().toString(), result.occurredDate)
        assertNull(result.id)
    }

    @Test
    fun notGivenNeedsAReason() {
        setRecords(RecordKind.IMMUNISATION)
        rule.onNodeWithText("add immunisation").performClick()
        rule.onNodeWithText("not given").performClick()
        rule.onNodeWithText("save record").performClick()
        rule.onNodeWithText("enter a reason.").assertExists()
        assertNull(saved)

        rule.onAllNodes(hasSetTextAction())[0].performTextInput("baby was unwell")
        rule.onNodeWithText("save record").performClick()
        val result = saved!!
        assertEquals(false, result.done)
        assertEquals("baby was unwell", result.reason)
        assertNull(result.occurredDate)
    }

    @Test
    fun editRecordKeepsIdAndUpdatesFields() {
        setRecords(RecordKind.IMMUNISATION, records = listOf(record("r1", notes = "left thigh")))
        rule.onNodeWithContentDescription("edit 8 week immunisations").assertExists()
        rule.onNodeWithContentDescription("edit 8 week immunisations").performClick()
        rule.onNodeWithText("edit record").assertExists()
        rule.onNodeWithText("not given").performClick()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("clinic moved the visit")
        rule.onNodeWithText("save record").performClick()
        val result = saved!!
        assertEquals("r1", result.id)
        assertEquals(false, result.done)
        assertEquals("clinic moved the visit", result.reason)
    }

    @Test
    fun deleteRecordCallsUndoableDelete() {
        setRecords(RecordKind.IMMUNISATION, records = listOf(record("r1")))
        rule.onNodeWithContentDescription("delete 8 week immunisations").performClick()
        assertEquals("r1", deleted)
    }

    @Test
    fun screeningAndReviewEmptyStatesAndTitles() {
        setRecords(RecordKind.SCREENING)
        rule.onNodeWithText("screening and checks").assertExists()
        rule.onNodeWithText("no screening or checks recorded yet.").assertExists()
    }

    @Test
    fun reviewEmptyState() {
        setRecords(RecordKind.REVIEW)
        rule.onNodeWithText("reviews").assertExists()
        rule.onNodeWithText("no reviews recorded yet.").assertExists()
    }

    @Test
    fun addScreeningAndReviewRecords() {
        setRecords(RecordKind.SCREENING)
        rule.onNodeWithText("add screening").performClick()
        rule.onNodeWithText("done").assertExists()
        rule.onNodeWithText("not done").assertExists()
        rule.onNodeWithText("save record").performClick()
        assertEquals(RecordKind.SCREENING, saved!!.kind)
        assertTrue(saved!!.done)
        assertTrue(saved!!.itemId.isNotBlank())
    }

    @Test
    fun milestoneTickAndDate() {
        setRecords(RecordKind.MILESTONE, pack = uk)
        rule.onNodeWithText("no milestones recorded yet.").assertExists()
        rule.onNodeWithText("add milestone").performClick()
        rule.onNodeWithText("reached").assertExists()
        rule.onNodeWithText("age reached (date)").assertExists()
        rule.onNodeWithText("save record").performClick()
        val result = saved!!
        assertEquals(RecordKind.MILESTONE, result.kind)
        assertEquals("first-smile", result.itemId)
        assertEquals("first smile", result.itemTitle)
        assertTrue(result.done)
        assertEquals(LocalDate.now().toString(), result.occurredDate)
    }

    @Test
    fun milestoneListShowsAgeReached() {
        setRecords(
            RecordKind.MILESTONE,
            pack = uk,
            records = listOf(
                record(
                    "m1",
                    kind = RecordKind.MILESTONE,
                    itemId = "first-smile",
                    title = "first smile",
                    done = true,
                    date = "2025-04-01",
                ),
            ),
        )
        rule.onNodeWithText("age reached: 3 months").assertExists()
    }

    @Test
    fun usaMilestonesComeFromTheUsaPack() {
        setRecords(RecordKind.MILESTONE, pack = usa)
        rule.onNodeWithText("add milestone").performClick()
        rule.onNodeWithText("first smile").performClick()
        rule.onNodeWithText("save record").performClick()
        assertEquals("first-smile", saved!!.itemId)
        assertEquals("first smile", saved!!.itemTitle)
    }
}
