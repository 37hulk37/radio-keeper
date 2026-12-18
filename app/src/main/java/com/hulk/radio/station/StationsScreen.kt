package com.hulk.radio.station

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hulk.radio.R
import com.hulk.radio.sync.SyncScreen
import com.hulk.radio.sync.SyncViewModel
import kotlinx.coroutines.launch

@Composable
internal fun StationsScreen(
    viewModel: StationsViewModel,
    syncViewModel: SyncViewModel,
    onOpen: (String) -> Boolean,
    onCopy: (String) -> Unit,
    loadPreview: suspend (String) -> StationPreview? = StationArtwork::findPreview
) {
    var showSync by rememberSaveable { mutableStateOf(false) }
    if (showSync) {
        SyncScreen(
            viewModel = syncViewModel,
            onStationsChanged = viewModel::loadStations,
            onBack = { showSync = false }
        )
        return
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerState) {
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.sync_title)) },
                    selected = false,
                    onClick = {
                        scope.launch {
                            drawerState.close()
                            showSync = true
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 24.dp)
                )
            }
        }
    ) {
        StationsContent(
            viewModel = viewModel,
            onOpen = onOpen,
            onCopy = onCopy,
            loadPreview = loadPreview,
            onOpenDrawer = { scope.launch { drawerState.open() } },
            onStationSaved = { syncViewModel.synchronize(viewModel::loadStations) }
        )
    }
}

@Composable
private fun MenuButton(onClick: () -> Unit) {
    val description = stringResource(R.string.open_menu)
    val color = LocalContentColor.current
    IconButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description }
    ) {
        Canvas(Modifier.size(24.dp)) {
            for (position in listOf(0.25f, 0.5f, 0.75f)) {
                val y = size.height * position
                drawLine(color, Offset(size.width / 8, y), Offset(size.width * 7 / 8, y), 2.dp.toPx())
            }
        }
    }
}

@Composable
private fun StationsContent(
    viewModel: StationsViewModel,
    onOpen: (String) -> Boolean,
    onCopy: (String) -> Unit,
    loadPreview: suspend (String) -> StationPreview?,
    onOpenDrawer: () -> Unit,
    onStationSaved: () -> Unit
) {
    val stations = viewModel.stations
    var unavailableUrl by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, top = 24.dp, end = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MenuButton(onClick = onOpenDrawer)
                Button(
                    onClick = { viewModel.openEditor(0L) },
                    enabled = stations != null
                ) { Text(stringResource(R.string.add_station)) }
            }
            Text(
                stringResource(R.string.stations_title),
                modifier = Modifier
                    .padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 12.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.headlineSmall
            )

            when {
                viewModel.loadFailed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.load_stations_failed))
                        TextButton(onClick = viewModel::loadStations) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
                stations == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                stations.isEmpty() -> Box(
                    Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            stringResource(R.string.empty_stations_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            stringResource(R.string.empty_stations_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> StationsGrid(
                    stations = stations,
                    onStationVisible = { viewModel.refreshPreviewIfNeeded(it, loadPreview) },
                    onOpen = { url -> if (!onOpen(url)) unavailableUrl = url },
                    onEdit = viewModel::openEditor,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    unavailableUrl?.let { url ->
        AlertDialog(
            onDismissRequest = { unavailableUrl = null },
            title = { Text(stringResource(R.string.station_link_unavailable)) },
            confirmButton = {
                TextButton(onClick = {
                    onCopy(url)
                    unavailableUrl = null
                }) { Text(stringResource(R.string.copy_link)) }
            },
            dismissButton = {
                TextButton(onClick = { unavailableUrl = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    val id = viewModel.editorId
    val station = stations?.firstOrNull { it.id == id }
    if (id != null && stations != null && (id == 0L || station != null)) {
        key(id) {
            StationEditor(
                station = station,
                loadPreview = loadPreview,
                saving = viewModel.saving,
                saveError = viewModel.saveError,
                onChange = viewModel::clearSaveError,
                onDismiss = viewModel::closeEditor,
                onSave = { url, preview -> viewModel.saveStation(url, preview, onStationSaved) }
            )
        }
    }
}
