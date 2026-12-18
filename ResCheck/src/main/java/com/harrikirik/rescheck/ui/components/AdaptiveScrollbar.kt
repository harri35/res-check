package com.harrikirik.rescheck.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

/**
 * Lightweight, mouse/trackpad-friendly vertical scrollbar rendered while scrolling or hovering.
 * Scroll position is read inside the draw phase to avoid per-frame recompositions during flings.
 */
@Composable
fun AdaptiveVerticalScrollbar(
    scrollableState: ScrollableState,
    modifier: Modifier = Modifier,
    isHovered: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val isScrolling by remember(scrollableState) {
        derivedStateOf { scrollableState.isScrollInProgress }
    }
    val alpha by animateFloatAsState(
        targetValue = if (isScrolling || isHovered) ACTIVE_ALPHA else IDLE_ALPHA,
        animationSpec = tween(durationMillis = FADE_DURATION_MS),
        label = "scrollbarAlpha",
    )
    val baseColor = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(
        modifier = modifier
            .fillMaxHeight()
            .width(SCROLLBAR_AREA_WIDTH),
    ) {
        val metrics = computeScrollMetrics(scrollableState) ?: return@Canvas
        val topPx = contentPadding.calculateTopPadding().toPx()
        val bottomPx = contentPadding.calculateBottomPadding().toPx()
        val trackHeight = size.height - topPx - bottomPx
        if (trackHeight <= MIN_TRACK_PX) {
            return@Canvas
        }
        val minThumb = MIN_THUMB_DP.toPx().coerceAtMost(trackHeight)
        val thumbHeight = (trackHeight * metrics.visibleFraction).coerceIn(minThumb, trackHeight)
        val availableTravel = (trackHeight - thumbHeight).coerceAtLeast(0f)
        val thumbTop = topPx + availableTravel * metrics.scrollFraction
        val thumbWidth = THUMB_WIDTH.toPx()
        val xOffset = (size.width - thumbWidth) / 2f

        drawRoundRect(
            color = baseColor.copy(alpha = alpha),
            topLeft = Offset(xOffset, thumbTop),
            size = Size(thumbWidth, thumbHeight),
            cornerRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f),
        )
    }
}

private data class ScrollMetrics(val visibleFraction: Float, val scrollFraction: Float)

private fun computeScrollMetrics(state: ScrollableState): ScrollMetrics? = when (state) {
    is LazyListState -> computeLazyListMetrics(state)
    is LazyGridState -> computeLazyGridMetrics(state)
    is ScrollState -> computeScrollStateMetrics(state)
    else -> null
}

private fun computeLazyListMetrics(state: LazyListState): ScrollMetrics? {
    val layoutInfo = state.layoutInfo
    val totalCount = layoutInfo.totalItemsCount
    val visibleItems = layoutInfo.visibleItemsInfo
    if (totalCount == 0 || visibleItems.isEmpty() || visibleItems.size >= totalCount) {
        return null
    }
    val visibleFraction = (visibleItems.size.toFloat() / totalCount.toFloat()).coerceIn(MIN_FRACTION, MAX_FRACTION)
    val maxFirstIndex = (totalCount - visibleItems.size).coerceAtLeast(1)
    val scrollFraction = (state.firstVisibleItemIndex.toFloat() / maxFirstIndex.toFloat()).coerceIn(0f, 1f)
    return ScrollMetrics(visibleFraction, scrollFraction)
}

private fun computeLazyGridMetrics(state: LazyGridState): ScrollMetrics? {
    val layoutInfo = state.layoutInfo
    val totalCount = layoutInfo.totalItemsCount
    val visibleItems = layoutInfo.visibleItemsInfo
    if (totalCount == 0 || visibleItems.isEmpty() || visibleItems.size >= totalCount) {
        return null
    }
    val visibleFraction = (visibleItems.size.toFloat() / totalCount.toFloat()).coerceIn(MIN_FRACTION, MAX_FRACTION)
    val maxFirstIndex = (totalCount - visibleItems.size).coerceAtLeast(1)
    val scrollFraction = (state.firstVisibleItemIndex.toFloat() / maxFirstIndex.toFloat()).coerceIn(0f, 1f)
    return ScrollMetrics(visibleFraction, scrollFraction)
}

private fun computeScrollStateMetrics(state: ScrollState): ScrollMetrics? {
    if (state.maxValue <= 0 || state.viewportSize <= 0) {
        return null
    }
    val total = state.maxValue + state.viewportSize
    val visibleFraction = (state.viewportSize.toFloat() / total.toFloat()).coerceIn(MIN_FRACTION, MAX_FRACTION)
    val scrollFraction = (state.value.toFloat() / state.maxValue.toFloat()).coerceIn(0f, 1f)
    return ScrollMetrics(visibleFraction, scrollFraction)
}

private val SCROLLBAR_AREA_WIDTH = 10.dp
private val THUMB_WIDTH = 4.dp
private val MIN_THUMB_DP = 32.dp
private const val ACTIVE_ALPHA = 0.65f
private const val IDLE_ALPHA = 0.2f
private const val FADE_DURATION_MS = 200
private const val MIN_TRACK_PX = 1f
private const val MIN_FRACTION = 0.08f
private const val MAX_FRACTION = 0.9f
