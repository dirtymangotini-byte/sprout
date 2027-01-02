package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SectionPanel
import com.dirtymangotini.babybook.core.design.SproutCard
import com.dirtymangotini.babybook.core.sync.SyncErrorReason
import java.time.ZoneId

@Composable
fun SyncScreen(
    viewModel: MainViewModel,
    onDone: () -> Unit,
    onOpenBackup: () -> Unit,
    initialMode: SyncMode = SyncMode.CHOOSE,
    allowHost: Boolean = true,
) {
    val app = LocalContext.current.applicationContext as BabyBookApp
    val controller = remember(app) {
        SyncController(app.container.database, app.container.settings, app.container.repository)
    }
    val state by controller.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        controller.refresh()
        if (initialMode == SyncMode.JOIN) controller.showMode(SyncMode.JOIN)
    }
    DisposableEffect(Unit) {
        onDispose { controller.dispose() }
    }

    SyncContent(
        state = state,
        allowHost = allowHost,
        onLocalNameChange = controller::setLocalName,
        onShowHost = controller::startHost,
        onJoin = controller::startJoin,
        onChooseMode = controller::showMode,
        onCancel = controller::cancel,
        onRetry = controller::retry,
        onOpenBackup = onOpenBackup,
        onDone = onDone,
        onBack = onDone,
        header = { ActiveChildBar(viewModel) },
    )
}

@Composable
fun SyncContent(
    state: SyncUiState,
    allowHost: Boolean,
    onLocalNameChange: (String) -> Unit,
    onShowHost: () -> Unit,
    onJoin: (String) -> Unit,
    onChooseMode: (SyncMode) -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onOpenBackup: () -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit,
    header: @Composable () -> Unit = {},
) {
    val locale = LocalConfiguration.current.locales[0]
    var joinCode by rememberSaveable { mutableStateOf("") }
    val active = state.phase == SyncPhase.STARTING ||
        state.phase == SyncPhase.WAITING ||
        state.phase == SyncPhase.CONNECTING ||
        state.phase == SyncPhase.MERGING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenBackBar(onBack = onBack) { header() }
        ScreenTitle(stringResource(R.string.sync_title))
        InfoBanner(stringResource(R.string.sync_local_only))

        SectionPanel(
            title = stringResource(R.string.sync_merge_rule_title),
            icon = Icons.Filled.Info,
            tone = 1,
        ) {
            Text(
                text = stringResource(R.string.sync_merge_rule),
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        if (state.lastSyncAt > 0L && state.lastPeerName.isNotBlank()) {
            Text(
                text = stringResource(
                    R.string.sync_last_paired,
                    state.lastPeerName,
                    formatEpochDateTime(state.lastSyncAt, locale, ZoneId.systemDefault()),
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        when {
            active -> ActivePanel(state = state, onCancel = onCancel)
            state.phase == SyncPhase.DONE -> DonePanel(
                state = state,
                onDone = onDone,
                onPairAnother = { onChooseMode(SyncMode.CHOOSE) },
            )
            state.phase == SyncPhase.ERROR -> ErrorPanel(
                reason = state.error,
                onRetry = onRetry,
                onOpenBackup = onOpenBackup,
                onChooseAnother = { onChooseMode(SyncMode.CHOOSE) },
            )
            else -> StartPanels(
                state = state,
                allowHost = allowHost,
                joinCode = joinCode,
                onJoinCodeChange = { input -> joinCode = input.filter { it.isDigit() }.take(6) },
                onLocalNameChange = onLocalNameChange,
                onShowHost = onShowHost,
                onJoin = { onJoin(joinCode) },
                onChooseMode = onChooseMode,
            )
        }
    }
}

@Composable
private fun StartPanels(
    state: SyncUiState,
    allowHost: Boolean,
    joinCode: String,
    onJoinCodeChange: (String) -> Unit,
    onLocalNameChange: (String) -> Unit,
    onShowHost: () -> Unit,
    onJoin: () -> Unit,
    onChooseMode: (SyncMode) -> Unit,
) {
    val showHost = allowHost && state.mode != SyncMode.JOIN
    val showJoin = state.mode != SyncMode.HOST

    SproutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.localName,
                onValueChange = onLocalNameChange,
                label = { Text(stringResource(R.string.carer_name)) },
                placeholder = { Text(stringResource(R.string.carer_name_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showHost) {
        SectionPanel(
            title = stringResource(R.string.sync_show_title),
            icon = Icons.Filled.Share,
            tone = 0,
        ) {
            Text(stringResource(R.string.sync_show_hint), style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = onShowHost,
                enabled = state.localName.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget),
            ) { Text(stringResource(R.string.sync_show_button)) }
        }
    }

    if (showJoin) {
        SectionPanel(
            title = stringResource(R.string.sync_enter_title),
            icon = Icons.Filled.Sync,
            tone = 2,
        ) {
            Text(stringResource(R.string.sync_enter_hint), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = joinCode,
                onValueChange = onJoinCodeChange,
                label = { Text(stringResource(R.string.sync_code_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onJoin,
                enabled = state.localName.isNotBlank() && joinCode.length == 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget),
            ) { Text(stringResource(R.string.sync_join_button)) }
        }
    }

    if (state.mode != SyncMode.CHOOSE) {
        TextButton(
            onClick = { onChooseMode(SyncMode.CHOOSE) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.sync_choose_another)) }
    }
}

@Composable
private fun ActivePanel(state: SyncUiState, onCancel: () -> Unit) {
    val isHost = state.mode == SyncMode.HOST
    val status = when {
        isHost && state.phase == SyncPhase.MERGING && state.peerName.isNotBlank() ->
            stringResource(R.string.sync_merging_with, state.peerName)
        isHost && state.phase == SyncPhase.MERGING -> stringResource(R.string.sync_merging)
        isHost && state.phase == SyncPhase.WAITING -> stringResource(R.string.sync_waiting_other_phone)
        isHost -> stringResource(R.string.sync_starting)
        state.phase == SyncPhase.MERGING && state.peerName.isNotBlank() ->
            stringResource(R.string.sync_merging_with, state.peerName)
        state.phase == SyncPhase.MERGING -> stringResource(R.string.sync_merging)
        state.phase == SyncPhase.CONNECTING -> stringResource(R.string.sync_searching)
        else -> stringResource(R.string.sync_starting)
    }
    SectionPanel(
        title = stringResource(if (isHost) R.string.sync_show_title else R.string.sync_enter_title),
        icon = if (isHost) Icons.Filled.Share else Icons.Filled.Sync,
        tone = 0,
    ) {
        if (isHost && state.code.isNotBlank()) {
            Text(
                text = state.code,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(
            text = status,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (isHost && state.code.isNotBlank()) {
            Text(
                text = stringResource(R.string.sync_host_instruction),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.sync_cancel_pairing)) }
    }
}

@Composable
private fun DonePanel(state: SyncUiState, onDone: () -> Unit, onPairAnother: () -> Unit) {
    SectionPanel(
        title = stringResource(R.string.sync_done_title),
        icon = Icons.Filled.CheckCircle,
        tone = 0,
    ) {
        Text(
            text = stringResource(
                R.string.sync_result_summary,
                state.peerName,
                state.addedEntries,
                state.updatedEntries,
            ),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (state.conflicts > 0) {
            Text(
                text = stringResource(R.string.sync_result_conflicts, state.conflicts),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            text = stringResource(R.string.sync_result_nothing_lost),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.sync_done_button)) }
        OutlinedButton(
            onClick = onPairAnother,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.sync_pair_another)) }
    }
}

@Composable
private fun ErrorPanel(
    reason: SyncErrorReason?,
    onRetry: () -> Unit,
    onOpenBackup: () -> Unit,
    onChooseAnother: () -> Unit,
) {
    SproutCard(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        borderColor = MaterialTheme.colorScheme.error,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.sync_error_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
            Text(
                text = errorMessage(reason),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.sync_fallback_hint),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget),
            ) { Text(stringResource(R.string.action_retry)) }
            OutlinedButton(
                onClick = onOpenBackup,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget),
            ) { Text(stringResource(R.string.sync_backup_fallback)) }
            TextButton(
                onClick = onChooseAnother,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget),
            ) { Text(stringResource(R.string.sync_choose_another)) }
        }
    }
}

@Composable
private fun errorMessage(reason: SyncErrorReason?): String = when (reason) {
    SyncErrorReason.NO_WIFI -> stringResource(R.string.sync_error_no_wifi)
    SyncErrorReason.DISCOVERY_TIMEOUT -> stringResource(R.string.sync_error_discovery_timeout)
    SyncErrorReason.CODE_MISMATCH -> stringResource(R.string.sync_error_code_mismatch)
    SyncErrorReason.CONNECTION_LOST -> stringResource(R.string.sync_error_connection_lost)
    SyncErrorReason.TOO_MANY_ATTEMPTS -> stringResource(R.string.sync_error_too_many_attempts)
    SyncErrorReason.PORT_IN_USE -> stringResource(R.string.sync_error_port_in_use)
    SyncErrorReason.BAD_DATA -> stringResource(R.string.sync_error_bad_data)
    SyncErrorReason.CANCELLED, SyncErrorReason.FAILED, null -> stringResource(R.string.sync_error_generic)
}
