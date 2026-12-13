package com.hulk.radio.sync

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hulk.radio.R
import com.hulk.radio.station.StationsViewModel
import com.hulk.radio.station.SyncMessage

@Composable
internal fun AppDrawer(
    syncConnected: Boolean,
    onOpenSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    ModalDrawerSheet(modifier) {
        Column(Modifier.fillMaxHeight().padding(vertical = 24.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(onClick = null)
                Text(
                    stringResource(R.string.account_title),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            NavigationDrawerItem(
                label = { Text(stringResource(R.string.sync_title)) },
                selected = false,
                onClick = onOpenSync,
                badge = if (!syncConnected) {
                    null
                } else {
                    { Text(stringResource(R.string.sync_connected)) }
                },
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }
}

@Composable
internal fun SyncScreen(
    viewModel: StationsViewModel,
    onBack: () -> Unit
) {
    val chooseFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.connectSyncFile(uri)
    }
    val createFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.connectSyncFile(uri)
    }

    val snackbarHost = remember { SnackbarHostState() }
    val message = viewModel.syncMessage
    val messageText = message?.let { syncMessageText(it) }
    LaunchedEffect(messageText) {
        if (messageText != null) {
            snackbarHost.showSnackbar(messageText)
            viewModel.clearSyncMessage()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHost) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                ) { Text(stringResource(R.string.sync_choose_file)) }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { createFile.launch(StationSyncFile.DEFAULT_NAME) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                ) { Text(stringResource(R.string.sync_create_file)) }
            } else {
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
                            onClick = viewModel::importFromDisk,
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
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun syncMessageText(message: SyncMessage): String = if (message.count == null) {
    stringResource(message.text)
} else {
    stringResource(message.text, message.count)
}

@Composable
internal fun AvatarButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.account)
    Avatar(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = description }
    )
}

@Composable
private fun Avatar(onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.secondaryContainer
    val foreground = MaterialTheme.colorScheme.onSecondaryContainer
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(background)
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(20.dp)) {
            drawCircle(
                color = foreground,
                radius = size.minDimension * 0.22f,
                center = Offset(size.width / 2f, size.height * 0.26f)
            )
            drawArc(
                color = foreground,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(size.width * 0.12f, size.height * 0.52f),
                size = Size(size.width * 0.76f, size.height * 0.48f)
            )
        }
    }
}
