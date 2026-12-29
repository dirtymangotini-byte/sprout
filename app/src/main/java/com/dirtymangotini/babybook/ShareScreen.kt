package com.dirtymangotini.babybook

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SectionTitle
import java.time.LocalDate

@Composable
fun ShareScreen(
    viewModel: MainViewModel,
    onDone: () -> Unit,
    onOpenCsv: () -> Unit,
) {
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val active = child ?: return
    val dateSlug = LocalDate.now().toString()
    var allChildren by rememberSaveable { mutableStateOf(false) }
    var passphrase by rememberSaveable { mutableStateOf("") }
    var passphraseConfirm by rememberSaveable { mutableStateOf("") }
    var passphraseError by rememberSaveable { mutableStateOf<Int?>(null) }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) viewModel.exportPdf(uri, context)
    }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) viewModel.exportCsv(uri, allChildren, context)
    }
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri, passphrase, context)
            passphrase = ""
            passphraseConfirm = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ActiveChildBar(viewModel)
        BackButton(onClick = onDone)
        ScreenTitle(stringResource(R.string.share_title))
        InfoBanner(stringResource(R.string.share_unencrypted_warning))

        SectionTitle(stringResource(R.string.share_pdf_title))
        Text(stringResource(R.string.share_pdf_body), style = MaterialTheme.typography.bodyMedium)
        Button(
            onClick = { pdfLauncher.launch("baby-book-$dateSlug.pdf") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.share_pdf_save)) }

        SectionTitle(stringResource(R.string.share_csv_title))
        Text(stringResource(R.string.share_csv_body), style = MaterialTheme.typography.bodyMedium)
        RadioRow(
            label = stringResource(R.string.share_csv_child),
            selected = !allChildren,
            onClick = { allChildren = false },
        )
        RadioRow(
            label = stringResource(R.string.share_csv_all),
            selected = allChildren,
            onClick = { allChildren = true },
        )
        Button(
            onClick = { csvLauncher.launch("baby-book-$dateSlug.csv") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.share_csv_save)) }

        SectionTitle(stringResource(R.string.share_backup_title))
        Text(stringResource(R.string.share_backup_body), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = passphrase,
            onValueChange = {
                passphrase = it
                passphraseError = null
            },
            label = { Text(stringResource(R.string.share_passphrase)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = passphraseConfirm,
            onValueChange = {
                passphraseConfirm = it
                passphraseError = null
            },
            label = { Text(stringResource(R.string.share_passphrase_confirm)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        passphraseError?.let { error ->
            Text(
                text = stringResource(error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
        Button(
            onClick = {
                passphraseError = when {
                    passphrase.length < 8 -> R.string.share_passphrase_short
                    passphrase != passphraseConfirm -> R.string.share_passphrase_mismatch
                    else -> null
                }
                if (passphraseError == null) {
                    backupLauncher.launch("baby-book-backup-$dateSlug.babybook")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.share_backup_save)) }

        Text(
            text = stringResource(R.string.share_backup_restore_hint),
            style = MaterialTheme.typography.bodyMedium,
        )
        RestoreBackupButton(viewModel)

        SectionTitle(stringResource(R.string.share_csv_import_title))
        Text(stringResource(R.string.share_csv_import_body), style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(
            onClick = onOpenCsv,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.share_csv_import_open)) }

        SectionTitle(stringResource(R.string.share_sync_title))
        Text(
            text = stringResource(R.string.share_sync_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
