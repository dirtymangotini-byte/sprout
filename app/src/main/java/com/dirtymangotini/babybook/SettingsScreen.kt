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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SectionTitle
import com.dirtymangotini.babybook.core.design.SettingsRow
import com.dirtymangotini.babybook.core.design.SettingSwitchRow
import com.dirtymangotini.babybook.core.packs.resolve

private const val GROUP_CHILD = "child"
private const val GROUP_LANGUAGE = "language"
private const val GROUP_UNITS = "units"
private const val GROUP_UPDATES = "updates"
private const val GROUP_DATA = "data"
private const val GROUP_ABOUT = "about"

private fun unitLabelRes(system: String): Int = when (system) {
    "metric" -> R.string.unit_metric
    "imperial" -> R.string.unit_imperial
    else -> R.string.unit_auto
}

@Composable
private fun selectedLanguageLabel(langTag: String): String {
    val selectedTag = selectedLanguageTag(langTag)
    val language = AppLanguages.firstOrNull { it.tag == selectedTag } ?: AppLanguages.first()
    return stringResource(language.labelRes)
}

/** Short settings home: three clear groups, each row has its own icon and opens one small page. */
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onOpenGroup: (String) -> Unit,
) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val pack by viewModel.activePack.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val langTag = locale.toLanguageTag()
    val active = child ?: return
    val region = regionDisplayName(pack, active.regionId, langTag, stringResource(R.string.not_set))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ActiveChildBar(viewModel)
        ScreenTitle(stringResource(R.string.settings_title))

        SectionTitle(stringResource(R.string.settings_group_child))
        SettingsRow(
            title = childDisplayName(active),
            subtitle = stringResource(R.string.settings_region_value, region),
            icon = Icons.Filled.Face,
            onClick = { onOpenGroup(GROUP_CHILD) },
        )

        SectionTitle(stringResource(R.string.settings_group_app))
        SettingsRow(
            title = stringResource(R.string.language),
            subtitle = selectedLanguageLabel(langTag),
            icon = Icons.Filled.Language,
            onClick = { onOpenGroup(GROUP_LANGUAGE) },
        )
        SettingsRow(
            title = stringResource(R.string.unit_system),
            subtitle = stringResource(unitLabelRes(settings.unitSystem)),
            icon = Icons.Filled.Straighten,
            onClick = { onOpenGroup(GROUP_UNITS) },
        )
        SettingsRow(
            title = stringResource(R.string.settings_update_section),
            subtitle = stringResource(R.string.settings_updates_summary),
            icon = Icons.Filled.SystemUpdate,
            onClick = { onOpenGroup(GROUP_UPDATES) },
        )

        SectionTitle(stringResource(R.string.settings_group_data))
        SettingsRow(
            title = stringResource(R.string.share_title),
            subtitle = stringResource(R.string.settings_data_summary),
            icon = Icons.Filled.Share,
            onClick = { onOpenGroup(GROUP_DATA) },
        )
        SettingsRow(
            title = stringResource(R.string.settings_about_section),
            subtitle = stringResource(R.string.settings_about_summary),
            icon = Icons.Filled.Info,
            onClick = { onOpenGroup(GROUP_ABOUT) },
        )
    }
}

@Composable
fun SettingsGroupScreen(
    group: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onEditChild: () -> Unit,
    onAddChild: () -> Unit,
    onOpenShare: () -> Unit,
    onOpenCsv: () -> Unit,
    onOpenWhatsNew: () -> Unit,
) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val active = child ?: return
    val titleRes = when (group) {
        GROUP_CHILD -> R.string.settings_group_child
        GROUP_LANGUAGE -> R.string.settings_language_section
        GROUP_UNITS -> R.string.settings_units_section
        GROUP_UPDATES -> R.string.settings_update_section
        GROUP_DATA -> R.string.share_title
        GROUP_ABOUT -> R.string.settings_about_section
        else -> R.string.settings_title
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ActiveChildBar(viewModel)
        BackButton(onClick = onBack)
        ScreenTitle(stringResource(titleRes))
        when (group) {
            GROUP_CHILD -> SettingsChildGroup(viewModel, active, onEditChild, onAddChild)
            GROUP_LANGUAGE -> SettingsLanguageGroup()
            GROUP_UNITS -> SettingsUnitsGroup(viewModel)
            GROUP_UPDATES -> SettingsUpdatesGroup(viewModel, onOpenWhatsNew)
            GROUP_DATA -> SettingsDataGroup(onOpenShare, onOpenCsv)
            GROUP_ABOUT -> SettingsAboutGroup(viewModel)
        }
    }
}

@Composable
private fun SettingsChildGroup(
    viewModel: MainViewModel,
    active: com.dirtymangotini.babybook.core.data.ChildEntity,
    onEditChild: () -> Unit,
    onAddChild: () -> Unit,
) {
    val pack by viewModel.activePack.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val langTag = locale.toLanguageTag()
    val region = regionDisplayName(pack, active.regionId, langTag, stringResource(R.string.not_set))
    var confirmDelete by remember { mutableStateOf(false) }

    Text(
        text = stringResource(R.string.settings_region_value, region),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SettingsRow(
        title = stringResource(R.string.edit_child),
        subtitle = stringResource(R.string.region),
        icon = Icons.Filled.Edit,
        onClick = onEditChild,
    )
    SettingsRow(
        title = stringResource(R.string.settings_add_child),
        subtitle = stringResource(R.string.add_child),
        icon = Icons.Filled.PersonAdd,
        onClick = onAddChild,
    )
    SettingsRow(
        title = stringResource(R.string.settings_delete_child),
        subtitle = stringResource(R.string.child_delete_confirm),
        icon = Icons.Filled.Delete,
        onClick = { confirmDelete = true },
        destructive = true,
    )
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
private fun SettingsLanguageGroup() {
    val locale = LocalConfiguration.current.locales[0]
    val langTag = locale.toLanguageTag()
    val selectedTag = selectedLanguageTag(langTag)
    Text(
        text = stringResource(R.string.language_summary),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            AppLanguages.forEach { language ->
                RadioRow(
                    label = stringResource(language.labelRes),
                    icon = Icons.Filled.Language,
                    selected = selectedTag == language.tag || (selectedTag == null && langTag.equals(language.tag, ignoreCase = true)),
                    onClick = { setAppLanguage(language.tag) },
                )
            }
        }
    }
}

@Composable
private fun SettingsUnitsGroup(viewModel: MainViewModel) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            listOf(
                Triple("region", R.string.unit_auto, Icons.Filled.Public),
                Triple("metric", R.string.unit_metric, Icons.Filled.Straighten),
                Triple("imperial", R.string.unit_imperial, Icons.Filled.Scale),
            ).forEach { (value, label, icon) ->
                RadioRow(
                    label = stringResource(label),
                    icon = icon,
                    selected = settings.unitSystem == value,
                    onClick = { viewModel.setUnitSystem(value) },
                )
            }
        }
    }
}

@Composable
private fun SettingsUpdatesGroup(viewModel: MainViewModel, onOpenWhatsNew: () -> Unit) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val updateInfo by viewModel.updateInfo.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            SettingSwitchRow(
                title = stringResource(R.string.update_check),
                summary = stringResource(R.string.update_check_summary),
                checked = settings.updateCheckEnabled,
                onCheckedChange = { viewModel.setUpdateCheckEnabled(it) },
                icon = Icons.Filled.SystemUpdate,
            )
            updateInfo?.let { info ->
                Text(
                    text = stringResource(R.string.update_available_body, info.versionName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(info.releaseUrl) } },
                    modifier = Modifier.heightIn(min = MinTouchTarget),
                ) { Text(stringResource(R.string.update_open)) }
            }
        }
    }
    SettingsRow(
        title = stringResource(R.string.settings_changelog),
        subtitle = stringResource(R.string.whats_new),
        icon = Icons.Filled.NewReleases,
        onClick = onOpenWhatsNew,
    )
}

@Composable
private fun SettingsDataGroup(onOpenShare: () -> Unit, onOpenCsv: () -> Unit) {
    SettingsRow(
        title = stringResource(R.string.share_title),
        subtitle = stringResource(R.string.settings_data_summary),
        icon = Icons.Filled.Share,
        onClick = onOpenShare,
    )
    SettingsRow(
        title = stringResource(R.string.csv_title),
        subtitle = stringResource(R.string.share_csv_import_open),
        icon = Icons.Filled.UploadFile,
        onClick = onOpenCsv,
    )
}

@Composable
private fun SettingsAboutGroup(viewModel: MainViewModel) {
    val packs by viewModel.packs.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val langTag = locale.toLanguageTag()
    val uriHandler = LocalUriHandler.current

    Text(
        text = stringResource(R.string.privacy_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = stringResource(R.string.about_disclaimer),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = stringResource(R.string.disclaimer),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SettingsRow(
        title = stringResource(R.string.repo_link),
        subtitle = stringResource(R.string.pack_review_source_hint),
        icon = Icons.Filled.OpenInBrowser,
        onClick = { runCatching { uriHandler.openUri(BuildConfig.REPO_URL) } },
    )
    Text(
        text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = stringResource(R.string.settings_build_date, BuildConfig.BUILD_DATE, locale),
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

@Composable
private fun RadioRow(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        RadioButton(selected = selected, onClick = null)
    }
}
