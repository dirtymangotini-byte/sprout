package com.dirtymangotini.babybook

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.design.ChoiceChip
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SectionTitle
import com.dirtymangotini.babybook.core.exchange.CsvField
import com.dirtymangotini.babybook.core.exchange.CsvImport
import com.dirtymangotini.babybook.core.exchange.CsvTarget
import com.dirtymangotini.babybook.core.model.MeasurementType
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CsvScreen(viewModel: MainViewModel, onDone: () -> Unit) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val pack by viewModel.activePack.collectAsStateWithLifecycle()
    val file by viewModel.csvFile.collectAsStateWithLifecycle()
    val summary by viewModel.csvSummary.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val nappyWord = regionWordNappy(pack)
    val active = child ?: return

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.loadCsvFile(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ActiveChildBar(viewModel)
        BackButton(onClick = onDone)
        ScreenTitle(stringResource(R.string.csv_title))
        Text(
            stringResource(R.string.share_csv_import_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val done = summary
        if (done != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.csv_import_done, done.imported, done.skipped),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Button(
                        onClick = { viewModel.undoCsvImport(done.batchId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchTarget),
                    ) { Text(stringResource(R.string.csv_undo)) }
                    TextButton(
                        onClick = { viewModel.clearCsvSummary() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchTarget),
                    ) { Text(stringResource(R.string.csv_close)) }
                }
            }
        } else {
            val loaded = file
            if (loaded == null) {
                Button(
                    onClick = { picker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchTarget),
                ) { Text(stringResource(R.string.csv_choose)) }
            } else {
                Text(
                    text = stringResource(R.string.restore_file_label, loaded.name),
                    style = MaterialTheme.typography.bodyLarge,
                )
                OutlinedButton(
                    onClick = {
                        viewModel.clearCsvFile()
                        picker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchTarget),
                ) { Text(stringResource(R.string.csv_choose)) }

                SectionTitle(stringResource(R.string.csv_target))
                var targetName by rememberSaveable(loaded.name) { mutableStateOf(CsvTarget.FEED.name) }
                val target = CsvTarget.valueOf(targetName)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CsvTarget.entries.forEach { option ->
                        val label = when (option) {
                            CsvTarget.FEED -> stringResource(R.string.csv_target_feed)
                            CsvTarget.NAPPY -> stringResource(R.string.csv_target_nappy, nappyWord)
                            CsvTarget.SLEEP -> stringResource(R.string.csv_target_sleep)
                            CsvTarget.GROWTH -> stringResource(R.string.csv_target_growth)
                            CsvTarget.NOTE -> stringResource(R.string.csv_target_note)
                        }
                        ChoiceChip(label = label, selected = target == option, onClick = { targetName = option.name })
                    }
                }

                var measureTypeName by rememberSaveable(loaded.name) { mutableStateOf(MeasurementType.WEIGHT.name) }
                val measureType = MeasurementType.valueOf(measureTypeName)
                if (target == CsvTarget.GROWTH) {
                    Text(stringResource(R.string.csv_measure_type), style = MaterialTheme.typography.labelLarge)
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
                }

                var sourceApp by rememberSaveable(loaded.name) { mutableStateOf("") }
                OutlinedTextField(
                    value = sourceApp,
                    onValueChange = { sourceApp = it },
                    label = { Text(stringResource(R.string.csv_source_app)) },
                    placeholder = { Text(stringResource(R.string.csv_source_app_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth(),
                )

                SectionTitle(stringResource(R.string.csv_mapping_title))
                var mapping by remember(loaded, targetName) {
                    mutableStateOf(CsvImport.autoMap(loaded.headers, target))
                }
                CsvImport.fieldsFor(target).forEach { field ->
                    ColumnPicker(
                        label = csvFieldLabel(field, nappyWord),
                        headers = loaded.headers,
                        selectedIndex = mapping[field],
                        onSelect = { index -> mapping = mapping + (field to index) },
                    )
                }
                Text(
                    stringResource(R.string.csv_skipped_unmapped),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val errorRes = viewModel.csvMappingError(target, mapping)
                if (errorRes != null) {
                    Text(
                        text = stringResource(errorRes, nappyWord),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                } else {
                    val parse = remember(loaded, target, mapping, measureType) {
                        viewModel.parseCsvRows(target, mapping, measureType)
                    }
                    SectionTitle(stringResource(R.string.csv_preview_title))
                    InfoBanner(stringResource(R.string.csv_preview_rows, parse.drafts.size, parse.skipped))
                    parse.drafts.take(5).forEach { draft ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = formatEpochDateTime(draft.occurredAt, locale, ZoneId.systemDefault()),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = draftSummary(draft, target, context, locale, nappyWord),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                    if (parse.drafts.size > 5) {
                        Text(
                            stringResource(R.string.csv_preview_more),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = { viewModel.importCsv(target, mapping, measureType, sourceApp) },
                        enabled = parse.drafts.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouchTarget + 8.dp),
                    ) { Text(stringResource(R.string.csv_import_button)) }
                }
            }
        }

        Text(
            text = stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnPicker(
    label: String,
    headers: List<String>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val ignore = stringResource(R.string.csv_ignore)
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedIndex?.let { headers.getOrNull(it) } ?: ignore,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(ignore) },
                onClick = {
                    onSelect(null)
                    expanded = false
                },
            )
            headers.forEachIndexed { index, header ->
                DropdownMenuItem(
                    text = { Text(header.ifBlank { "#${index + 1}" }) },
                    onClick = {
                        onSelect(index)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun csvFieldLabel(field: CsvField, nappyWord: String): String {
    val raw = when (field) {
        CsvField.OCCURRED_AT -> stringResource(R.string.csv_field_date)
        CsvField.ENDED_AT -> stringResource(R.string.csv_field_end)
        CsvField.DURATION_MINUTES -> stringResource(R.string.csv_field_duration)
        CsvField.AMOUNT_ML -> stringResource(R.string.csv_field_amount)
        CsvField.NAPPY_KIND -> stringResource(R.string.csv_field_nappy, nappyWord)
        CsvField.MEASURE_VALUE -> stringResource(R.string.csv_field_value)
        CsvField.MEASURE_UNIT -> stringResource(R.string.csv_field_unit)
        CsvField.NOTE -> stringResource(R.string.csv_field_note)
    }
    return stringResource(R.string.csv_map_field, raw)
}

private fun draftSummary(
    draft: CsvDraft,
    target: CsvTarget,
    context: android.content.Context,
    locale: java.util.Locale,
    nappyWord: String,
): String {
    val note = draft.note.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
    return when (target) {
        CsvTarget.FEED -> {
            val amount = draft.amountMl?.let {
                context.getString(R.string.amount_ml_value, formatNumber(it, locale, 0))
            } ?: context.getString(R.string.log_breast_feed)
            amount + note
        }
        CsvTarget.NAPPY -> {
            val kind = when (draft.nappyKind) {
                CsvNappyKind.WET -> context.getString(R.string.nappy_wet)
                CsvNappyKind.DIRTY -> context.getString(R.string.nappy_dirty)
                CsvNappyKind.BOTH -> context.getString(R.string.nappy_both)
                null -> context.getString(R.string.not_set)
            }
            "$kind $nappyWord$note"
        }
        CsvTarget.SLEEP -> {
            val end = draft.endedAt?.let { formatEpochDateTime(it, locale, ZoneId.systemDefault()) }
            if (end == null) "" else context.getString(R.string.next_review_window, formatEpochTime(draft.occurredAt, locale), end) + note
        }
        CsvTarget.GROWTH -> {
            "${measureLabel(context, draft.measurementType ?: MeasurementType.WEIGHT)} ${draft.inputValue} ${draft.inputUnit}$note"
        }
        CsvTarget.NOTE -> draft.note
    }
}
