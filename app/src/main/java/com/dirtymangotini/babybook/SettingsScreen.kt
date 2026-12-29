package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SectionTitle
import com.dirtymangotini.babybook.core.design.SettingSwitchRow
import com.dirtymangotini.babybook.core.packs.resolve

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onEditChild: () -> Unit,
    onAddChild: () -> Unit,
    onOpenShare: () -> Unit,
    onOpenCsv: () -> Unit,
    onOpenWhatsNew: () -> Unit,
) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val pack by viewModel.activePack.collectAsStateWithLifecycle()
    val packs by viewModel.packs.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val updateInfo by viewModel.updateInfo.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val langTag = locale.toLanguageTag()
    val uriHandler = LocalUriHandler.current
    val active = child ?: return
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ActiveChildBar(viewModel)
        ScreenTitle(stringResource(R.string.settings_title))

        SectionTitle(stringResource(R.string.settings_child_section))
        Text(
            text = stringResource(
                R.string.settings_region_value,
                regionDisplayName(pack, active.regionId, langTag, stringResource(R.string.not_set)),
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        Button(
            onClick = onEditChild,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.edit_child)) }
        OutlinedButton(
            onClick = onAddChild,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.settings_add_child)) }
        TextButton(
            onClick = { confirmDelete = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) {
            Text(stringResource(R.string.settings_delete_child), color = MaterialTheme.colorScheme.error)
        }

        SectionTitle(stringResource(R.string.settings_language_section))
        Text(
            text = stringResource(R.string.language_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val selectedTag = selectedLanguageTag(langTag)
        AppLanguages.forEach { language ->
            RadioRow(
                label = stringResource(language.labelRes),
                selected = selectedTag == language.tag || (selectedTag == null && langTag.equals(language.tag, ignoreCase = true)),
                onClick = { setAppLanguage(language.tag) },
            )
        }

        SectionTitle(stringResource(R.string.settings_units_section))
        listOf(
            "region" to R.string.unit_auto,
            "metric" to R.string.unit_metric,
            "imperial" to R.string.unit_imperial,
        ).forEach { (value, label) ->
            RadioRow(
                label = stringResource(label),
                selected = settings.unitSystem == value,
                onClick = { viewModel.setUnitSystem(value) },
            )
        }

        SectionTitle(stringResource(R.string.settings_update_section))
        SettingSwitchRow(
            title = stringResource(R.string.update_check),
            summary = stringResource(R.string.update_check_summary),
            checked = settings.updateCheckEnabled,
            onCheckedChange = { viewModel.setUpdateCheckEnabled(it) },
        )
        updateInfo?.let { info ->
            Text(
                text = stringResource(R.string.update_available_body, info.versionName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionTitle(stringResource(R.string.settings_data_section))
        OutlinedButton(
            onClick = onOpenShare,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.share_title)) }
        OutlinedButton(
            onClick = onOpenCsv,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.csv_title)) }
        OutlinedButton(
            onClick = onOpenWhatsNew,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.settings_changelog)) }

        SectionTitle(stringResource(R.string.settings_about_section))
        Text(stringResource(R.string.privacy_body), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.about_disclaimer), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = { runCatching { uriHandler.openUri(BuildConfig.REPO_URL) } },
            modifier = Modifier.heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.repo_link)) }
        Text(
            text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.settings_build_date, formatIsoDate(BuildConfig.BUILD_DATE, locale)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (packs.isNotEmpty()) {
            Text(
                text = stringResource(
                    R.string.settings_packs,
                    packs.values.joinToString(", ") { "${it.name.resolve(langTag).ifBlank { it.id }} ${it.version}" },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.child_delete_title),
            body = stringResource(R.string.child_delete_body),
            confirmLabel = stringResource(R.string.child_delete_confirm),
            onConfirm = {
                confirmDelete = false
                viewModel.deleteChild(active.id)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
