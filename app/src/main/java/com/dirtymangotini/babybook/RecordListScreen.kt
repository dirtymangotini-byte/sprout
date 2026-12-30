package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.data.ChildEntity
import com.dirtymangotini.babybook.core.data.HealthRecordEntity
import com.dirtymangotini.babybook.core.design.ChoiceChip
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SectionTitle
import com.dirtymangotini.babybook.core.model.RecordKind
import com.dirtymangotini.babybook.core.packs.PackSource
import com.dirtymangotini.babybook.core.packs.RegionPack
import com.dirtymangotini.babybook.core.packs.ScheduleItem
import com.dirtymangotini.babybook.core.packs.resolve
import java.time.LocalDate
import java.util.Locale

data class HealthRecordInput(
    val id: String?,
    val kind: RecordKind,
    val itemId: String,
    val itemTitle: String,
    val done: Boolean,
    val occurredDate: String?,
    val reason: String,
    val notes: String,
)

@Composable
fun RecordListScreen(
    viewModel: MainViewModel,
    kind: RecordKind,
    onDone: () -> Unit,
) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val pack by viewModel.activePack.collectAsStateWithLifecycle()
    val records by viewModel.healthRecords.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val langTag = locale.toLanguageTag()
    val active = child ?: return
    RecordListContent(
        kind = kind,
        child = active,
        pack = pack,
        records = records,
        langTag = langTag,
        locale = locale,
        onSave = { input ->
            viewModel.saveHealthRecord(
                existingId = input.id,
                kind = input.kind,
                itemId = input.itemId,
                itemTitle = input.itemTitle,
                done = input.done,
                occurredDate = input.occurredDate,
                reason = input.reason,
                notes = input.notes,
            )
        },
        onDelete = viewModel::deleteHealthRecord,
        onBack = onDone,
        header = { ActiveChildBar(viewModel) },
    )
}

private data class PackPick(val id: String, val title: String, val groupTitle: String? = null)

private fun titleResFor(kind: RecordKind): Int = when (kind) {
    RecordKind.IMMUNISATION -> R.string.section_immunisations
    RecordKind.SCREENING -> R.string.section_screening
    RecordKind.REVIEW -> R.string.section_reviews
    RecordKind.MILESTONE -> R.string.section_milestones
}

private fun addResFor(kind: RecordKind): Int = when (kind) {
    RecordKind.IMMUNISATION -> R.string.record_add_immunisation
    RecordKind.SCREENING -> R.string.record_add_screening
    RecordKind.REVIEW -> R.string.record_add_review
    RecordKind.MILESTONE -> R.string.record_add_milestone
}

private fun emptyResFor(kind: RecordKind): Int = when (kind) {
    RecordKind.IMMUNISATION -> R.string.record_empty_immunisations
    RecordKind.SCREENING -> R.string.record_empty_screening
    RecordKind.REVIEW -> R.string.record_empty_reviews
    RecordKind.MILESTONE -> R.string.record_empty_milestones
}

private fun hintResFor(kind: RecordKind): Int = when (kind) {
    RecordKind.IMMUNISATION -> R.string.record_immunisation_hint
    RecordKind.SCREENING -> R.string.record_screening_hint
    RecordKind.REVIEW -> R.string.record_review_hint
    RecordKind.MILESTONE -> R.string.record_milestone_hint
}

private fun doneLabelRes(kind: RecordKind): Int = when (kind) {
    RecordKind.IMMUNISATION -> R.string.record_status_given
    RecordKind.SCREENING -> R.string.record_status_done
    RecordKind.REVIEW -> R.string.record_status_attended
    RecordKind.MILESTONE -> R.string.record_status_reached
}

private fun notDoneLabelRes(kind: RecordKind): Int = when (kind) {
    RecordKind.IMMUNISATION -> R.string.record_status_not_given
    RecordKind.SCREENING -> R.string.record_status_not_done
    RecordKind.REVIEW -> R.string.record_status_not_attended
    RecordKind.MILESTONE -> R.string.record_status_not_yet
}

private fun dateLabelRes(kind: RecordKind): Int = when (kind) {
    RecordKind.IMMUNISATION -> R.string.record_date_given
    RecordKind.SCREENING -> R.string.record_date_done
    RecordKind.REVIEW -> R.string.record_date_attended
    RecordKind.MILESTONE -> R.string.record_date_reached
}

private fun reasonLabelRes(kind: RecordKind): Int = when (kind) {
    RecordKind.IMMUNISATION -> R.string.record_reason_not_given
    RecordKind.SCREENING -> R.string.record_reason_not_done
    RecordKind.REVIEW -> R.string.record_reason_not_attended
    RecordKind.MILESTONE -> R.string.record_reason_not_given
}

private fun packPicks(pack: RegionPack?, kind: RecordKind, langTag: String): List<PackPick> {
    if (pack == null) return emptyList()
    return when (kind) {
        RecordKind.IMMUNISATION -> pack.immunisations.map { PackPick(it.id, it.title.resolve(langTag)) }
        RecordKind.SCREENING -> pack.screening.map { PackPick(it.id, it.title.resolve(langTag)) }
        RecordKind.REVIEW -> pack.reviews.map { PackPick(it.id, it.title.resolve(langTag)) }
        RecordKind.MILESTONE -> pack.milestones.flatMap { group ->
            val groupTitle = group.title.resolve(langTag)
            group.items.map { PackPick(it.id, it.label.resolve(langTag), groupTitle) }
        }
    }
}

private fun scheduleItemsFor(pack: RegionPack?, kind: RecordKind): List<ScheduleItem> = when (kind) {
    RecordKind.IMMUNISATION -> pack?.immunisations.orEmpty()
    RecordKind.SCREENING -> pack?.screening.orEmpty()
    RecordKind.REVIEW -> pack?.reviews.orEmpty()
    RecordKind.MILESTONE -> emptyList()
}

private fun sourcesFor(pack: RegionPack, ids: List<String>): List<PackSource> {
    if (ids.isEmpty()) return emptyList()
    val byId = pack.sources.associateBy { it.id }
    return ids.mapNotNull { byId[it] }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordListContent(
    kind: RecordKind,
    child: ChildEntity,
    pack: RegionPack?,
    records: List<HealthRecordEntity>,
    langTag: String,
    locale: Locale,
    onSave: (HealthRecordInput) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
    header: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val key = "${child.id}-${kind.name}"
    var formOpen by rememberSaveable(key) { mutableStateOf(false) }
    var editingId by rememberSaveable(key) { mutableStateOf<String?>(null) }
    var selectedItemId by rememberSaveable(key) { mutableStateOf("") }
    var done by rememberSaveable(key) { mutableStateOf(true) }
    var occurredDate by rememberSaveable(key) { mutableStateOf<String?>(null) }
    var reason by rememberSaveable(key) { mutableStateOf("") }
    var notes by rememberSaveable(key) { mutableStateOf("") }
    var errorRes by rememberSaveable(key) { mutableStateOf<Int?>(null) }

    val picks = packPicks(pack, kind, langTag)
    val editing = editingId?.let { id -> records.firstOrNull { it.id == id } }
    val shownPicks = if (editing != null && picks.none { it.id == editing.itemId }) {
        picks + PackPick(editing.itemId, editing.itemTitle)
    } else {
        picks
    }
    val recorded = records.filter { it.kind == kind }

    fun openAdd() {
        editingId = null
        selectedItemId = shownPicks.firstOrNull()?.id.orEmpty()
        done = true
        occurredDate = LocalDate.now().toString()
        reason = ""
        notes = ""
        errorRes = null
        formOpen = true
    }

    fun openEdit(record: HealthRecordEntity) {
        editingId = record.id
        selectedItemId = record.itemId
        done = record.done
        occurredDate = record.occurredDate
        reason = record.reason
        notes = record.notes
        errorRes = null
        formOpen = true
    }

    fun closeForm() {
        formOpen = false
        editingId = null
        errorRes = null
    }

    fun save() {
        val pick = shownPicks.firstOrNull { it.id == selectedItemId }
        if (pick == null) {
            errorRes = R.string.error_record_item_required
            return
        }
        if (done && occurredDate.isNullOrBlank()) {
            errorRes = R.string.error_record_date_required
            return
        }
        if (!done && kind != RecordKind.MILESTONE && reason.isBlank()) {
            errorRes = R.string.error_record_reason_required
            return
        }
        onSave(
            HealthRecordInput(
                id = editingId,
                kind = kind,
                itemId = pick.id,
                itemTitle = pick.title,
                done = done,
                occurredDate = if (done || kind == RecordKind.MILESTONE) occurredDate else null,
                reason = if (done) "" else reason.trim(),
                notes = notes.trim(),
            ),
        )
        closeForm()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 160.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        header()
        BackButton(onClick = onBack)
        ScreenTitle(stringResource(titleResFor(kind)))
        Text(
            text = stringResource(hintResFor(kind)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = { openAdd() },
            enabled = shownPicks.isNotEmpty(),
            modifier = Modifier.heightIn(min = MinTouchTarget + 8.dp),
        ) { Text(stringResource(addResFor(kind))) }

        if (formOpen) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionTitle(
                        stringResource(
                            if (editingId == null) addResFor(kind) else R.string.record_edit_title,
                        ),
                    )
                    Text(
                        text = stringResource(R.string.record_item_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        shownPicks.forEach { pick ->
                            ChoiceChip(
                                label = pick.title,
                                selected = pick.id == selectedItemId,
                                onClick = { selectedItemId = pick.id },
                            )
                        }
                    }
                    if (kind == RecordKind.MILESTONE) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTouchTarget)
                                .toggleable(value = done, role = Role.Checkbox, onValueChange = { checked ->
                                    done = checked
                                    if (checked && occurredDate.isNullOrBlank()) occurredDate = LocalDate.now().toString()
                                })
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = done, onCheckedChange = null)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.record_milestone_tick),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.record_status_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ChoiceChip(
                                label = stringResource(doneLabelRes(kind)),
                                selected = done,
                                onClick = {
                                    done = true
                                    if (occurredDate.isNullOrBlank()) occurredDate = LocalDate.now().toString()
                                },
                            )
                            ChoiceChip(
                                label = stringResource(notDoneLabelRes(kind)),
                                selected = !done,
                                onClick = { done = false },
                            )
                        }
                    }
                    if (done || kind == RecordKind.MILESTONE) {
                        DateField(
                            label = stringResource(dateLabelRes(kind)),
                            isoDate = occurredDate,
                            onDateSelected = { occurredDate = it.toString() },
                        )
                    }
                    if (!done && kind != RecordKind.MILESTONE) {
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text(stringResource(reasonLabelRes(kind))) },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = KeyboardType.Text),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(stringResource(R.string.record_notes)) },
                        minLines = 2,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = KeyboardType.Text),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    errorRes?.let { error ->
                        Text(
                            text = stringResource(error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { save() },
                            modifier = Modifier.weight(1f).heightIn(min = MinTouchTarget),
                        ) { Text(stringResource(R.string.record_save)) }
                        OutlinedButton(
                            onClick = { closeForm() },
                            modifier = Modifier.weight(1f).heightIn(min = MinTouchTarget),
                        ) { Text(stringResource(R.string.action_cancel)) }
                    }
                }
            }
        }

        SectionTitle(stringResource(R.string.record_recorded_section))
        if (recorded.isEmpty()) {
            EmptyState(stringResource(emptyResFor(kind)))
        }
        recorded.forEach { record ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = record.itemTitle,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (kind == RecordKind.MILESTONE) {
                            if (record.done) {
                                val ageText = record.occurredDate?.let { ageAtDateShort(context, child.dateOfBirth, it) }
                                Text(
                                    text = if (ageText != null) {
                                        stringResource(R.string.record_reached_at, ageText)
                                    } else {
                                        stringResource(R.string.record_status_reached)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.record_not_reached),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        } else {
                            Text(
                                text = if (record.done) stringResource(doneLabelRes(kind)) else stringResource(notDoneLabelRes(kind)),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (record.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        record.occurredDate?.let { iso ->
                            Text(
                                text = formatIsoDate(iso, locale),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (record.reason.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.record_reason_line, record.reason),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (record.notes.isNotBlank()) {
                            Text(
                                text = record.notes,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    IconButton(onClick = { openEdit(record) }) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.record_edit_desc, record.itemTitle),
                        )
                    }
                    IconButton(onClick = { onDelete(record.id) }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.record_delete_desc, record.itemTitle),
                        )
                    }
                }
            }
        }

        SectionTitle(stringResource(R.string.record_pack_schedule))
        if (pack == null) {
            EmptyState(stringResource(R.string.record_no_pack))
        } else {
            Text(
                text = stringResource(R.string.pack_review_source_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (kind == RecordKind.MILESTONE) {
                if (pack.milestones.isEmpty()) {
                    EmptyState(stringResource(R.string.record_no_schedule))
                }
                pack.milestones.forEach { group ->
                    val body = group.items.joinToString("\n") {
                        context.getString(R.string.pack_question_item, it.label.resolve(langTag))
                    }
                    PackItemCard(
                        title = group.title.resolve(langTag),
                        ageRange = group.ageRange?.label,
                        body = body,
                        disclaimer = group.disclaimer.resolve(langTag),
                        sources = sourcesFor(pack, group.sourceIds),
                        reviewDate = group.reviewDate,
                        langTag = langTag,
                        locale = locale,
                    )
                }
            } else {
                val items = scheduleItemsFor(pack, kind)
                if (items.isEmpty()) {
                    EmptyState(stringResource(R.string.record_no_schedule))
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
        }

        Text(
            text = stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
