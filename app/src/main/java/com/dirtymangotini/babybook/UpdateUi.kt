package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.SproutCard

/** Body text and progress for an offered update. Download and install stay inside the app. */
@Composable
fun UpdateStatusText(state: UpdateUiState, modifier: Modifier = Modifier) {
    val info = state.info ?: return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (val download = state.download) {
            is UpdateDownloadState.Idle -> Text(
                text = stringResource(R.string.update_available_body, info.versionName),
                style = MaterialTheme.typography.bodyMedium,
            )
            is UpdateDownloadState.Downloading -> {
                Text(
                    text = stringResource(R.string.update_downloading, download.percent),
                    style = MaterialTheme.typography.bodyMedium,
                )
                LinearProgressIndicator(
                    progress = { download.percent / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is UpdateDownloadState.Downloaded -> Text(
                text = stringResource(R.string.update_downloaded_body, info.versionName),
                style = MaterialTheme.typography.bodyMedium,
            )
            is UpdateDownloadState.Failed -> Text(
                text = stringResource(R.string.update_download_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** The main action button for an offered update: download, then install. */
@Composable
fun UpdateActionButton(
    state: UpdateUiState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state.download) {
        is UpdateDownloadState.Idle, is UpdateDownloadState.Failed -> Button(
            onClick = onDownload,
            modifier = modifier.heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.update_download_install)) }
        is UpdateDownloadState.Downloaded -> Button(
            onClick = onInstall,
            modifier = modifier.heightIn(min = MinTouchTarget),
        ) { Text(stringResource(R.string.update_install)) }
        is UpdateDownloadState.Downloading -> Unit
    }
}

/** Opens on app start when a newer release exists, and again from a manual check. */
@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
) {
    val info = state.info ?: return
    if (!state.showDialog) return
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.CloudDownload,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(stringResource(R.string.update_available_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.update_available_version, info.versionName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                UpdateStatusText(state)
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                UpdateActionButton(
                    state = state,
                    onDownload = onDownload,
                    onInstall = onInstall,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = MinTouchTarget),
                ) { Text(stringResource(R.string.update_later)) }
            }
        },
    )
}

/** The in-app update card on the Updates settings page. */
@Composable
fun UpdateSettingsCard(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.updateState.collectAsStateWithLifecycle()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SproutCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = viewModel::checkForUpdates,
                    modifier = Modifier.heightIn(min = MinTouchTarget),
                    enabled = state.checkStatus != UpdateCheckStatus.CHECKING,
                ) { Text(stringResource(R.string.update_check)) }

                when (state.checkStatus) {
                    UpdateCheckStatus.CHECKING -> Text(
                        text = stringResource(R.string.update_checking),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    UpdateCheckStatus.UP_TO_DATE -> Text(
                        text = stringResource(R.string.update_up_to_date),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    UpdateCheckStatus.FAILED -> Text(
                        text = stringResource(R.string.update_check_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    UpdateCheckStatus.IDLE -> Unit
                }

                if (state.info != null) {
                    Text(
                        text = stringResource(R.string.update_available_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    UpdateStatusText(state)
                    UpdateActionButton(
                        state = state,
                        onDownload = viewModel::downloadUpdate,
                        onInstall = viewModel::installUpdate,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** A compact update card at the top of Today while a newer release is offered. */
@Composable
fun TodayUpdateBanner(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.updateState.collectAsStateWithLifecycle()
    val info = state.info ?: return
    SproutCard(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        borderColor = MaterialTheme.colorScheme.secondary,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.update_available_title),
                style = MaterialTheme.typography.titleMedium,
            )
            UpdateStatusText(state)
            if (state.download !is UpdateDownloadState.Downloading) {
                Spacer(Modifier.height(2.dp))
                UpdateActionButton(
                    state = state,
                    onDownload = viewModel::downloadUpdate,
                    onInstall = viewModel::installUpdate,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
