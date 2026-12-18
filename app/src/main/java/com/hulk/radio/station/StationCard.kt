package com.hulk.radio.station

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hulk.radio.R

@Composable
internal fun StationCard(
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
internal fun StationCover(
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
