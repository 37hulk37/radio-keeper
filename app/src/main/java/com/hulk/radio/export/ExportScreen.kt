package com.hulk.radio.export

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hulk.radio.R
import com.hulk.radio.station.StationsViewModel
import com.hulk.radio.sync.StationSyncFile

@Composable
internal fun ExportScreen(viewModel: StationsViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { destination ->
        if (destination != null) viewModel.exportStations(destination)
    }
    val snackbarHost = remember { SnackbarHostState() }
    val exportMessage = viewModel.exportMessage?.let { stringResource(it) }
    LaunchedEffect(exportMessage) {
        if (exportMessage != null) {
            snackbarHost.showSnackbar(exportMessage)
            viewModel.clearExportMessage()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHost) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
            ) { Text(stringResource(R.string.back)) }
            Text(
                stringResource(R.string.export_title),
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.headlineMedium
            )
            Button(
                onClick = { createDocument.launch(StationSyncFile.DEFAULT_NAME) },
                enabled = !viewModel.stations.isNullOrEmpty() && !viewModel.exporting,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)
            ) { Text(stringResource(R.string.export_stations)) }
        }
    }
}
