package com.dirtymangotini.babybook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChangeCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.SectionPanel
import com.dirtymangotini.babybook.core.design.SproutCard
import com.dirtymangotini.babybook.core.model.LogType
import com.dirtymangotini.babybook.core.packs.ScheduleResolver
import com.dirtymangotini.babybook.core.packs.resolve
import java.time.LocalDate

private data class RecentEntry(val time: Long, val label: String, val detail: String)

private data class QuickAction(val label: String, val icon: ImageVector, val tone: Int, val onClick: () -> Unit)

@Composable
fun TodayScreen(
    viewModel: MainViewModel,
    onAddLog: (LogPreset) -> Unit,
    onAddChild: () -> Unit,
    onEditChild: () -> Unit,
    onOpenRedBook: () -> Unit,
    onOpenGrowth: () -> Unit,
) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val pack by viewModel.activePack.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val imperial by viewModel.useImperial.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val langTag = locale.toLanguageTag()
    val today = remember { LocalDate.now() }
    val nappyWord = regionWordNappy(pack)
    val nappyWordSentence = nappyWordInSentence(nappyWord, locale)
    val largeText = LocalDensity.current.fontScale > 1.3f

    LaunchedEffect(child?.id) {
        viewModel.maybeCheckForUpdate(force = true)
    }

    if (child == null) return
    val active = child!!

    val recent = remember(logs, measurements, notes, nappyWord, imperial, locale) {
        val entries = mutableListOf<RecentEntry>()
        logs.forEach { log ->
            val parts = mutableListOf<String>()
            if (log.amountMl != null) parts += stringResourceSafe(context, R.string.amount_ml_value, formatNumber(log.amountMl ?: 0, locale, 0))
            if (log.logDetails.isNotBlank()) parts += log.logDetails
            entries += RecentEntry(
                time = log.startedAt,
                label = logTypeLabel(context, log.type, nappyWord),
                detail = parts.joinToString(" · "),
            )
        }
        measurements.forEach { item ->
            entries += RecentEntry(
                time = item.measuredAt,
                label = context.getString(R.string.entry_growth, measureLabel(context, item.type), "").trim(),
                detail = measurementValueText(item.type, item.valueMilli, imperial, locale),
            )
        }
        notes.forEach { note ->
            entries += RecentEntry(
                time = note.details.createdAt,
                label = context.getString(R.string.entry_note),
                detail = note.body,
            )
        }
        entries.sortedByDescending { it.time }.take(6)
    }

    val currentPack = pack
    val review = if (currentPack != null) {
        val dob = runCatching { LocalDate.parse(active.dateOfBirth) }.getOrNull()
        val due = active.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (dob == null) null else ScheduleResolver.nextReview(currentPack, dob, due, active.gestationWeeks, today)
    } else {
        null
    }

    val quickActions = listOf(
        QuickAction(stringResource(R.string.quick_breast_feed), Icons.Filled.Favorite, 0) {
            viewModel.quickLog(LogType.BREAST_FEED)
        },
        QuickAction(stringResource(R.string.quick_bottle_feed), Icons.Filled.LocalDrink, 1) {
            viewModel.quickLog(LogType.BOTTLE_FEED)
        },
        QuickAction(stringResource(R.string.quick_wet_nappy, nappyWordSentence), Icons.Filled.WaterDrop, 2) {
            viewModel.quickLog(LogType.NAPPY_WET)
        },
        QuickAction(stringResource(R.string.quick_dirty_nappy, nappyWordSentence), Icons.Filled.ChangeCircle, 0) {
            viewModel.quickLog(LogType.NAPPY_DIRTY)
        },
        QuickAction(stringResource(R.string.log_sleep), Icons.Filled.Bedtime, 1) {
            viewModel.quickLog(LogType.SLEEP)
        },
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 160.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ScreenHeader(title = stringResource(R.string.today_title)) {
                    ActiveChildBar(viewModel, onAdd = onAddChild)
                }
                Text(
                    text = ageText(active, today),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "update") { TodayUpdateBanner(viewModel) }

        item(key = "quick") {
            SectionPanel(
                title = stringResource(R.string.today_quick_title),
                icon = Icons.Filled.AddCircle,
                tone = 0,
            ) {
                if (largeText) {
                    quickActions.forEach { action ->
                        QuickActionTile(action = action, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    quickActions.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { action ->
                                QuickActionTile(action = action, modifier = Modifier.weight(1f))
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (currentPack != null) {
            item(key = "review") {
                SectionPanel(
                    title = stringResource(R.string.next_review),
                    icon = Icons.Filled.Event,
                    tone = 1,
                ) {
                    if (review == null) {
                        Text(stringResource(R.string.no_review), style = MaterialTheme.typography.bodyLarge)
                    } else {
                        Text(
                            text = review.item.title.resolve(langTag).ifBlank { review.item.id },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        val start = formatIsoDate(review.windowStart.toString(), locale)
                        val end = review.windowEnd?.let { formatIsoDate(it.toString(), locale) }
                        Text(
                            text = if (end == null) {
                                stringResource(R.string.next_review_open, start)
                            } else {
                                stringResource(R.string.next_review_window, start, end)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (review.usesCorrectedAge) {
                            Text(
                                text = stringResource(R.string.next_review_corrected),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            item(key = "region") {
                SectionPanel(
                    title = stringResource(R.string.region_not_set),
                    icon = Icons.Filled.Public,
                    tone = 2,
                ) {
                    Text(stringResource(R.string.region_not_set_body), style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = onEditChild,
                        modifier = Modifier.heightIn(min = MinTouchTarget),
                    ) { Text(stringResource(R.string.choose_region)) }
                }
            }
        }

        item(key = "recent") {
            SectionPanel(
                title = stringResource(R.string.recent_entries),
                icon = Icons.Filled.History,
                tone = 2,
            ) {
                if (recent.isEmpty()) {
                    EmptyState(stringResource(R.string.no_entries))
                } else {
                    recent.forEach { entry ->
                        SproutCard(
                            color = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.label, style = MaterialTheme.typography.titleSmall)
                                    if (entry.detail.isNotBlank()) {
                                        Text(entry.detail, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Text(
                                        text = formatEpochDateTime(entry.time, locale, java.time.ZoneId.systemDefault()),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(action: QuickAction, modifier: Modifier = Modifier) {
    val container = when (action.tone % 3) {
        1 -> MaterialTheme.colorScheme.secondaryContainer
        2 -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val onContainer = when (action.tone % 3) {
        1 -> MaterialTheme.colorScheme.onSecondaryContainer
        2 -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    SproutCard(
        modifier = modifier.heightIn(min = 72.dp),
        color = container,
        contentColor = onContainer,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clickable(role = Role.Button, onClick = action.onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                contentColor = onContainer,
            ) {
                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(Modifier.size(10.dp))
            Text(
                text = action.label,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun stringResourceSafe(context: android.content.Context, id: Int, vararg args: Any): String =
    context.getString(id, *args)
