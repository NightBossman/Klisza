package pl.nightbosman.klisza.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlin.math.ceil

internal data class ScrollbarMetrics(val canScroll: Boolean, val fraction: Float, val thumbFraction: Float)

internal object ScrollbarGeometry {
    private const val MIN_THUMB_FRACTION = 0.08f
    private const val MAX_THUMB_FRACTION = 0.42f

    fun fromScroll(value: Int, maxValue: Int, viewport: Int): ScrollbarMetrics {
        if (maxValue <= 0 || maxValue == Int.MAX_VALUE) return ScrollbarMetrics(false, 0f, 1f)
        val span = viewport.coerceAtLeast(1).toFloat()
        val total = span + maxValue
        val thumb = (span / total).coerceIn(MIN_THUMB_FRACTION, MAX_THUMB_FRACTION)
        val progress = (value.toFloat() / maxValue).coerceIn(0f, 1f)
        return ScrollbarMetrics(true, progress, thumb)
    }

    fun fromIndexed(firstIndex: Int, firstOffset: Int, visibleCount: Int, totalItems: Int,
        averageItemSpan: Float, viewport: Int, columns: Int = 1, canScrollBackward: Boolean = true,
        canScrollForward: Boolean = true): ScrollbarMetrics {
        if (totalItems <= 0 || visibleCount <= 0 || averageItemSpan <= 0f || (!canScrollBackward && !canScrollForward)) {
            return ScrollbarMetrics(false, 0f, 1f)
        }
        val cols = columns.coerceAtLeast(1)
        val totalRows = ceil(totalItems.toFloat() / cols).coerceAtLeast(1f)
        val estimatedTotal = totalRows * averageItemSpan
        val span = viewport.coerceAtLeast(1).toFloat()
        val maxScroll = (estimatedTotal - span).coerceAtLeast(1f)
        val firstRow = firstIndex / cols
        val rawProgress = if (!canScrollBackward) 0f else if (!canScrollForward) 1f
            else ((firstRow * averageItemSpan + firstOffset) / maxScroll).coerceIn(0f, 1f)
        val thumb = (span / estimatedTotal.coerceAtLeast(span)).coerceIn(MIN_THUMB_FRACTION, MAX_THUMB_FRACTION)
        return ScrollbarMetrics(true, rawProgress, thumb)
    }
}

@Composable
fun KliszaVerticalScrollbar(state: ScrollState, modifier: Modifier = Modifier.fillMaxSize(), topInsetPx: () -> Int = { 0 }) {
    val metrics = remember(state) {
        derivedStateOf { ScrollbarGeometry.fromScroll(state.value, state.maxValue, state.viewportSize) }
    }
    KliszaScrollbarOverlay(metrics, isScrolling = { state.isScrollInProgress },
        scrollPosition = { state.value }, topInsetPx = topInsetPx, modifier = modifier)
}

@Composable
fun KliszaVerticalScrollbar(state: LazyListState, modifier: Modifier = Modifier.fillMaxSize(), topInsetPx: () -> Int = { 0 }) {
    val metrics = remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val visible = info.visibleItemsInfo
            val average = if (visible.isEmpty()) 0f
                else visible.sumOf { it.size }.toFloat() / visible.size + info.mainAxisItemSpacing
            val viewport = (info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding).coerceAtLeast(1)
            ScrollbarGeometry.fromIndexed(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset,
                visible.size, info.totalItemsCount, average, viewport, columns = 1,
                canScrollBackward = state.canScrollBackward, canScrollForward = state.canScrollForward)
        }
    }
    KliszaScrollbarOverlay(metrics, isScrolling = { state.isScrollInProgress },
        scrollPosition = { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset },
        topInsetPx = topInsetPx, modifier = modifier)
}

@Composable
fun KliszaVerticalScrollbar(state: LazyGridState, modifier: Modifier = Modifier.fillMaxSize(), topInsetPx: () -> Int = { 0 }) {
    val metrics = remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val visible = info.visibleItemsInfo
            val average = if (visible.isEmpty()) 0f
                else visible.sumOf { it.size.height }.toFloat() / visible.size + info.mainAxisItemSpacing
            val viewport = (info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding).coerceAtLeast(1)
            val cols = info.maxSpan.coerceAtLeast(1)
            ScrollbarGeometry.fromIndexed(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset,
                visible.size, info.totalItemsCount, average, viewport, columns = cols,
                canScrollBackward = state.canScrollBackward, canScrollForward = state.canScrollForward)
        }
    }
    KliszaScrollbarOverlay(metrics, isScrolling = { state.isScrollInProgress },
        scrollPosition = { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset },
        topInsetPx = topInsetPx, modifier = modifier)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KliszaScrollbarOverlay(metrics: androidx.compose.runtime.State<ScrollbarMetrics>,
    isScrolling: () -> Boolean, scrollPosition: () -> Any, topInsetPx: () -> Int, modifier: Modifier) {
    var shown by remember { mutableStateOf(false) }
    val scrollingNow = isScrolling()
    LaunchedEffect(metrics) {
        snapshotFlow {
            val active = isScrolling()
            if (active) 0 to true else scrollPosition() to false
        }.drop(1).collectLatest { (_, active) ->
            shown = true
            if (!active) {
                delay(HIDE_DELAY_MS)
                shown = false
            }
        }
    }
    val animations = LocalKliszaAnimationsEnabled.current
    val motion = MaterialTheme.motionScheme
    val canScroll by remember(metrics) { derivedStateOf { metrics.value.canScroll } }
    val target = if ((scrollingNow || shown) && canScroll) 1f else 0f
    val reveal = remember { Animatable(target) }
    LaunchedEffect(target, animations) {
        if (!animations) reveal.snapTo(target)
        else reveal.animateTo(target, if (target > 0f) motion.fastEffectsSpec() else motion.defaultEffectsSpec())
    }
    val colors = MaterialTheme.colorScheme
    val thumbColor = colors.primary
    val haloColor = colors.surface
    val trackColor = colors.outlineVariant
    // Pure drawBehind keeps the scrollbar mounted with zero subcomposition lag and zero idle draw cost.
    Spacer(modifier.clearAndSetSemantics { hideFromAccessibility() }.drawBehind {
        val progress = reveal.value
        if (progress <= 0.002f) return@drawBehind
        val current = metrics.value
        if (!current.canScroll) return@drawBehind
        val topPadding = topInsetPx().toFloat().coerceAtLeast(0f) + 8.dp.toPx()
        val bottomPadding = 8.dp.toPx()
        val trackHeight = size.height - topPadding - bottomPadding
        if (trackHeight <= 24.dp.toPx()) return@drawBehind
        val thumbWidth = 4.dp.toPx()
        val trackWidth = 2.dp.toPx()
        val rightMargin = 4.dp.toPx()
        val slideOffset = (1f - progress) * (thumbWidth + rightMargin + 2.dp.toPx())
        val thumbLeft = size.width - rightMargin - thumbWidth + slideOffset
        val trackLeft = thumbLeft + (thumbWidth - trackWidth) / 2f
        val trackRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f)
        drawRoundRect(trackColor.copy(alpha = 0.24f * progress), Offset(trackLeft, topPadding),
            Size(trackWidth, trackHeight), trackRadius)
        val minThumb = 32.dp.toPx().coerceAtMost(trackHeight)
        val thumbHeight = (trackHeight * current.thumbFraction).coerceIn(minThumb, trackHeight)
        val travel = (trackHeight - thumbHeight).coerceAtLeast(0f)
        val thumbTop = topPadding + travel * current.fraction
        val thumbRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f)
        drawRoundRect(haloColor.copy(alpha = 0.72f * progress), Offset(thumbLeft, thumbTop),
            Size(thumbWidth, thumbHeight), thumbRadius, style = Stroke(width = 1.5.dp.toPx()))
        drawRoundRect(thumbColor.copy(alpha = 0.82f * progress), Offset(thumbLeft, thumbTop),
            Size(thumbWidth, thumbHeight), thumbRadius)
    })
}

private const val HIDE_DELAY_MS = 850L
