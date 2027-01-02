package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.data.ChildEntity
import com.dirtymangotini.babybook.core.design.ChoiceChip
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SettingSwitchRow
import com.dirtymangotini.babybook.core.model.Sex
import java.time.LocalDate

@Composable
fun OnboardingScreen(viewModel: MainViewModel, onJoinWithCode: () -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenTitle(stringResource(R.string.onboarding_title))
        InfoToggle(text = stringResource(R.string.onboarding_intro))
        InfoBanner(stringResource(R.string.privacy_short))
        ChildEditor(
            viewModel = viewModel,
            existing = null,
            showCarerField = true,
            onDone = {},
        )
        RestoreBackupButton(viewModel)
        OutlinedButton(
            onClick = onJoinWithCode,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) {
            Text(stringResource(R.string.onboarding_pair))
        }
    }
}

@Composable
fun ChildFormScreen(viewModel: MainViewModel, childId: String?, onDone: () -> Unit) {
    val children by viewModel.children.collectAsStateWithLifecycle()
    val existing = childId?.let { id -> children.firstOrNull { it.id == id } }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BackButton(onClick = onDone)
        ScreenTitle(stringResource(if (existing == null) R.string.child_add_title else R.string.edit_child))
        ChildEditor(
            viewModel = viewModel,
            existing = existing,
            showCarerField = false,
            onDone = onDone,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChildEditor(
    viewModel: MainViewModel,
    existing: ChildEntity?,
    showCarerField: Boolean,
    onDone: () -> Unit,
) {
    val key = existing?.id ?: "new-child"
    var carerName by rememberSaveable(key) { mutableStateOf("") }
    var firstName by rememberSaveable(key) { mutableStateOf(existing?.firstName.orEmpty()) }
    var surname by rememberSaveable(key) { mutableStateOf(existing?.surname.orEmpty()) }
    var sexName by rememberSaveable(key) { mutableStateOf((existing?.sex ?: Sex.UNKNOWN).name) }
    var dobIso by rememberSaveable(key) { mutableStateOf(existing?.dateOfBirth) }
    var dueIso by rememberSaveable(key) { mutableStateOf(existing?.dueDate) }
    var gestation by rememberSaveable(key) { mutableStateOf(existing?.gestationWeeks?.toString().orEmpty()) }
    var regionId by rememberSaveable(key) { mutableStateOf(existing?.regionId) }
    var trackTo18 by rememberSaveable(key) { mutableStateOf(existing?.trackTo18 ?: false) }
    var errorRes by rememberSaveable(key) { mutableStateOf<Int?>(null) }
    var confirmRegion by rememberSaveable(key) { mutableStateOf(false) }

    val sex = Sex.valueOf(sexName)
    val today = remember { LocalDate.now() }

    fun performSave() {
        val dob = dobIso ?: return
        val weeks = gestation.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        if (existing == null) {
            viewModel.createChild(
                firstName = firstName,
                surname = surname,
                sex = sex,
                dateOfBirth = dob,
                dueDate = dueIso,
                gestationWeeks = weeks,
                regionId = regionId,
                trackTo18 = trackTo18,
                carerName = carerName,
                onDone = onDone,
            )
        } else {
            viewModel.updateChild(
                child = existing,
                firstName = firstName,
                surname = surname,
                sex = sex,
                dateOfBirth = dob,
                gestationWeeks = weeks,
                regionId = regionId,
                trackTo18 = trackTo18,
                onDone = onDone,
            )
        }
    }

    fun submit() {
        val weeks = gestation.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        val error = when {
            firstName.isBlank() -> R.string.error_name_required
            showCarerField && carerName.isBlank() -> R.string.error_carer_required
            dobIso == null -> R.string.error_dob_required
            LocalDate.parse(dobIso).isAfter(today) -> R.string.error_date_future
            dueIso != null && LocalDate.parse(dueIso).isAfter(today) -> R.string.error_date_future
            gestation.isNotBlank() && (weeks == null || weeks !in 22..43) -> R.string.error_gestation
            else -> null
        }
        errorRes = error
        if (error != null) return
        if (existing != null && existing.regionId != regionId) {
            confirmRegion = true
        } else {
            performSave()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showCarerField) {
            OutlinedTextField(
                value = carerName,
                onValueChange = { carerName = it },
                label = { Text(stringResource(R.string.carer_name)) },
                placeholder = { Text(stringResource(R.string.carer_name_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedTextField(
            value = firstName,
            onValueChange = { firstName = it },
            label = { Text(stringResource(R.string.child_first_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                keyboardType = KeyboardType.Text,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = surname,
            onValueChange = { surname = it },
            label = { Text(stringResource(R.string.child_surname)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                keyboardType = KeyboardType.Text,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Text(stringResource(R.string.sex), style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                Sex.FEMALE to R.string.sex_female,
                Sex.MALE to R.string.sex_male,
                Sex.UNKNOWN to R.string.sex_unknown,
            ).forEach { (option, labelRes) ->
                ChoiceChip(
                    label = stringResource(labelRes),
                    selected = sex == option,
                    onClick = { sexName = option.name },
                )
            }
        }

        DateField(
            label = stringResource(R.string.date_of_birth),
            isoDate = dobIso,
            onDateSelected = { dobIso = it.toString() },
        )
        DateField(
            label = stringResource(R.string.due_date),
            isoDate = dueIso,
            onDateSelected = { dueIso = it.toString() },
        )
        OutlinedTextField(
            value = gestation,
            onValueChange = { input -> gestation = input.filter { it.isDigit() }.take(2) },
            label = { Text(stringResource(R.string.gestation_weeks)) },
            placeholder = { Text(stringResource(R.string.gestation_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )

        Text(stringResource(R.string.region), style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (existing?.regionId == null) {
                ChoiceChip(
                    label = stringResource(R.string.not_set),
                    selected = regionId == null,
                    onClick = { regionId = null },
                )
            }
            ChoiceChip(
                label = stringResource(R.string.region_uk),
                selected = regionId == UK_PACK_ID,
                onClick = { regionId = UK_PACK_ID },
            )
            ChoiceChip(
                label = stringResource(R.string.region_usa),
                selected = regionId == USA_PACK_ID,
                onClick = { regionId = USA_PACK_ID },
            )
        }

        SettingSwitchRow(
            title = stringResource(R.string.track_to_18),
            summary = null,
            checked = trackTo18,
            onCheckedChange = { trackTo18 = it },
        )
        InfoToggle(text = stringResource(R.string.track_to_18_summary))

        errorRes?.let { error ->
            Text(
                text = stringResource(error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }

        Button(
            onClick = { submit() },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget + 8.dp),
        ) {
            Text(stringResource(if (existing == null) R.string.child_create else R.string.child_update))
        }
    }

    if (confirmRegion) {
        ConfirmDialog(
            title = stringResource(R.string.region_change_title),
            body = stringResource(R.string.region_change_body),
            confirmLabel = stringResource(R.string.region_change_confirm),
            onConfirm = {
                confirmRegion = false
                performSave()
            },
            onDismiss = { confirmRegion = false },
            destructive = false,
        )
    }
}

const val UK_PACK_ID = "uk-eng"
const val USA_PACK_ID = "usa"
