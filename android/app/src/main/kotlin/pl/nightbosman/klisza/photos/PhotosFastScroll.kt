package pl.nightbosman.klisza.photos

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaShapes
import pl.nightbosman.klisza.core.designsystem.LocalKliszaAnimationsEnabled
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*
import kotlin.math.roundToInt

@Composable
internal fun PhotosFastScroll(grid: LazyGridState, timeline: PhotosTimeline?, density: GridDensity,
    running: Boolean, dragging: Boolean, onDragging: (Boolean) -> Unit, headerHeights: Map<Long, Int>,
    items: List<GridMediaItem>, sortField: SortField, leadingSlots: Int) {
    val units = LocalDensity.current
    val hideDelay = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(1500,
        containsText = true, containsControls = true) ?: 1500L
    val viewportSize by remember(grid) { derivedStateOf { grid.layoutInfo.viewportSize } }
    val spacing = with(units) { 2.dp.roundToPx() }
    val width = viewportSize.width
    val tile = ((width - spacing * (density.columns - 1)) / density.columns).coerceAtLeast(1)
    val style = if (timeline?.header == DateHeader.DAY) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium
    val header = with(units) { (style.lineHeight.toDp() + 24.dp).roundToPx() }
    val metrics = remember(timeline, tile, header, spacing, headerHeights, items.size, density, leadingSlots) {
        PhotosScroll(timeline, tile, header, spacing, headerHeights, items.size, density.columns, leadingSlots)
    }
    val viewport = viewportSize.height
    val years = remember(metrics, viewport) { metrics.years(viewport) }
    val fraction = remember(grid, metrics, viewport) { derivedStateOf {
        metrics.fraction(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset, viewport)
    } }
    val requests = remember(grid) { Channel<Float>(Channel.CONFLATED) }
    val currentMetrics by rememberUpdatedState(metrics)
    val currentViewport by rememberUpdatedState(viewport)
    var shown by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var bubble by remember { mutableStateOf(false) }
    var seek by remember { mutableIntStateOf(0) }
    val scrollable by remember(grid, metrics, viewport) { derivedStateOf {
        metrics.extent(viewport) > 0 && (grid.canScrollBackward || grid.canScrollForward)
    } }
    val currentDragging by rememberUpdatedState(dragging)
    LaunchedEffect(grid, running) {
        if (!running) { shown = false; bubble = false; onDragging(false) }
        else snapshotFlow { Triple(grid.firstVisibleItemIndex to grid.firstVisibleItemScrollOffset,
            grid.isScrollInProgress || currentDragging || focused, seek) }.drop(1).collectLatest { event ->
            shown = true
            if (!event.second) { delay(hideDelay); shown = false; bubble = false }
        }
    }
    LaunchedEffect(requests, running) {
        if (running) for (request in requests) {
            withFrameNanos { }
            val latest = requests.tryReceive().getOrNull() ?: request
            val target = if (latest >= 1f) PhotosScrollTarget(grid.layoutInfo.totalItemsCount - 1, 0)
                else currentMetrics.target(latest, currentViewport)
            if (target.index >= 0) grid.requestScrollToItem(target.index, target.offset)
        } else requests.tryReceive()
    }
    DisposableEffect(requests) { onDispose { requests.close(); onDragging(false) } }
    val date by remember(grid, timeline) { derivedStateOf {
        timeline?.entries?.getOrNull(grid.firstVisibleItemIndex)?.let { timeline.groups[it.groupIndex].date?.withDayOfMonth(1) }
    } }
    val currentItems by rememberUpdatedState(items)
    val first by remember(grid, timeline, leadingSlots) { derivedStateOf {
        val index = timeline?.entries?.getOrNull(grid.firstVisibleItemIndex)?.let { entry ->
            entry.mediaIndex ?: timeline.groups[entry.groupIndex].start
        } ?: (grid.firstVisibleItemIndex - leadingSlots).coerceAtLeast(0)
        currentItems.getOrNull(index)
    } }
    val pattern = stringResource(R.string.date_header_month_pattern)
    val label = if (sortField != SortField.DATE) sortBubbleLabel(first, sortField)
        else if (date == null) stringResource(R.string.date_header_undated)
        else remember(pattern, date) { PolishFormats.dateTitle(pattern, requireNotNull(date)) }
    val description = stringResource(R.string.photos_fast_scroll)
    val animations = LocalKliszaAnimationsEnabled.current
    val revealTarget = if (shown || focused) 1f else 0f
    val reveal = remember { Animatable(revealTarget) }
    val revealSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    LaunchedEffect(revealTarget, animations) {
        if (animations) reveal.animateTo(revealTarget, revealSpec) else reveal.snapTo(revealTarget)
    }
    val hidden by remember { derivedStateOf { reveal.value == 0f } }
    if (!running || !scrollable || (revealTarget == 0f && hidden)) return
    BoxWithConstraints(Modifier.fillMaxSize().testTag("photos_fast_scroll_track")) {
        val handleHeight = with(units) { 48.dp.toPx() }
        val travel = (constraints.maxHeight - handleHeight).coerceAtLeast(1f)
        val markerHeight = with(units) { (MaterialTheme.typography.labelSmall.lineHeight.toDp() + 8.dp).toPx() }
        if (density == GridDensity.COLS_12 && !dragging && !bubble) {
            var previous = -Float.MAX_VALUE
            years.forEach { marker ->
                val top = (marker.position * travel).coerceAtMost((constraints.maxHeight - markerHeight).coerceAtLeast(0f))
                if (top - previous >= markerHeight + with(units) { 4.dp.toPx() }) {
                    previous = top
                    Text(marker.year.toString(), Modifier.align(Alignment.TopEnd).offset { IntOffset(0, top.roundToInt()) }
                        .graphicsLayer { alpha = reveal.value }
                        .padding(end = 32.dp).testTag("photos_year_${marker.year}")
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, KliszaShapes.button).padding(4.dp),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        if (dragging || bubble) {
            var bubbleHeight by remember { mutableIntStateOf(0) }
            Surface(Modifier.align(Alignment.TopEnd).offset {
                IntOffset(0, (fraction.value * travel).roundToInt().coerceAtMost((constraints.maxHeight - bubbleHeight).coerceAtLeast(0)))
            }.padding(end = 36.dp).widthIn(max = maxWidth - 52.dp).onSizeChanged { bubbleHeight = it.height }
                .testTag("photos_fast_scroll_bubble"), shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(label, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.titleSmall,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        val currentFraction by rememberUpdatedState(fraction)
        val currentTravel by rememberUpdatedState(travel)
        // The handle slides in from and back out past the right edge instead of popping in and out.
        Box(Modifier.align(Alignment.TopEnd).offset { IntOffset(0, (fraction.value * travel).roundToInt()) }
            .graphicsLayer { translationX = (1f - reveal.value) * this.size.width }.size(48.dp)
            .testTag("photos_fast_scroll_handle").semantics {
                contentDescription = description
                stateDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(fraction.value, 0f..1f)
                setProgress { value ->
                    if (!value.isFinite()) false else {
                        requests.trySend(value); bubble = true; shown = true; seek++; true
                    }
                }
            }.onFocusChanged { focused = it.isFocused }.focusable()
            .pointerInput(grid) {
                var position = 0f
                detectVerticalDragGestures(onDragStart = {
                    position = currentFraction.value; onDragging(true); bubble = true
                }, onDragEnd = { onDragging(false) }, onDragCancel = { onDragging(false) }) { change, delta ->
                    change.consume()
                    position = (position + delta / currentTravel).coerceIn(0f, 1f)
                    requests.trySend(position)
                }
            }, contentAlignment = Alignment.CenterEnd) {
            val pressed = dragging || focused
            Surface(Modifier.padding(end = 4.dp).size(20.dp, 48.dp).testTag("photos_fast_scroll_thumb"), shape = KliszaShapes.button,
                color = if (pressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = if (pressed) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp) {
                Box(contentAlignment = Alignment.Center) {
                    Box(Modifier.size(3.dp, 18.dp).background(
                        if (pressed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        KliszaShapes.button))
                }
            }
        }
    }
}

@Composable
private fun sortBubbleLabel(item: GridMediaItem?, field: SortField): String = when (field) {
    SortField.NAME -> item?.displayName.orEmpty()
    SortField.SIZE -> item?.sizeBytes?.let { bytes ->
        when {
            bytes >= 1_000_000_000 -> PolishFormats.quantity(bytes / 1_000_000_000.0, "GB")
            bytes >= 1_000_000 -> PolishFormats.quantity(bytes / 1_000_000.0, "MB")
            bytes >= 1_000 -> PolishFormats.quantity(bytes / 1_000.0, "KB")
            else -> PolishFormats.quantity(bytes, "B", 0)
        }
    }.orEmpty()
    SortField.PIXEL_AREA -> if (item == null || item.width <= 0 || item.height <= 0) stringResource(R.string.sort_no_dimensions)
        else stringResource(R.string.sort_pixel_area, PolishFormats.number().format(item.pixelArea))
    SortField.DURATION -> item?.takeIf { it.mediaType == MediaType.VIDEO }?.durationMs?.takeIf { it >= 0 }
        ?.let(::mediaDuration) ?: stringResource(R.string.sort_no_duration)
    SortField.DATE -> ""
}
