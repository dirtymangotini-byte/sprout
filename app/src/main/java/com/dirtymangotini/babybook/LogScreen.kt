package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.design.ChoiceChip
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SectionTitle
import com.dirtymangotini.babybook.core.design.SettingSwitchRow
import com.dirtymangotini.babybook.core.model.LogType
import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.model.NoteType
import com.dirtymangotini.babybook.core.model.Units
import java.math.BigDecimal
import java.time.ZoneId
import java.util.Locale

enum class LogPreset { GENERAL, BREAST_FEED, BOTTLE_FEED, SLEEP, GROWTH, NOTE }

private enum class LogKind { BREAST_FEED, BOTTLE_FEED, NAPPY, SLEEP, GROWTH, MEDICINE, NOTE }

private fun LogPreset.toKind(): LogKind = when (this) {
    LogPreset.BREAST_FEED -> LogKind.BREAST_FEED
    LogPreset.BOTTLE_FEED -> LogKind.BOTTLE_FEED
    LogPreset.SLEEP -> LogKind.SLEEP
    LogPreset.GROWTH -> LogKind.GROWTH
    LogPreset.NOTE -> LogKind.NOTE
    LogPreset.GENERAL -> LogKind.BREAST_FEED
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogScreen(
    viewModel: MainViewModel,
    preset: LogPreset,
    onDone: () -> Unit,
) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val children by viewModel.children.collectAsStateWithLifecycle()
    val pack by viewModel.activePack.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val imperial by viewModel.useImperial.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val nappyWord = regionWordNappy(pack)
    if (child == null) return
    val active = child!!

    val initialNow = remember { System.currentTimeMillis() }
    var kindName by rememberSaveable(preset.name) { mutableStateOf(preset.toKind().name) }
    val kind = LogKind.valueOf(kindName)
    var epochMillis by rememberSaveable(preset.name) { mutableStateOf(initialNow) }
    var endMillis by rememberSaveable(preset.name) { mutableStateOf(initialNow + 30 * 60 * 1000L) }
    var side by rememberSaveable { mutableStateOf("LEFT") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var nappyKindName by rememberSaveable { mutableStateOf(CsvNappyKind.WET.name) }
    var measureTypeName by rememberSaveable { mutableStateOf(MeasurementType.WEIGHT.name) }
    var valueText by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf("") }
    var detailsText by rememberSaveable { mutableStateOf("") }
    var noteTypeName by rememberSaveable { mutableStateOf(NoteType.GENERAL.name) }
    var includeExport by rememberSaveable { mutableStateOf(true) }
    var pinned by rememberSaveable { mutableStateOf(false) }
    var errorRes by rememberSaveable { mutableStateOf<Int?>(null) }
    var showSwitcher by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }

    val measureType = MeasurementType.valueOf(measureTypeName)
    LaunchedEffect(kind, measureType, imperial) {
        if (kind == LogKind.GROWTH) unit = Units.unitFor(measureType, imperial)
    }

    fun save() {
        errorRes = null
        when (kind) {
            LogKind.BREAST_FEED -> viewModel.saveLog(
                type = LogType.BREAST_FEED,
                startedAt = epochMillis,
                endedAt = null,
                amountMl = null,
                side = side.lowercase(Locale.ROOT),
                text = detailsText,
                onDone = onDone,
            )
            LogKind.BOTTLE_FEED -> {
                val amount = amountText.trim().toIntOrNull()
                if (amount == null || amount < 0) {
                    errorRes = R.string.error_amount
                    return
                }
                viewModel.saveLog(
                    type = LogType.BOTTLE_FEED,
                    startedAt = epochMillis,
                    endedAt = null,
                    amountMl = amount,
                    side = null,
                    text = detailsText,
                    onDone = onDone,
                )
            }
            LogKind.NAPPY -> {
                val type = when (CsvNappyKind.valueOf(nappyKindName)) {
                    CsvNappyKind.WET -> LogType.NAPPY_WET
                    CsvNappyKind.DIRTY -> LogType.NAPPY_DIRTY
                    CsvNappyKind.BOTH -> LogType.NAPPY_BOTH
                }
                viewModel.saveLog(
                    type = type,
                    startedAt = epochMillis,
                    endedAt = null,
                    amountMl = null,
                    side = null,
                    text = detailsText,
                    onDone = onDone,
                )
            }
            LogKind.SLEEP -> {
                if (endMillis <= epochMillis) {
                    errorRes = R.string.error_end_after_start
                    return
                }
                viewModel.saveLog(
                    type = LogType.SLEEP,
                    startedAt = epochMillis,
                    endedAt = endMillis,
                    amountMl = null,
                    side = null,
                    text = detailsText,
                    onDone = onDone,
                )
            }
            LogKind.GROWTH -> {
                val value = valueText.trim().replace(',', '.').toBigDecimalOrNull()
                val milli = value?.let { Units.toMetricMilli(measureType, it, unit) }
                if (value == null || milli == null) {
                    errorRes = R.string.error_value_required
                    return
                }
                viewModel.saveMeasurement(
                    type = measureType,
                    valueMilli = milli,
                    inputValue = value.toPlainString(),
                    inputUnit = unit,
                    measuredAt = epochMillis,
                    onDone = onDone,
                )
            }
            LogKind.MEDICINE -> {
                if (detailsText.isBlank()) {
                    errorRes = R.string.error_medicine_required
                    return
                }
                viewModel.saveLog(
                    type = LogType.MEDICINE,
                    startedAt = epochMillis,
                    endedAt = null,
                    amountMl = null,
                    side = null,
                    text = detailsText,
                    onDone = onDone,
                )
            }
            LogKind.NOTE -> {
                if (detailsText.isBlank()) {
                    errorRes = R.string.error_note_required
                    return
                }
                viewModel.saveNote(
                    type = NoteType.valueOf(noteTypeName),
                    body = detailsText,
                    includeInExport = includeExport,
                    pinned = pinned,
                    onDone = onDone,
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ActiveChildHeader(child = active, onSwitch = { showSwitcher = true })
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(onClick = onDone)
            Spacer(Modifier.width(12.dp))
            ScreenTitle(stringResource(R.string.log_title), modifier = Modifier.weight(1f))
        }

        SectionTitle(stringResource(R.string.log_what))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LogKind.entries.forEach { option ->
                val label = when (option) {
                    LogKind.BREAST_FEED -> stringResource(R.string.log_breast_feed)
                    LogKind.BOTTLE_FEED -> stringResource(R.string.log_bottle_feed)
                    LogKind.NAPPY -> nappyWord
                    LogKind.SLEEP -> stringResource(R.string.log_sleep)
                    LogKind.GROWTH -> stringResource(R.string.log_growth)
                    LogKind.MEDICINE -> stringResource(R.string.log_medicine)
                    LogKind.NOTE -> stringResource(R.string.log_note)
                }
                ChoiceChip(
                    label = label,
                    selected = kind == option,
                    onClick = {
                        kindName = option.name
                        errorRes = null
                    },
                )
            }
        }

        when (kind) {
            LogKind.BREAST_FEED -> {
                Text(stringResource(R.string.log_when), style = MaterialTheme.typography.labelLarge)
                DateTimeFields(epochMillis = epochMillis, onEpochChange = { epochMillis = it })
                Text(stringResource(R.string.log_side), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("LEFT" to R.string.side_left, "RIGHT" to R.string.side_right, "BOTH" to R.string.side_both).forEach { (value, label) ->
                        ChoiceChip(label = stringResource(label), selected = side == value, onClick = { side = value })
                    }
                }
                OutlinedTextField(
                    value = detailsText,
                    onValueChange = { detailsText = it },
                    label = { Text(stringResource(R.string.log_notes_optional)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LogKind.BOTTLE_FEED -> {
                Text(stringResource(R.string.log_when), style = MaterialTheme.typography.labelLarge)
                DateTimeFields(epochMillis = epochMillis, onEpochChange = { epochMillis = it })
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.log_amount_ml)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = detailsText,
                    onValueChange = { detailsText = it },
                    label = { Text(stringResource(R.string.log_notes_optional)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LogKind.NAPPY -> {
                Text(stringResource(R.string.log_when), style = MaterialTheme.typography.labelLarge)
                DateTimeFields(epochMillis = epochMillis, onEpochChange = { epochMillis = it })
                Text(stringResource(R.string.log_nappy_kind, nappyWord), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        CsvNappyKind.WET to R.string.nappy_wet,
                        CsvNappyKind.DIRTY to R.string.nappy_dirty,
                        CsvNappyKind.BOTH to R.string.nappy_both,
                    ).forEach { (value, label) ->
                        ChoiceChip(
                            label = stringResource(label),
                            selected = nappyKindName == value.name,
                            onClick = { nappyKindName = value.name },
                        )
                    }
                }
                OutlinedTextField(
                    value = detailsText,
                    onValueChange = { detailsText = it },
                    label = { Text(stringResource(R.string.log_notes_optional)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LogKind.SLEEP -> {
                Text(stringResource(R.string.log_start), style = MaterialTheme.typography.labelLarge)
                DateTimeFields(epochMillis = epochMillis, onEpochChange = { epochMillis = it })
                Text(stringResource(R.string.log_end), style = MaterialTheme.typography.labelLarge)
                DateTimeFields(epochMillis = endMillis, onEpochChange = { endMillis = it })
                OutlinedTextField(
                    value = detailsText,
                    onValueChange = { detailsText = it },
                    label = { Text(stringResource(R.string.log_notes_optional)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LogKind.GROWTH -> {
                Text(stringResource(R.string.log_when), style = MaterialTheme.typography.labelLarge)
                DateTimeFields(epochMillis = epochMillis, onEpochChange = { epochMillis = it })
                Text(stringResource(R.string.log_measure_type), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        MeasurementType.WEIGHT to R.string.measure_weight,
                        MeasurementType.LENGTH to R.string.measure_length,
                        MeasurementType.HEIGHT to R.string.measure_height,
                        MeasurementType.HEAD to R.string.measure_head,
                    ).forEach { (value, label) ->
                        ChoiceChip(
                            label = stringResource(label),
                            selected = measureType == value,
                            onClick = { measureTypeName = value.name },
                        )
                    }
                }
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { input ->
                        valueText = input.filter { it.isDigit() || it == '.' || it == ',' }.take(8)
                    },
                    label = { Text(stringResource(R.string.log_value)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.log_unit), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Units.unitsFor(measureType).forEach { option ->
                        ChoiceChip(label = option, selected = unit == option, onClick = { unit = option })
                    }
                }
                OutlinedTextField(
                    value = detailsText,
                    onValueChange = { detailsText = it },
                    label = { Text(stringResource(R.string.log_notes_optional)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LogKind.MEDICINE -> {
                Text(stringResource(R.string.log_when), style = MaterialTheme.typography.labelLarge)
                DateTimeFields(epochMillis = epochMillis, onEpochChange = { epochMillis = it })
                OutlinedTextField(
                    value = detailsText,
                    onValueChange = { detailsText = it },
                    label = { Text(stringResource(R.string.log_medicine_details)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LogKind.NOTE -> {
                Text(stringResource(R.string.log_note_type), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        NoteType.HEALTH_VISITOR to R.string.note_health_visitor,
                        NoteType.GP to R.string.note_gp,
                        NoteType.PEDIATRICIAN to R.string.note_pediatrician,
                        NoteType.GENERAL to R.string.note_general,
                    ).forEach { (value, label) ->
                        ChoiceChip(
                            label = stringResource(label),
                            selected = noteTypeName == value.name,
                            onClick = { noteTypeName = value.name },
                        )
                    }
                }
                OutlinedTextField(
                    value = detailsText,
                    onValueChange = { detailsText = it },
                    label = { Text(stringResource(R.string.log_body)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                SettingSwitchRow(
                    title = stringResource(R.string.log_include_export),
                    summary = null,
                    checked = includeExport,
                    onCheckedChange = { includeExport = it },
                )
                SettingSwitchRow(
                    title = stringResource(R.string.log_pinned),
                    summary = null,
                    checked = pinned,
                    onCheckedChange = { pinned = it },
                )
            }
        }

        errorRes?.let { error ->
            Text(
                text = stringResource(error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }

        Button(
            onClick = { save() },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget + 8.dp),
        ) {
            Text(stringResource(R.string.log_save))
        }

        SectionTitle(stringResource(R.string.log_recent))
        if (logs.isEmpty()) {
            EmptyState(stringResource(R.string.no_entries))
        } else {
            logs.take(20).forEach { log ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = logTypeLabel(context, log.type, nappyWord),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            if (log.amountMl != null) {
                                Text(
                                    text = stringResource(R.string.amount_ml_value, formatNumber(log.amountMl ?: 0, locale, 0)),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            if (log.logDetails.isNotBlank()) {
                                Text(log.logDetails, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = formatEpochDateTime(log.startedAt, locale, ZoneId.systemDefault()),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { pendingDelete = log.id }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.delete_entry),
                            )
                        }
                    }
                }
            }
        }
        Text(
            text = stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    pendingDelete?.let { id ->
        ConfirmDialog(
            title = stringResource(R.string.log_delete_title),
            body = stringResource(R.string.log_delete_body),
            confirmLabel = stringResource(R.string.delete_entry),
            onConfirm = {
                pendingDelete = null
                viewModel.deleteLog(id)
            },
            onDismiss = { pendingDelete = null },
        )
    }

    if (showSwitcher) {
        ChildSwitcherSheet(
            children = children,
            activeId = active.id,
            onSelect = { id ->
                showSwitcher = false
                viewModel.setActiveChild(id)
                onDone()
            },
            onAdd = {},
            onDismiss = { showSwitcher = false },
            showAdd = false,
        )
    }
}
