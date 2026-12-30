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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.data.BirthEntity
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SectionTitle
import com.dirtymangotini.babybook.core.design.SproutCard
import com.dirtymangotini.babybook.core.model.RecordKind
import com.dirtymangotini.babybook.core.packs.PackSource
import com.dirtymangotini.babybook.core.packs.RegionPack
import com.dirtymangotini.babybook.core.packs.resolve
import java.time.ZoneId

private const val SECTION_BIRTH = "birth"
private const val SECTION_GROWTH = "growth"
private const val SECTION_IMMUNISATIONS = "immunisations"
private const val SECTION_SCREENING = "screening"
private const val SECTION_REVIEWS = "reviews"
private const val SECTION_MILESTONES = "milestones"
private const val SECTION_HEALTH = "health"
private const val SECTION_NOTES = "notes"

@Composable
fun RedBookScreen(
    viewModel: MainViewModel,
    onOpenBirth: () -> Unit,
    onOpenAllergy: () -> Unit,
    onOpenGrowth: () -> Unit,
    onAddNote: () -> Unit,
    onEditChild: () -> Unit,
    onOpenRecords: (RecordKind) -> Unit,
) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val pack by viewModel.activePack.collectAsStateWithLifecycle()
    val birth by viewModel.birth.collectAsStateWithLifecycle()
    val allergies by viewModel.allergies.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val langTag = locale.toLanguageTag()
    val imperial by viewModel.useImperial.collectAsStateWithLifecycle()
    var openSection by rememberSaveable { mutableStateOf<String?>(null) }

    val active = child ?: return
    val currentPack = pack
    LaunchedEffect(active.id) { openSection = null }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 160.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ActiveChildBar(viewModel)

        if (openSection == null) {
            ScreenTitle(stringResource(R.string.tab_red_book))
            Text(
                text = stringResource(R.string.redbook_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (currentPack == null) {
                InfoBanner(stringResource(R.string.region_not_set_body))
                Button(
                    onClick = onEditChild,
                    modifier = Modifier.heightIn(min = MinTouchTarget),
                ) { Text(stringResource(R.string.choose_region)) }
            }
            SectionCard(R.string.section_birth, R.string.section_birth_summary, Icons.Filled.ChildCare, 0) { openSection = SECTION_BIRTH }
            SectionCard(R.string.section_growth, R.string.section_growth_summary, Icons.AutoMirrored.Filled.ShowChart, 1) { openSection = SECTION_GROWTH }
            SectionCard(R.string.section_immunisations, R.string.section_immunisations_summary, Icons.Filled.Vaccines, 2) { onOpenRecords(RecordKind.IMMUNISATION) }
            SectionCard(R.string.section_screening, R.string.section_screening_summary, Icons.Filled.HealthAndSafety, 0) { onOpenRecords(RecordKind.SCREENING) }
            SectionCard(R.string.section_reviews, R.string.section_reviews_summary, Icons.Filled.Event, 1) { onOpenRecords(RecordKind.REVIEW) }
            SectionCard(R.string.section_milestones, R.string.section_milestones_summary, Icons.Filled.EmojiEvents, 2) { onOpenRecords(RecordKind.MILESTONE) }
            SectionCard(R.string.section_health, R.string.section_health_summary, Icons.Filled.MedicalServices, 0) { openSection = SECTION_HEALTH }
            SectionCard(R.string.section_notes, R.string.section_notes_summary, Icons.Filled.StickyNote2, 1) { openSection = SECTION_NOTES }
        } else {
            BackButton(onClick = { openSection = null })
            val sectionTitle = when (openSection) {
                SECTION_BIRTH -> R.string.section_birth
                SECTION_GROWTH -> R.string.section_growth
                SECTION_IMMUNISATIONS -> R.string.section_immunisations
                SECTION_SCREENING -> R.string.section_screening
                SECTION_REVIEWS -> R.string.section_reviews
                SECTION_MILESTONES -> R.string.section_milestones
                SECTION_HEALTH -> R.string.section_health
                else -> R.string.section_notes
            }
            ScreenTitle(stringResource(sectionTitle))

            when (openSection) {
                SECTION_BIRTH -> {
                    BirthSummary(birth, locale)
                    Button(
                        onClick = onOpenBirth,
                        modifier = Modifier.heightIn(min = MinTouchTarget),
                    ) { Text(stringResource(R.string.section_birth)) }
                }
                SECTION_GROWTH -> {
                    Text(
                        text = stringResource(R.string.measure_count, measurements.size),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    measurements
                        .groupBy { it.type }
                        .mapNotNull { (_, list) -> list.maxByOrNull { it.measuredAt } }
                        .sortedBy { it.type.ordinal }
                        .forEach { item ->
                            LabeledLine(
                                label = measureLabel(context, item.type),
                                value = "${measurementValueText(item.type, item.valueMilli, imperial, locale)} · ${
                                    formatEpochDate(item.measuredAt, locale, ZoneId.systemDefault())
                                }",
                            )
                        }
                    Button(
                        onClick = onOpenGrowth,
                        modifier = Modifier.heightIn(min = MinTouchTarget),
                    ) { Text(stringResource(R.string.growth_add)) }
                }
                SECTION_IMMUNISATIONS -> PackSection(
                    pack = currentPack,
                    items = currentPack?.immunisations.orEmpty(),
                    langTag = langTag,
                    locale = locale,
                )
                SECTION_SCREENING -> PackSection(
                    pack = currentPack,
                    items = currentPack?.screening.orEmpty(),
                    langTag = langTag,
                    locale = locale,
                )
                SECTION_REVIEWS -> PackSection(
                    pack = currentPack,
                    items = currentPack?.reviews.orEmpty(),
                    langTag = langTag,
                    locale = locale,
                )
                SECTION_MILESTONES -> {
                    if (currentPack == null) {
                        EmptyState(stringResource(R.string.region_not_set_body))
                    } else {
                        Text(
                            stringResource(R.string.pack_review_source_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (currentPack.milestones.isEmpty()) {
                            EmptyState(stringResource(R.string.pack_no_items))
                        }
                        currentPack.milestones.forEach { group ->
                            val groupBody = group.items.joinToString("\n") {
                                context.getString(R.string.pack_question_item, it.label.resolve(langTag))
                            }
                            PackItemCard(
                                title = group.title.resolve(langTag),
                                ageRange = group.ageRange?.label,
                                body = groupBody,
                                disclaimer = group.disclaimer.resolve(langTag),
                                sources = sourcesFor(currentPack, group.sourceIds),
                                reviewDate = group.reviewDate,
                                langTag = langTag,
                                locale = locale,
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.section_wait_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SECTION_HEALTH -> {
                    SectionTitle(stringResource(R.string.allergies_title))
                    if (allergies.isEmpty()) {
                        EmptyState(stringResource(R.string.allergy_none))
                    }
                    allergies.forEach { allergy ->
                        SproutCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(allergy.allergen, style = MaterialTheme.typography.titleMedium)
                                    if (allergy.allergyType.isNotBlank()) Text(allergy.allergyType, style = MaterialTheme.typography.bodyMedium)
                                    if (allergy.reaction.isNotBlank()) Text(allergy.reaction, style = MaterialTheme.typography.bodyMedium)
                                    if (allergy.severity.isNotBlank()) Text(allergy.severity, style = MaterialTheme.typography.bodyMedium)
                                    if (allergy.actionPlan.isNotBlank()) Text(allergy.actionPlan, style = MaterialTheme.typography.bodyMedium)
                                    if (allergy.onsetDate != null) {
                                        Text(
                                            text = formatIsoDate(allergy.onsetDate ?: "", locale),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (allergy.confirmedByParent) {
                                        Text(
                                            text = stringResource(R.string.allergy_confirmed),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                IconButton(onClick = { viewModel.deleteAllergy(allergy.id) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.remove_allergy),
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = onOpenAllergy,
                        modifier = Modifier.heightIn(min = MinTouchTarget),
                    ) { Text(stringResource(R.string.allergy_add)) }
                }
                SECTION_NOTES -> {
                    Button(
                        onClick = onAddNote,
                        modifier = Modifier.heightIn(min = MinTouchTarget),
                    ) { Text(stringResource(R.string.note_add)) }
                    if (notes.isEmpty()) {
                        EmptyState(stringResource(R.string.note_none))
                    }
                    notes
                        .sortedWith(compareByDescending<com.dirtymangotini.babybook.core.data.NoteEntity> { it.pinned }.thenByDescending { it.details.createdAt })
                        .forEach { note ->
                            SproutCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = noteTypeLabel(context, note.type),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(note.body, style = MaterialTheme.typography.bodyMedium)
                                        Row {
                                            if (note.pinned) {
                                                Text(
                                                    stringResource(R.string.note_pinned_badge),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(end = 8.dp),
                                                )
                                            }
                                            if (note.includeInExport) {
                                                Text(
                                                    stringResource(R.string.include_export_short),
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }
                                        }
                                        Text(
                                            text = formatEpochDate(note.details.createdAt, locale, ZoneId.systemDefault()),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteNote(note.id) }) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = stringResource(R.string.remove_note),
                                        )
                                    }
                                }
                            }
                        }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

}

@Composable
private fun SectionCard(titleRes: Int, summaryRes: Int, icon: ImageVector, tone: Int, onClick: () -> Unit) {
    val container = when (tone % 3) {
        1 -> MaterialTheme.colorScheme.secondaryContainer
        2 -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val onContainer = when (tone % 3) {
        1 -> MaterialTheme.colorScheme.onSecondaryContainer
        2 -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    SproutCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = container,
                contentColor = onContainer,
            ) {
                Box(
                    modifier = Modifier.size(46.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(summaryRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.redbook_open),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun PackSection(
    pack: RegionPack?,
    items: List<com.dirtymangotini.babybook.core.packs.ScheduleItem>,
    langTag: String,
    locale: java.util.Locale,
) {
    if (pack == null) {
        EmptyState(stringResource(R.string.region_not_set_body))
        return
    }
    Text(
        stringResource(R.string.pack_review_source_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        stringResource(R.string.section_wait_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (items.isEmpty()) {
        EmptyState(stringResource(R.string.pack_no_items))
    }
    items.forEach { item ->
        PackItemCard(
            title = item.title.resolve(langTag),
            ageRange = item.ageRange?.label,
            body = item.details.resolve(langTag),
            questions = item.questions,
            sources = sourcesFor(pack, item.sourceIds),
            reviewDate = item.reviewDate,
            langTag = langTag,
            locale = locale,
        )
    }
}

private fun sourcesFor(pack: RegionPack, ids: List<String>): List<PackSource> {
    if (ids.isEmpty()) return emptyList()
    val byId = pack.sources.associateBy { it.id }
    return ids.mapNotNull { byId[it] }
}

@Composable
private fun BirthSummary(birth: BirthEntity?, locale: java.util.Locale) {
    if (birth == null) {
        EmptyState(stringResource(R.string.birth_none))
        return
    }
    SproutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (birth.birthPlace.isNotBlank()) LabeledLine(stringResource(R.string.birth_place), birth.birthPlace)
            birth.gestationWeeksAtBirth?.let {
                LabeledLine(stringResource(R.string.gestation_weeks), it.toString())
            }
            if (birth.deliveryType.isNotBlank()) LabeledLine(stringResource(R.string.birth_delivery), birth.deliveryType)
            if (birth.firstFeed.isNotBlank()) LabeledLine(stringResource(R.string.birth_first_feed), birth.firstFeed)
            if (birth.feedingAtDischarge.isNotBlank()) LabeledLine(stringResource(R.string.birth_feeding_discharge), birth.feedingAtDischarge)
            birth.dischargeDate?.let {
                LabeledLine(stringResource(R.string.birth_discharge_date), formatIsoDate(it, locale))
            }
            if (birth.pulseOximetry.isNotBlank()) LabeledLine(stringResource(R.string.birth_pulse_oximetry), birth.pulseOximetry)
            if (birth.vitaminK.isNotBlank()) LabeledLine(stringResource(R.string.birth_vitamin_k), birth.vitaminK)
            if (birth.newbornExamNotes.isNotBlank()) LabeledLine(stringResource(R.string.birth_newborn_exam), birth.newbornExamNotes)
        }
    }
}

@Composable
private fun LabeledLine(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}
