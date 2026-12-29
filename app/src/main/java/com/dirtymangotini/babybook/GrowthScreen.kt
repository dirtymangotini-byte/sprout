package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SectionTitle
import com.dirtymangotini.babybook.core.packs.resolve
import java.time.ZoneId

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
    val currentPack = pack
    var pendingDelete by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ActiveChildBar(viewModel)
        ScreenTitle(stringResource(R.string.tab_growth))

        if (currentPack == null) {
            InfoBanner(stringResource(R.string.growth_region_needed))
        } else {
            val banner = currentPack.growth.banner.resolve(langTag)
            if (banner.isNotBlank()) {
                InfoBanner(banner)
            }
            val notice = currentPack.growth.notice.resolve(langTag)
            if (notice.isNotBlank()) {
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Button(
            onClick = onAddMeasurement,
            modifier = Modifier.heightIn(min = MinTouchTarget + 8.dp),
        ) { Text(stringResource(R.string.growth_add)) }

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

        SectionTitle(stringResource(R.string.growth_chart_title))
        InfoBanner(stringResource(R.string.growth_chart_next))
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
                viewModel.deleteMeasurement(id)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
