package pl.nightbosman.klisza.photos

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaHaptic
import pl.nightbosman.klisza.core.designsystem.LocalKliszaAnimationsEnabled
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.designsystem.rememberKliszaHaptics
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.LocalGalleryVisibleTopInset
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PhotosFastScroll(grid: LazyGridState, timeline: PhotosTimeline?, density: GridDensity,
    running: Boolean, dragging: Boolean, onDragging: (Boolean) -> Unit, headerHeights: Map<Long, Int>,
    items: List<GridMediaItem>, sortField: SortField, leadingSlots: Int) {
    val units = LocalDensity.current
    val accessibility = LocalAccessibilityManager.current
    val scrollHideDelay = accessibility?.calculateRecommendedTimeoutMillis(SCROLL_IDLE_HIDE_MS,
        containsText = false, containsControls = true) ?: SCROLL_IDLE_HIDE_MS
    val seekHideDelay = accessibility?.calculateRecommendedTimeoutMillis(SEEK_IDLE_HIDE_MS,
        containsText = true, containsControls = true) ?: SEEK_IDLE_HIDE_MS
    val viewportMetrics by remember(grid) {
        derivedStateOf {
            val info = grid.layoutInfo
            Triple(info.viewportSize.width, info.viewportSize.height, info.beforeContentPadding + info.afterContentPadding)
        }
    }
    val spacing = with(units) { 2.dp.roundToPx() }
    val width = viewportMetrics.first
    val tile = ((width - spacing * (density.columns - 1)) / density.columns).coerceAtLeast(1)
    val style = if (timeline?.header == DateHeader.DAY) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium
    val header = with(units) { (style.lineHeight.toDp() + 24.dp).roundToPx() }
    val metrics = remember(running, timeline, tile, header, spacing, headerHeights, items.size, density, leadingSlots) {
        if (!running) null
        else PhotosScroll(timeline, tile, header, spacing, headerHeights, items.size, density.columns, leadingSlots)
    }
    val viewport = (viewportMetrics.second - viewportMetrics.third).coerceAtLeast(1)
    val years = remember(metrics, viewport, density) {
        if (density == GridDensity.COLS_12 && metrics != null) metrics.years(viewport) else emptyList()
    }
    val fraction = remember(grid, metrics, viewport) {
        derivedStateOf {
            metrics?.fraction(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset, viewport) ?: 0f
        }
    }
    val requests = remember(grid) { Channel<Float>(Channel.CONFLATED) }
    val currentMetrics by rememberUpdatedState(metrics)
    val currentViewport by rememberUpdatedState(viewport)
    var shown by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var bubbleShown by remember { mutableStateOf(false) }
    var bubbleFromSeek by remember { mutableStateOf(false) }
    var seek by remember { mutableIntStateOf(0) }
    val scrollable by remember(grid, metrics, viewport) {
        derivedStateOf { metrics != null && metrics.extent(viewport) > 0 && (grid.canScrollBackward || grid.canScrollForward) }
    }
    val currentDragging by rememberUpdatedState(dragging)
    val currentBubbleFromSeek by rememberUpdatedState(bubbleFromSeek)
    val scrollingNow = grid.isScrollInProgress || dragging || focused
    LaunchedEffect(grid, running) {
        if (!running) { shown = false; bubbleShown = false; bubbleFromSeek = false; onDragging(false) }
        else snapshotFlow {
            val active = grid.isScrollInProgress || currentDragging || focused
            val pos = (grid.firstVisibleItemIndex.toLong() shl 32) or (grid.firstVisibleItemScrollOffset.toLong() and 0xffffffffL)
            (pos xor (seek.toLong() shl 48)) to active
        }.drop(1).collectLatest { (_, active) ->
            shown = true
            if (!active) {
                delay(if (currentBubbleFromSeek) seekHideDelay else scrollHideDelay)
                shown = false
                bubbleShown = false
                bubbleFromSeek = false
            }
        }
    }
    LaunchedEffect(dragging, running) {
        if (!running) bubbleShown = false
        else if (dragging) { bubbleFromSeek = false; bubbleShown = true }
        else if (bubbleShown && !bubbleFromSeek) {
            delay(DRAG_BUBBLE_DISMISS_MS)
            bubbleShown = false
        }
    }
    LaunchedEffect(requests, running) {
        if (running) for (request in requests) {
            withFrameNanos { }
            val latest = requests.tryReceive().getOrNull() ?: request
            val target = if (latest >= 1f) PhotosScrollTarget(grid.layoutInfo.totalItemsCount - 1, 0)
                else currentMetrics?.target(latest, currentViewport) ?: PhotosScrollTarget(-1, 0)
            if (target.index >= 0) grid.requestScrollToItem(target.index, target.offset)
        } else requests.tryReceive()
    }
    DisposableEffect(requests) { onDispose { requests.close(); onDragging(false) } }
    val description = stringResource(R.string.photos_fast_scroll)
    val animations = LocalKliszaAnimationsEnabled.current
    val motion = MaterialTheme.motionScheme
    val haptics = rememberKliszaHaptics()
    val revealTarget = if (running && scrollable && (scrollingNow || shown)) 1f else 0f
    val reveal = remember { Animatable(revealTarget) }
    LaunchedEffect(revealTarget, animations) {
        if (!animations) reveal.snapTo(revealTarget)
        else reveal.animateTo(revealTarget, if (revealTarget > 0f) motion.fastEffectsSpec() else motion.defaultEffectsSpec())
    }
    val bubbleTarget = if (running && scrollable && (dragging || bubbleShown)) 1f else 0f
    val bubbleReveal = remember { Animatable(bubbleTarget) }
    LaunchedEffect(bubbleTarget, animations) {
        if (!animations) bubbleReveal.snapTo(bubbleTarget)
        else bubbleReveal.animateTo(bubbleTarget, if (bubbleTarget > 0f) motion.fastEffectsSpec() else motion.defaultEffectsSpec())
    }
    if (!running || !scrollable) return
    val topInsetPx = LocalGalleryVisibleTopInset.current
    val colors = MaterialTheme.colorScheme
    val darkTheme = colors.surface.luminance() < 0.5f
    var trackSize by remember { mutableStateOf(IntSize.Zero) }
    val handleHeightPx = with(units) { HANDLE_TARGET_HEIGHT.toPx() }
    val handleMounted by remember { derivedStateOf { reveal.value > 0.004f || revealTarget > 0f } }
    val bubbleMounted by remember { derivedStateOf { bubbleReveal.value > 0.004f || bubbleTarget > 0f } }
    // Keep the track container mounted while scrollable to eliminate BoxWithConstraints cold-show lag.
    Box(Modifier.fillMaxSize().onSizeChanged { trackSize = it }.testTag("photos_fast_scroll_track").drawBehind {
        val alpha = reveal.value
        if (alpha <= 0.004f) return@drawBehind
        val top = topInsetPx().toFloat().coerceAtLeast(0f) + 12.dp.toPx()
        val railHeight = size.height - top - 12.dp.toPx()
        if (railHeight <= 24.dp.toPx()) return@drawBehind
        val railWidth = 2.dp.toPx()
        val slide = (1f - alpha) * 16.dp.toPx()
        val railLeft = size.width - 10.dp.toPx() - railWidth / 2f + slide
        drawRoundRect(colors.outlineVariant.copy(alpha = 0.28f * alpha), Offset(railLeft, top),
            Size(railWidth, railHeight), CornerRadius(railWidth / 2f, railWidth / 2f))
    }) {
        if (!handleMounted || trackSize.height <= 0) return@Box
        val date by remember(grid, timeline) {
            derivedStateOf {
                timeline?.entries?.getOrNull(grid.firstVisibleItemIndex)?.let { timeline.groups[it.groupIndex].date?.withDayOfMonth(1) }
            }
        }
        val currentItems by rememberUpdatedState(items)
        val first by remember(grid, timeline, leadingSlots) {
            derivedStateOf {
                val index = timeline?.entries?.getOrNull(grid.firstVisibleItemIndex)?.let { entry ->
                    entry.mediaIndex ?: timeline.groups[entry.groupIndex].start
                } ?: (grid.firstVisibleItemIndex - leadingSlots).coerceAtLeast(0)
                currentItems.getOrNull(index)
            }
        }
        val pattern = stringResource(R.string.date_header_month_pattern)
        val label = if (sortField != SortField.DATE) sortBubbleLabel(first, sortField)
            else if (date == null) stringResource(R.string.date_header_undated)
            else remember(pattern, date) { PolishFormats.dateTitle(pattern, requireNotNull(date)) }
        val markerHeight = with(units) { (MaterialTheme.typography.labelSmall.lineHeight.toDp() + 8.dp).toPx() }
        val markerGap = with(units) { 4.dp.toPx() }
        val markerSlide = with(units) { 12.dp.toPx() }
        if (density == GridDensity.COLS_12 && !dragging && !bubbleMounted) {
            val topInset = topInsetPx()
            val travel = (trackSize.height - topInset - handleHeightPx).coerceAtLeast(1f)
            val maxMarkerTop = (trackSize.height - markerHeight).coerceAtLeast(topInset.toFloat())
            var previous = -Float.MAX_VALUE
            years.forEach { marker ->
                val top = (topInset + marker.position * travel).coerceAtMost(maxMarkerTop)
                if (top - previous >= markerHeight + markerGap) {
                    previous = top
                    Text(marker.year.toString(), Modifier.align(Alignment.TopEnd)
                        .offset { IntOffset(0, top.roundToInt()) }
                        .graphicsLayer {
                            alpha = reveal.value
                            translationX = (1f - reveal.value) * markerSlide
                        }
                        .padding(end = 24.dp).testTag("photos_year_${marker.year}")
                        .background(colors.surfaceContainerHigh.copy(alpha = 0.94f), YearChipShape)
                        .border(0.75.dp, colors.outlineVariant.copy(alpha = 0.55f), YearChipShape)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurface)
                }
            }
        }
        if (bubbleMounted) {
            var bubbleHeight by remember { mutableIntStateOf(0) }
            val maxBubbleWidth = with(units) { (trackSize.width.toDp() - 52.dp).coerceAtLeast(96.dp) }
            val bubbleSlide = with(units) { 10.dp.toPx() }
            val accentColor = colors.primary
            Surface(Modifier.align(Alignment.TopEnd).offset {
                val topInset = topInsetPx()
                val travel = (trackSize.height - topInset - handleHeightPx).coerceAtLeast(1f)
                val centered = topInset + (fraction.value * travel).roundToInt() + (handleHeightPx.roundToInt() - bubbleHeight) / 2
                IntOffset(0, centered.coerceIn(topInset, (trackSize.height - bubbleHeight).coerceAtLeast(topInset)))
            }.graphicsLayer {
                val progress = bubbleReveal.value
                alpha = progress
                val scale = 0.92f + 0.08f * progress
                scaleX = scale; scaleY = scale
                translationX = (1f - progress) * bubbleSlide
                transformOrigin = TransformOrigin(1f, 0.5f)
            }.padding(end = 36.dp).widthIn(max = maxBubbleWidth).onSizeChanged { bubbleHeight = it.height }
                .testTag("photos_fast_scroll_bubble"), shape = BubbleShape,
                color = colors.surfaceContainerHigh,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)), shadowElevation = 4.dp) {
                // Draw the accent strip behind the text so the bubble keeps one semantic child for tests and TalkBack.
                Text(label, Modifier.drawBehind {
                    val barWidth = 3.dp.toPx()
                    val barHeight = (size.height - 16.dp.toPx()).coerceIn(14.dp.toPx(), 24.dp.toPx())
                    val barLeft = size.width - 7.dp.toPx() - barWidth
                    val barTop = (size.height - barHeight) / 2f
                    drawRoundRect(accentColor, Offset(barLeft, barTop), Size(barWidth, barHeight),
                        CornerRadius(barWidth / 2f, barWidth / 2f))
                }.padding(start = 16.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
                    style = MaterialTheme.typography.titleSmall, color = colors.onSurface,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        val currentFraction by rememberUpdatedState(fraction)
        val pressed = dragging || focused
        val spatialDp = if (animations) motion.fastSpatialSpec<androidx.compose.ui.unit.Dp>() else snap()
        val spatialFloat = if (animations) motion.fastSpatialSpec<Float>() else snap()
        val effectColor = if (animations) motion.fastEffectsSpec<androidx.compose.ui.graphics.Color>() else snap()
        val thumbWidth by animateDpAsState(if (pressed) ACTIVE_THUMB_WIDTH else PASSIVE_THUMB_WIDTH, spatialDp, label = "thumbW")
        val thumbHeight by animateDpAsState(if (pressed) ACTIVE_THUMB_HEIGHT else PASSIVE_THUMB_HEIGHT, spatialDp, label = "thumbH")
        val endCorner by animateDpAsState(if (pressed) 10.dp else 6.dp, spatialDp, label = "thumbEndCorner")
        val pressProgress by animateFloatAsState(if (pressed) 1f else 0f, spatialFloat, label = "thumbPress")
        val passiveSurface = if (darkTheme) colors.surfaceContainerHigh.copy(alpha = 0.94f)
            else colors.surfaceContainerLowest.copy(alpha = 0.94f)
        val thumbColor by animateColorAsState(if (pressed) colors.primary else passiveSurface, effectColor, label = "thumbColor")
        val borderAlpha = (1f - pressProgress) * if (darkTheme) 0.65f else 0.72f
        val thumbShape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp, topEnd = endCorner, bottomEnd = endCorner)
        Box(Modifier.align(Alignment.TopEnd).offset {
            val topInset = topInsetPx()
            val travel = (trackSize.height - topInset - handleHeightPx).coerceAtLeast(1f)
            IntOffset(0, topInset + (fraction.value * travel).roundToInt())
        }.graphicsLayer {
            val progress = reveal.value
            alpha = progress
            translationX = (1f - progress) * (this.size.width * 0.65f)
        }.size(48.dp, HANDLE_TARGET_HEIGHT).testTag("photos_fast_scroll_handle").semantics {
            contentDescription = description
            stateDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(fraction.value, 0f..1f)
            setProgress { value ->
                if (!value.isFinite()) false else {
                    requests.trySend(value)
                    bubbleFromSeek = true
                    bubbleShown = true
                    shown = true
                    seek++
                    true
                }
            }
        }.onFocusChanged { focused = it.isFocused }.focusable().pointerInput(grid) {
            var position = 0f
            detectVerticalDragGestures(onDragStart = {
                position = currentFraction.value
                haptics.play(KliszaHaptic.SELECTION_TICK)
                onDragging(true)
            }, onDragEnd = { onDragging(false) }, onDragCancel = { onDragging(false) }) { change, delta ->
                change.consume()
                val travel = (trackSize.height - topInsetPx() - handleHeightPx).coerceAtLeast(1f)
                position = (position + delta / travel).coerceIn(0f, 1f)
                requests.trySend(position)
            }
        }, contentAlignment = Alignment.CenterEnd) {
            val filamentColor = colors.primary
            val chevronColor = colors.onPrimary
            val upPath = remember { Path() }
            val downPath = remember { Path() }
            val chevronStroke = remember(units) {
                Stroke(width = with(units) { 1.75.dp.toPx() }, cap = StrokeCap.Round, join = StrokeJoin.Round)
            }
            Surface(Modifier.padding(end = 4.dp).size(thumbWidth, thumbHeight).testTag("photos_fast_scroll_thumb"),
                shape = thumbShape, color = thumbColor,
                border = if (borderAlpha > 0.02f) BorderStroke(0.75.dp, colors.outlineVariant.copy(alpha = borderAlpha)) else null,
                shadowElevation = if (pressed) 6.dp else 3.dp) {
                Canvas(Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val passiveAlpha = (1f - pressProgress).coerceIn(0f, 1f)
                    if (passiveAlpha > 0.02f) {
                        val barW = 2.75.dp.toPx()
                        val barH = 18.dp.toPx()
                        drawRoundRect(filamentColor.copy(alpha = passiveAlpha),
                            Offset(cx - barW / 2f, cy - barH / 2f), Size(barW, barH),
                            CornerRadius(barW / 2f, barW / 2f))
                    }
                    if (pressProgress > 0.02f) {
                        val half = 3.2.dp.toPx()
                        val tip = 2.6.dp.toPx()
                        val spread = 4.2.dp.toPx()
                        upPath.reset()
                        upPath.moveTo(cx - half, cy - spread + tip)
                        upPath.lineTo(cx, cy - spread)
                        upPath.lineTo(cx + half, cy - spread + tip)
                        downPath.reset()
                        downPath.moveTo(cx - half, cy + spread - tip)
                        downPath.lineTo(cx, cy + spread)
                        downPath.lineTo(cx + half, cy + spread - tip)
                        drawPath(upPath, chevronColor.copy(alpha = pressProgress), style = chevronStroke)
                        drawPath(downPath, chevronColor.copy(alpha = pressProgress), style = chevronStroke)
                    }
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

private val HANDLE_TARGET_HEIGHT = 52.dp
private val PASSIVE_THUMB_WIDTH = 12.dp
private val PASSIVE_THUMB_HEIGHT = 44.dp
private val ACTIVE_THUMB_WIDTH = 22.dp
private val ACTIVE_THUMB_HEIGHT = 52.dp
private val YearChipShape = RoundedCornerShape(10.dp)
private val BubbleShape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 20.dp)
private const val SCROLL_IDLE_HIDE_MS = 900L
private const val SEEK_IDLE_HIDE_MS = 1500L
private const val DRAG_BUBBLE_DISMISS_MS = 150L
