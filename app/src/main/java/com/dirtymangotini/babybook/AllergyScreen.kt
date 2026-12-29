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
import com.dirtymangotini.babybook.core.design.SettingSwitchRow

@Composable
fun AllergyScreen(viewModel: MainViewModel, onDone: () -> Unit) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val active = child ?: return
    val key = active.id
    var allergen by rememberSaveable(key) { mutableStateOf("") }
    var allergyType by rememberSaveable(key) { mutableStateOf("") }
    var reaction by rememberSaveable(key) { mutableStateOf("") }
    var severity by rememberSaveable(key) { mutableStateOf("") }
    var onsetDate by rememberSaveable(key) { mutableStateOf<String?>(null) }
    var confirmed by rememberSaveable(key) { mutableStateOf(false) }
    var actionPlan by rememberSaveable(key) { mutableStateOf("") }
    var errorRes by rememberSaveable(key) { mutableStateOf<Int?>(null) }

    fun save() {
        if (allergen.isBlank()) {
            errorRes = R.string.error_allergy_required
            return
        }
        errorRes = null
        viewModel.saveAllergy(
            allergen = allergen.trim(),
            allergyType = allergyType.trim(),
            reaction = reaction.trim(),
            severity = severity.trim(),
            onsetDate = onsetDate,
            confirmed = confirmed,
            actionPlan = actionPlan.trim(),
            onDone = onDone,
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
        ScreenTitle(stringResource(R.string.allergy_add))

        OutlinedTextField(
            value = allergen,
            onValueChange = { allergen = it },
            label = { Text(stringResource(R.string.allergy_allergen)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = allergyType,
            onValueChange = { allergyType = it },
            label = { Text(stringResource(R.string.allergy_type)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = reaction,
            onValueChange = { reaction = it },
            label = { Text(stringResource(R.string.allergy_reaction)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = severity,
            onValueChange = { severity = it },
            label = { Text(stringResource(R.string.allergy_severity)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
        )
        DateField(
            label = stringResource(R.string.allergy_onset),
            isoDate = onsetDate,
            onDateSelected = { onsetDate = it.toString() },
        )
        OutlinedTextField(
            value = actionPlan,
            onValueChange = { actionPlan = it },
            label = { Text(stringResource(R.string.allergy_action_plan)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        SettingSwitchRow(
            title = stringResource(R.string.allergy_confirmed),
            summary = null,
            checked = confirmed,
            onCheckedChange = { confirmed = it },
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
        ) { Text(stringResource(R.string.allergy_save)) }

        Text(
            text = stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
