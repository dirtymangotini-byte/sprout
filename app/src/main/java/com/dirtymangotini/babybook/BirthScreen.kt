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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle

@Composable
fun BirthScreen(viewModel: MainViewModel, onDone: () -> Unit) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val birth by viewModel.birth.collectAsStateWithLifecycle()
    val active = child ?: return
    val key = "${active.id}-${birth?.id ?: "new"}"

    var birthPlace by rememberSaveable(key) { mutableStateOf(birth?.birthPlace.orEmpty()) }
    var gestation by rememberSaveable(key) { mutableStateOf(birth?.gestationWeeksAtBirth?.toString().orEmpty()) }
    var deliveryType by rememberSaveable(key) { mutableStateOf(birth?.deliveryType.orEmpty()) }
    var firstFeed by rememberSaveable(key) { mutableStateOf(birth?.firstFeed.orEmpty()) }
    var feedingDischarge by rememberSaveable(key) { mutableStateOf(birth?.feedingAtDischarge.orEmpty()) }
    var dischargeDate by rememberSaveable(key) { mutableStateOf(birth?.dischargeDate) }
    var newbornExam by rememberSaveable(key) { mutableStateOf(birth?.newbornExamNotes.orEmpty()) }
    var pulseOximetry by rememberSaveable(key) { mutableStateOf(birth?.pulseOximetry.orEmpty()) }
    var vitaminK by rememberSaveable(key) { mutableStateOf(birth?.vitaminK.orEmpty()) }
    var errorRes by rememberSaveable(key) { mutableStateOf<Int?>(null) }

    fun save() {
        val weeks = gestation.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        if (gestation.isNotBlank() && (weeks == null || weeks !in 22..43)) {
            errorRes = R.string.error_gestation
            return
        }
        errorRes = null
        viewModel.saveBirth(
            birthPlace = birthPlace,
            gestationWeeksAtBirth = weeks,
            deliveryType = deliveryType,
            firstFeed = firstFeed,
            feedingAtDischarge = feedingDischarge,
            dischargeDate = dischargeDate,
            newbornExamNotes = newbornExam,
            pulseOximetry = pulseOximetry,
            vitaminK = vitaminK,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ActiveChildBar(viewModel)
        BackButton(onClick = onDone)
        ScreenTitle(stringResource(R.string.section_birth))

        OutlinedTextField(
            value = birthPlace,
            onValueChange = { birthPlace = it },
            label = { Text(stringResource(R.string.birth_place)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = gestation,
            onValueChange = { input -> gestation = input.filter(Char::isDigit).take(2) },
            label = { Text(stringResource(R.string.gestation_weeks)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = deliveryType,
            onValueChange = { deliveryType = it },
            label = { Text(stringResource(R.string.birth_delivery)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = firstFeed,
            onValueChange = { firstFeed = it },
            label = { Text(stringResource(R.string.birth_first_feed)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = feedingDischarge,
            onValueChange = { feedingDischarge = it },
            label = { Text(stringResource(R.string.birth_feeding_discharge)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
        )
        DateField(
            label = stringResource(R.string.birth_discharge_date),
            isoDate = dischargeDate,
            onDateSelected = { dischargeDate = it.toString() },
        )
        OutlinedTextField(
            value = pulseOximetry,
            onValueChange = { pulseOximetry = it },
            label = { Text(stringResource(R.string.birth_pulse_oximetry)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = vitaminK,
            onValueChange = { vitaminK = it },
            label = { Text(stringResource(R.string.birth_vitamin_k)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = newbornExam,
            onValueChange = { newbornExam = it },
            label = { Text(stringResource(R.string.birth_newborn_exam)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )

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
        ) { Text(stringResource(R.string.birth_save)) }

        Text(
            text = stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
