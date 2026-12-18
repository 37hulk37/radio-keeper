package com.hulk.radio.station

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun StationsGrid(
    stations: List<Station>,
    onStationVisible: (Station) -> Unit,
    onOpen: (String) -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()
    Box(modifier.fillMaxWidth()) {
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
                    onStationVisible(station)
                }
                StationCard(
                    station = station,
                    onOpen = { onOpen(station.url) },
                    onEdit = { onEdit(station.id) }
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
        derivedStateOf {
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
