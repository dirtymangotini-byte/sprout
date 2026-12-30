package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.charts.LmsTable
import com.dirtymangotini.babybook.core.data.ChildEntity
import com.dirtymangotini.babybook.core.data.MeasurementEntity
import com.dirtymangotini.babybook.core.design.ChoiceChip
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SectionTitle
import com.dirtymangotini.babybook.core.model.AgeRules
import com.dirtymangotini.babybook.core.model.Sex
import com.dirtymangotini.babybook.core.packs.RegionPack
import com.dirtymangotini.babybook.core.packs.resolve
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@Composable
fun GrowthScreen(
    viewModel: MainViewModel,
    onAddMeasurement: () -> Unit,
) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val pack by viewModel.activePack.collectAsStateWithLifecycle()
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val imperial by viewModel.useImperial.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val langTag = locale.toLanguageTag()
    val active = child ?: return
    val tables = remember { ChartDataStore.load(context) }

    GrowthContent(
        child = active,
        pack = pack,
        measurements = measurements,
        tables = tables,
        imperial = imperial,
        locale = locale,
        langTag = langTag,
        onAddMeasurement = onAddMeasurement,
        onDeleteMeasurement = viewModel::deleteMeasurement,
        header = { ActiveChildBar(viewModel) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrowthContent(
    child: ChildEntity,
    pack: RegionPack?,
    measurements: List<MeasurementEntity>,
    tables: Map<String, LmsTable>,
    imperial: Boolean,
    locale: Locale,
    langTag: String,
    onAddMeasurement: () -> Unit,
    onDeleteMeasurement: (String) -> Unit,
    header: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    var selectedMeasureName by rememberSaveable { mutableStateOf<String?>(null) }
    val today = remember { LocalDate.now() }
    val availableMeasures = remember(pack, tables, child.sex) {
        if (pack == null) emptyList() else ChartResolver.availableMeasures(pack, tables, child.sex)
    }
    val selectedMeasure = availableMeasures.firstOrNull { it.name == selectedMeasureName } ?: availableMeasures.firstOrNull()
    val geometry = remember(pack, tables, child, measurements, selectedMeasure, imperial, today) {
        if (pack == null || selectedMeasure == null) null else ChartResolver.geometry(
            pack = pack,
            tables = tables,
            child = child,
            measurements = measurements,
            group = selectedMeasure,
            imperial = imperial,
            today = today,
        )
    }
    val stats = remember(pack, tables, child, measurements) {
        if (pack == null) emptyMap() else measurements.associate { item ->
            item.id to ChartResolver.growthStat(pack, tables, child, item)
        }
    }
    val dob = remember(child.dateOfBirth) { runCatching { LocalDate.parse(child.dateOfBirth) }.getOrNull() }
    val due = child.dueDate?.let { remember(it) { runCatching { LocalDate.parse(it) }.getOrNull() } }
    val preterm = remember(child, dob, due) { dob != null && AgeRules.isPreterm(dob, due, child.gestationWeeks) }
    val correctedWindow = pack?.growth?.correctionWindowYears ?: 2

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 160.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        header()
        ScreenTitle(stringResource(R.string.tab_growth))

        if (pack == null) {
            InfoBanner(stringResource(R.string.growth_region_needed))
        } else {
            val banner = pack.growth.banner.resolve(langTag)
            if (banner.isNotBlank()) {
                InfoBanner(banner)
            }
            val notice = pack.growth.notice.resolve(langTag)
            if (notice.isNotBlank()) {
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (preterm && correctedWindow > 0) {
                Text(
                    text = stringResource(R.string.growth_corrected_note, correctedWindow),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Button(
            onClick = onAddMeasurement,
            modifier = Modifier.heightIn(min = MinTouchTarget + 8.dp),
        ) { Text(stringResource(R.string.growth_add)) }

        SectionTitle(stringResource(R.string.growth_chart_title))
        if (pack == null) {
            EmptyState(stringResource(R.string.growth_region_needed))
        } else if (child.sex == Sex.UNKNOWN) {
            EmptyState(stringResource(R.string.growth_sex_needed))
        } else if (availableMeasures.isEmpty()) {
            EmptyState(stringResource(R.string.growth_no_chart_data))
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                availableMeasures.forEach { group ->
                    ChoiceChip(
                        label = stringResource(group.titleRes),
                        selected = group == selectedMeasure,
                        onClick = { selectedMeasureName = group.name },
                    )
                }
            }
            val chart = geometry
            if (chart != null) {
                GrowthChartCard(
                    geometry = chart,
                    imperial = imperial,
                    locale = locale,
                )
            }
        }

        SectionTitle(stringResource(R.string.growth_table))
        if (measurements.isEmpty()) {
            EmptyState(stringResource(R.string.growth_none))
        } else {
            measurements
                .groupBy { it.type }
                .toList()
                .sortedBy { it.first.ordinal }
                .forEach { (type, list) ->
                    Text(
                        text = measureLabel(context, type),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    list.sortedByDescending { it.measuredAt }.forEach { item ->
                        val stat = stats[item.id]
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = measurementValueText(type, item.valueMilli, imperial, locale),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = formatEpochDate(item.measuredAt, locale, ZoneId.systemDefault()),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    if (stat != null) {
                                        Text(
                                            text = "${stringResource(R.string.growth_centile_label)}: ${formatNumber(stat.centile * 100.0, locale, 0)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        Text(
                                            text = "${stringResource(R.string.growth_z_label)}: ${formatSignedNumber(stat.zScore, locale)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    } else {
                                        Text(
                                            text = stringResource(R.string.growth_no_stat),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    val inputText = listOf(item.inputValue, item.inputUnit).filter { it.isNotBlank() }.joinToString(" ")
                                    if (inputText.isNotBlank()) {
                                        Text(
                                            text = inputText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(onClick = { pendingDelete = item.id }) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.measure_remove),
                                    )
                                }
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
            title = stringResource(R.string.measure_delete_confirm),
            body = stringResource(R.string.measure_delete_body),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                pendingDelete = null
                onDeleteMeasurement(id)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
