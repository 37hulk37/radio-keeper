package com.hulk.radio.sync

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hulk.radio.R

@Composable
internal fun SyncScreen(
    viewModel: SyncViewModel,
    onStationsChanged: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val data = result.data.takeIf { result.resultCode == Activity.RESULT_OK }
        viewModel.completeConnection(data, onStationsChanged)
    }
    val consent = viewModel.authorizationIntent
    LaunchedEffect(consent) {
        val intent = consent ?: return@LaunchedEffect
        consentLauncher.launch(IntentSenderRequest.Builder(intent.intentSender).build())
        viewModel.authorizationLaunched()
    }

    val connected = viewModel.connected
    val status = when {
        viewModel.syncing -> R.string.sync_in_progress
        viewModel.status != null -> viewModel.status
        connected -> R.string.sync_connected
        else -> null
    }
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
            Text(stringResource(R.string.sync_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.sync_explanation))
            status?.let { Text(stringResource(it)) }
            Button(
                onClick = { viewModel.connect(onStationsChanged) },
                enabled = !viewModel.syncing,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(if (connected) R.string.sync_now else R.string.sync_connect))
            }
            if (connected) {
                TextButton(onClick = viewModel::disconnect, enabled = !viewModel.syncing) {
                    Text(stringResource(R.string.sync_disconnect))
                }
            }
        }
    }
}
