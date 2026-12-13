package com.hulk.radio.station

// import androidx.activity.compose.rememberLauncherForActivityResult
// import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hulk.radio.R
import com.hulk.radio.sync.AppDrawer
import com.hulk.radio.sync.AvatarButton
import com.hulk.radio.sync.SyncScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun StationsScreen(
    viewModel: StationsViewModel,
    onOpen: (String) -> Boolean,
    onCopy: (String) -> Unit,
    loadPreview: suspend (String) -> StationPreview? = StationArtwork::findPreview
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showSync by rememberSaveable { mutableStateOf(false) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawer(
                syncConnected = viewModel.syncFileName != null,
                onOpenSync = {
                    scope.launch { drawerState.close() }
                    showSync = true
                }
            )
        }
    ) {
        if (showSync) {
            SyncScreen(viewModel = viewModel, onBack = { showSync = false })
        } else {
            StationsContent(
                viewModel = viewModel,
                onOpen = onOpen,
                onCopy = onCopy,
                loadPreview = loadPreview,
                onOpenDrawer = { scope.launch { drawerState.open() } }
            )
        }
    }
}

@Composable
private fun StationsContent(
    viewModel: StationsViewModel,
    onOpen: (String) -> Boolean,
    onCopy: (String) -> Unit,
    loadPreview: suspend (String) -> StationPreview?,
    onOpenDrawer: () -> Unit
) {
    val stations = viewModel.stations
    var unavailableUrl by rememberSaveable { mutableStateOf<String?>(null) }

    // val createExport = rememberLauncherForActivityResult(
    //     ActivityResultContracts.CreateDocument("text/plain")
    // ) { destination ->
    //     if (destination != null) viewModel.exportStations(destination)
    // }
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
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvatarButton(onClick = onOpenDrawer)
                Text(
                    stringResource(R.string.stations_title),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineMedium
                )
                Button(
                    onClick = { viewModel.openEditor(0L) },
                    enabled = stations != null
                ) { Text(stringResource(R.string.add_station)) }
            }

            // if (!stations.isNullOrEmpty()) {
            //     TextButton(
            //         onClick = { createExport.launch("apple-radio-stations.txt") },
            //         enabled = !viewModel.exporting,
            //         modifier = Modifier.align(Alignment.End).padding(end = 20.dp)
            //     ) { Text(stringResource(R.string.export_stations)) }
            // }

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
                else -> {
                    val gridState = rememberLazyGridState()
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        LazyVerticalGrid(
                            modifier = Modifier.fillMaxSize(),
                            state = gridState,
                            columns = GridCells.Adaptive(148.dp),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                bottom = GridBottomPadding
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(GridVerticalSpacing)
                        ) {
                            items(stations, key = Station::id) { station ->
                                LaunchedEffect(station.url) {
                                    viewModel.refreshPreviewIfNeeded(station, loadPreview)
                                }
                                StationCard(
                                    station = station,
                                    onOpen = {
                                        if (!onOpen(station.url)) unavailableUrl = station.url
                                    },
                                    onEdit = { viewModel.openEditor(station.id) }
                                )
                            }
                        }
                        Scrollbar(
                            state = gridState,
                            verticalSpacing = GridVerticalSpacing,
                            bottomPadding = GridBottomPadding,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 6.dp)
                        )
                    }
                }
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
                onSave = viewModel::saveStation
            )
        }
    }
}

@Composable
private fun Scrollbar(
    state: LazyGridState,
    verticalSpacing: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val spacingPx = with(density) { verticalSpacing.toPx() }
    val bottomPaddingPx = with(density) { bottomPadding.toPx() }

    val thumb by remember(state, spacingPx, bottomPaddingPx) {
        derivedStateOf<ScrollbarThumb?> {
            if (!state.canScrollBackward && !state.canScrollForward) return@derivedStateOf null
            val layout = state.layoutInfo
            val visible = layout.visibleItemsInfo
            val first = visible.firstOrNull() ?: return@derivedStateOf null

            val columns = visible.count { it.offset.y == first.offset.y }.coerceAtLeast(1)
            val rows = (layout.totalItemsCount + columns - 1) / columns
            val stride = first.size.height + spacingPx
            val contentHeight = rows * stride - spacingPx + bottomPaddingPx
            val viewport = (layout.viewportEndOffset - layout.viewportStartOffset).toFloat()
            val maxScroll = (contentHeight - viewport).coerceAtLeast(1f)
            val scrolled = ((first.index / columns) * stride - first.offset.y - layout.viewportStartOffset)
                .coerceIn(0f, maxScroll)

            ScrollbarThumb(
                progress = scrolled / maxScroll,
                visibleFraction = (viewport / contentHeight).coerceIn(0f, 1f)
            )
        }
    }
    val currentThumb = thumb ?: return

    val alpha by animateFloatAsState(
        targetValue = if (state.isScrollInProgress) 0.85f else 0.35f,
        animationSpec = tween(durationMillis = 250),
        label = "scrollbar-alpha"
    )

    BoxWithConstraints(
        modifier
            .width(4.dp)
            .fillMaxHeight()
            .clearAndSetSemantics {}
    ) {
        val thumbHeight = (maxHeight * minOf(currentThumb.visibleFraction, MaxThumbFraction))
            .coerceIn(MinThumbHeight, maxHeight)
        val thumbOffset = (maxHeight - thumbHeight) * currentThumb.progress
        Box(
            Modifier
                .offset(y = thumbOffset)
                .fillMaxWidth()
                .height(thumbHeight)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha))
        )
    }
}

private data class ScrollbarThumb(val progress: Float, val visibleFraction: Float)

// Насколько длинным может быть ползунок: не больше восьмой части высоты списка.
private const val MaxThumbFraction = 0.08f
private val MinThumbHeight = 32.dp

private val GridVerticalSpacing = 12.dp
private val GridBottomPadding = 24.dp

@Composable
private fun StationCard(
    station: Station,
    onOpen: () -> Unit,
    onEdit: () -> Unit
) {
    val preview = station.preview
    val unknownName = stringResource(R.string.unknown_station)
    val title = station.name
        .ifBlank { preview?.title ?: readableStationName(station.url) }
        .ifBlank { unknownName }

    Card {
        Column(Modifier.clickable(onClick = onOpen)) {
            StationCover(preview)
            Text(
                text = title,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        TextButton(onClick = onEdit, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(stringResource(R.string.edit_station_action))
        }
    }
}

@Composable
private fun StationCover(
    preview: StationPreview?,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    val cover = MaterialTheme.colorScheme.surfaceVariant
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    var imageUrl by remember(preview) { mutableStateOf(preview?.imageUrl) }

    Box(modifier.aspectRatio(1f)) {
        Canvas(Modifier.matchParentSize().background(cover)) {
            val stroke = Stroke(width = 1.5.dp.toPx())
            drawCircle(ink.copy(alpha = 0.24f), size.minDimension * 0.34f, style = stroke)
            drawCircle(ink.copy(alpha = 0.42f), size.minDimension * 0.23f, style = stroke)
            drawCircle(ink.copy(alpha = 0.68f), size.minDimension * 0.12f, style = stroke)
            drawCircle(ink, size.minDimension * 0.035f, Offset(size.width / 2, size.height / 2))
        }
        imageUrl?.let { currentImageUrl ->
            AsyncImage(
                model = currentImageUrl,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                onError = {
                    imageUrl = preview?.fallbackImageUrl?.takeUnless { it == currentImageUrl }
                }
            )
        }
    }
}

@Composable
private fun rememberStationPreview(
    stationUrl: String?,
    loadPreview: suspend (String) -> StationPreview?,
    initial: StationPreview? = null,
    debounce: Duration = Duration.ZERO
): StationPreview? {
    var preview by remember(stationUrl) { mutableStateOf(initial) }
    LaunchedEffect(stationUrl, loadPreview, debounce) {
        if (stationUrl != null) {
            delay(debounce)
            preview = loadPreview(stationUrl)
        }
    }
    return preview
}

@Composable
private fun StationEditor(
    station: Station?,
    loadPreview: suspend (String) -> StationPreview?,
    saving: Boolean,
    saveError: Int?,
    onChange: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, StationPreview?) -> Unit
) {
    var url by rememberSaveable { mutableStateOf(station?.url.orEmpty()) }
    val stationUrl = url.trim().takeIf(::isStationUrl)
    val preview = rememberStationPreview(
        stationUrl = stationUrl,
        loadPreview = loadPreview,
        initial = station?.preview?.takeIf { station.url == stationUrl },
        debounce = 350.milliseconds
    )

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(stringResource(if (station == null) R.string.add_station_title else R.string.edit_station_title))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        onChange()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.station_url)) },
                    placeholder = { Text(EXAMPLE_STATION_URL, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    enabled = !saving,
                    isError = saveError == R.string.invalid_station_url ||
                        saveError == R.string.station_already_saved,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )
                if (stationUrl != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StationCover(preview, Modifier.size(72.dp))
                        preview?.title?.let { title ->
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (saveError != null) {
                    Text(stringResource(saveError), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = { onSave(url, preview) }
            ) { Text(stringResource(R.string.save_station)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
