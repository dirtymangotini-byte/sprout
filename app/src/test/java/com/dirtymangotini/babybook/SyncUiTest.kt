package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.dirtymangotini.babybook.core.design.BabyBookTheme
import com.dirtymangotini.babybook.core.sync.SyncErrorReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h1600dp-xhdpi")
class SyncUiTest {
    @get:Rule
    val rule = createComposeRule()

    private var joinedCode: String? = null
    private var backupRequested = false
    private var retryRequested = false

    private fun setContent(state: SyncUiState, allowHost: Boolean = true, editableState: Boolean = false) {
        rule.setContent {
            BabyBookTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (editableState) {
                        var current by remember { mutableStateOf(state) }
                        SyncContent(
                            state = current,
                            allowHost = allowHost,
                            onLocalNameChange = { current = current.copy(localName = it) },
                            onShowHost = {},
                            onJoin = { joinedCode = it },
                            onChooseMode = {},
                            onCancel = {},
                            onRetry = { retryRequested = true },
                            onOpenBackup = { backupRequested = true },
                            onDone = {},
                            onBack = {},
                        )
                    } else {
                        SyncContent(
                            state = state,
                            allowHost = allowHost,
                            onLocalNameChange = {},
                            onShowHost = {},
                            onJoin = { joinedCode = it },
                            onChooseMode = {},
                            onCancel = {},
                            onRetry = { retryRequested = true },
                            onOpenBackup = { backupRequested = true },
                            onDone = {},
                            onBack = {},
                        )
                    }
                }
            }
        }
    }

    @Test
    fun chooseScreenShowsMergeRuleAndBothWaysToPair() {
        setContent(SyncUiState(), editableState = true)
        rule.onNodeWithText("Merge rule").assertExists()
        rule.onNodeWithText("Nothing is overwritten or deleted.", substring = true).assertExists()
        rule.onNodeWithText("Share this phone").assertExists()
        rule.onNodeWithText("Show a code").assertExists()
        rule.onNodeWithText("Join a phone").assertExists()
        rule.onNodeWithText("Find and pair").assertExists()
        rule.onNodeWithText("Pairing again never makes duplicate entries.", substring = true).assertExists()
    }

    @Test
    fun joinNeedsNameAndSixDigitCode() {
        setContent(SyncUiState(localName = "Dad"), editableState = true)
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("482913")
        rule.onNodeWithText("Find and pair").performClick()
        assertEquals("482913", joinedCode)
    }

    @Test
    fun hostWaitingShowsTheCodeAndCancel() {
        var cancelled = false
        rule.setContent {
            BabyBookTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SyncContent(
                        state = SyncUiState(
                            mode = SyncMode.HOST,
                            phase = SyncPhase.WAITING,
                            code = "482913",
                            localName = "Mum",
                        ),
                        allowHost = true,
                        onLocalNameChange = {},
                        onShowHost = {},
                        onJoin = {},
                        onChooseMode = {},
                        onCancel = { cancelled = true },
                        onRetry = {},
                        onOpenBackup = {},
                        onDone = {},
                        onBack = {},
                    )
                }
            }
        }
        rule.onNodeWithText("482913").assertExists()
        rule.onNodeWithText("Waiting for the other phone…").assertExists()
        rule.onNodeWithText("Share and backup", substring = true).assertExists()
        rule.onNodeWithText("Cancel pairing").performClick()
        assertTrue(cancelled)
    }

    @Test
    fun doneShowsCountsAndNothingLost() {
        setContent(
            SyncUiState(
                mode = SyncMode.HOST,
                phase = SyncPhase.DONE,
                peerName = "Dad",
                addedEntries = 3,
                updatedEntries = 1,
                conflicts = 1,
            ),
        )
        rule.onNodeWithText("Pairing complete").assertExists()
        rule.onNodeWithText("Paired with Dad. Added 3 entries and updated 1 entries.").assertExists()
        rule.onNodeWithText("1 entries were changed on both phones.", substring = true).assertExists()
        rule.onNodeWithText("No entries were lost or overwritten.", substring = true).assertExists()
    }

    @Test
    fun errorOffersRetryAndBackupFallback() {
        setContent(
            SyncUiState(
                mode = SyncMode.JOIN,
                phase = SyncPhase.ERROR,
                error = SyncErrorReason.CONNECTION_LOST,
            ),
        )
        rule.onNodeWithText("Wi-Fi pairing did not work").assertExists()
        rule.onNodeWithText("The connection stopped mid-merge.", substring = true).assertExists()
        rule.onNodeWithText("use an encrypted backup file instead", substring = true).assertExists()
        rule.onNodeWithText("Try again").performClick()
        assertTrue(retryRequested)
        rule.onNodeWithText("Use a backup file instead").performClick()
        assertTrue(backupRequested)
    }

    @Test
    fun onboardingJoinHidesHostOption() {
        setContent(SyncUiState(mode = SyncMode.JOIN), allowHost = false)
        rule.onNodeWithText("Join a phone").assertExists()
        rule.onNodeWithText("Share this phone").assertDoesNotExist()
    }
}
