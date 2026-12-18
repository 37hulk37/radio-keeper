package com.hulk.radio.station

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hulk.radio.R
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun StationEditor(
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
