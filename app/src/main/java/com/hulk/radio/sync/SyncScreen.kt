package com.hulk.radio.sync

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hulk.radio.R

@Composable
internal fun SyncScreen(
    viewModel: SyncViewModel,
    onStationsImported: () -> Unit,
    onBack: () -> Unit
) {
    val chooseFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::connectSyncFile)
    }
    val createFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let(viewModel::connectSyncFile)
    }

    val snackbarHost = remember { SnackbarHostState() }
    val messageText = viewModel.syncMessage?.let { syncMessageText(it) }
    LaunchedEffect(messageText) {
        val text = messageText ?: return@LaunchedEffect
        snackbarHost.showSnackbar(text)
        viewModel.clearSyncMessage()
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHost) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
            }
            Text(
                stringResource(R.string.sync_title),
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(Modifier.height(16.dp))

            val fileName = viewModel.syncFileName
            if (fileName == null) {
                Text(
                    stringResource(R.string.sync_explanation),
                    modifier = Modifier.padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { chooseFile.launch(arrayOf("*/*")) },
                    enabled = !viewModel.syncing,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                ) { Text(stringResource(R.string.sync_choose_file)) }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { createFile.launch(StationSyncFile.DEFAULT_NAME) },
                    enabled = !viewModel.syncing,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                ) { Text(stringResource(R.string.sync_create_file)) }
                return@Column
            }

            Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        stringResource(R.string.sync_connected),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(fileName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.sync_auto),
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = viewModel.syncAutoEnabled,
                            onCheckedChange = viewModel::setAutoSync
                        )
                    }
                    Button(
                        onClick = viewModel::saveToDisk,
                        enabled = !viewModel.syncing,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.sync_save)) }
                    OutlinedButton(
                        onClick = { viewModel.importFromDisk(onStationsImported) },
                        enabled = !viewModel.syncing,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.sync_import)) }
                    TextButton(
                        onClick = viewModel::disconnectSyncFile,
                        enabled = !viewModel.syncing
                    ) { Text(stringResource(R.string.sync_disconnect)) }
                }
            }
        }
    }
}

@Composable
private fun syncMessageText(message: SyncMessage): String {
    val count = message.count ?: return stringResource(message.text)
    return stringResource(message.text, count)
}
