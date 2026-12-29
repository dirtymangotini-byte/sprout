package com.dirtymangotini.babybook

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.SectionTitle

@Composable
fun RestoreBackupButton(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    var pendingUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pendingName by remember { mutableStateOf("") }
    var passphrase by rememberSaveable { mutableStateOf("") }
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingUri = uri
            pendingName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "" } ?: ""
            passphrase = ""
            showDialog = true
        }
    }
    OutlinedButton(
        onClick = { picker.launch(arrayOf("*/*")) },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget),
    ) {
        Text(stringResource(R.string.restore_backup))
    }
    if (showDialog && pendingUri != null) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(R.string.restore_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(
                            R.string.restore_file_label,
                            pendingName.ifBlank { stringResource(R.string.restore_file_unknown) },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text(stringResource(R.string.share_passphrase)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uri = pendingUri
                        showDialog = false
                        if (uri != null && passphrase.isNotEmpty()) {
                            viewModel.prepareBackupImport(uri, pendingName, passphrase)
                        }
                    },
                    enabled = passphrase.isNotEmpty(),
                ) { Text(stringResource(R.string.restore_dialog_button)) }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
fun BackupPreviewDialog(
    preview: BackupPreviewUi?,
    onMerge: () -> Unit,
    onKeepBoth: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (preview == null) return
    val locale = LocalConfiguration.current.locales[0]
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle(stringResource(R.string.share_backup_preview_title))
                Text(
                    stringResource(
                        R.string.share_backup_counts,
                        preview.childCount,
                        preview.recordCount,
                        formatEpochDateTime(preview.exportedAt, locale),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (preview.childNames.isNotEmpty()) {
                    Text(
                        stringResource(R.string.share_backup_children, preview.childNames.joinToString(", ")),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    stringResource(R.string.share_backup_merge_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onMerge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchTarget),
                ) { Text(stringResource(R.string.share_backup_merge)) }
                OutlinedButton(
                    onClick = onKeepBoth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchTarget),
                ) { Text(stringResource(R.string.share_backup_keep_both)) }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchTarget),
                ) { Text(stringResource(R.string.action_cancel)) }
            }
        }
    }
}
