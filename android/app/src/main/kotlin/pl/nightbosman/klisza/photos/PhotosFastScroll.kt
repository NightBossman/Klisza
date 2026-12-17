package pl.nightbosman.klisza.photos

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.stopScroll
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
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
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaHaptic
import pl.nightbosman.klisza.core.designsystem.LocalKliszaAnimationsEnabled
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.designsystem.rememberKliszaHaptics
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.LocalGalleryTopPadding
import pl.nightbosman.klisza.navigation.LocalGalleryVisibleTopInset
import kotlin.math.ceil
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
    val header = with(units) { ceil((style.lineHeight.toDp() + 24.dp).toPx()).toInt() }
    // Retain PhotosScroll across Viewer opens and pauses instead of rebuilding FloatArrays on resume.
    val metrics = remember(timeline, tile, header, spacing, headerHeights, items.size, density, leadingSlots) {
        PhotosScroll(timeline, tile, header, spacing, headerHeights, items.size, density.columns, leadingSlots)
    }
    val viewport = (viewportMetrics.second - viewportMetrics.third).coerceAtLeast(1)
    val years = remember(metrics, viewport, density) {
        if (density == GridDensity.COLS_12) metrics.years(viewport) else emptyList()
    }
    val fraction = remember(grid, metrics, viewport) {
        derivedStateOf {
            metrics.fraction(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset, viewport)
        }
    }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val displayFraction = remember(fraction) { derivedStateOf { dragFraction ?: fraction.value } }
    val requests = remember(grid) { Channel<Float>(Channel.CONFLATED) }
    val currentMetrics by rememberUpdatedState(metrics)
    val currentViewport by rememberUpdatedState(viewport)
    var shown by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var bubbleShown by remember { mutableStateOf(false) }
    var bubbleFromSeek by remember { mutableStateOf(false) }
    var seek by remember { mutableIntStateOf(0) }
    val scrollable by remember(grid, metrics, viewport) {
        derivedStateOf { metrics.extent(viewport) > 0 && (grid.canScrollBackward || grid.canScrollForward) }
    }
    val currentDragging by rememberUpdatedState(dragging)
    val currentBubbleFromSeek by rememberUpdatedState(bubbleFromSeek)
    val scrollingNow = grid.isScrollInProgress || dragging || focused
    LaunchedEffect(grid, running) {
        if (!running) {
            shown = false; bubbleShown = false; bubbleFromSeek = false; dragFraction = null; onDragging(false)
        } else snapshotFlow {
            val active = grid.isScrollInProgress || currentDragging || focused
            if (active) 0L to true
            else {
                val pos = (grid.firstVisibleItemIndex.toLong() shl 32) or (grid.firstVisibleItemScrollOffset.toLong() and 0xffffffffL)
                (pos xor (seek.toLong() shl 48)) to false
            }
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
            val latest = requests.tryReceive().getOrNull() ?: request
            val target = if (latest >= 1f) PhotosScrollTarget(grid.layoutInfo.totalItemsCount - 1, 0)
                else currentMetrics.target(latest, currentViewport)
            if (target.index >= 0) grid.requestScrollToItem(target.index, target.offset)
            // Pace bursts after dispatching frame 0 so the first jump has zero frame latency.
            withFrameNanos { }
        } else requests.tryReceive()
    }
    DisposableEffect(requests) { onDispose { requests.close(); onDragging(false) } }
    val description = stringResource(R.string.photos_fast_scroll)
    val animations = LocalKliszaAnimationsEnabled.current
    val motion = MaterialTheme.motionScheme
    val haptics = rememberKliszaHaptics()
    val scope = rememberCoroutineScope()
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
    val revealTargetState = rememberUpdatedState(revealTarget)
    val bubbleTargetState = rememberUpdatedState(bubbleTarget)
    val animationsState = rememberUpdatedState(animations)
    val handleMounted by remember { derivedStateOf { reveal.value > 0.004f || revealTargetState.value > 0f } }
    val bubbleMounted by remember { derivedStateOf { bubbleReveal.value > 0.004f || bubbleTargetState.value > 0f } }
    val yearsAlphaVisible by remember { derivedStateOf { bubbleReveal.value < 0.996f } }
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
        val pattern = stringResource(R.string.date_header_month_pattern)
        val undatedLabel = stringResource(R.string.date_header_undated)
        val noDimensions = stringResource(R.string.sort_no_dimensions)
        val noDuration = stringResource(R.string.sort_no_duration)
        val pixelAreaFormat = stringResource(R.string.sort_pixel_area)
        val currentItems by rememberUpdatedState(items)
        val currentTimeline by rememberUpdatedState(timeline)
        val currentSortField by rememberUpdatedState(sortField)
        val currentLeadingSlots by rememberUpdatedState(leadingSlots)
        val readLabel = remember(grid, pattern, undatedLabel, noDimensions, noDuration, pixelAreaFormat) {
            {
                val field = currentSortField
                val tl = currentTimeline
                val index = grid.firstVisibleItemIndex
                if (field != SortField.DATE) {
                    val mediaIdx = tl?.entries?.getOrNull(index)?.let { entry ->
                        entry.mediaIndex ?: tl.groups[entry.groupIndex].start
                    } ?: (index - currentLeadingSlots).coerceAtLeast(0)
                    formatSortBubbleLabel(currentItems.getOrNull(mediaIdx), field, noDimensions, noDuration, pixelAreaFormat)
                } else {
                    val date = tl?.entries?.getOrNull(index)?.let { tl.groups[it.groupIndex].date?.withDayOfMonth(1) }
                    if (date == null) undatedLabel else PolishFormats.dateTitle(pattern, date)
                }
            }
        }
        val maxTopInsetPx = with(units) { LocalGalleryTopPadding.current.roundToPx() }
        val yearsHidden = dragging || bubbleTarget > 0f
        if (density == GridDensity.COLS_12 && years.isNotEmpty() && yearsAlphaVisible && (animations || !yearsHidden)) {
            FastScrollYearMarkers(years, trackSize.height, handleHeightPx, maxTopInsetPx, topInsetPx,
                { reveal.value * (1f - bubbleReveal.value.coerceIn(0f, 1f)) }, yearsHidden)
        }
        if (bubbleMounted) {
            FastScrollBubble(grid, timeline, items, sortField, leadingSlots, readLabel, displayFraction,
                trackSize, handleHeightPx, topInsetPx, { bubbleReveal.value })
        }
        val currentDisplayFraction by rememberUpdatedState(displayFraction)
        val currentTrackSize by rememberUpdatedState(trackSize)
        val semanticLabel = remember(grid, timeline, items, sortField, leadingSlots, readLabel) {
            derivedStateOf { readLabel() }
        }
        val semanticFraction = remember(displayFraction, grid) {
            derivedStateOf {
                val raw = displayFraction.value
                if (grid.isScrollInProgress && !currentDragging && !bubbleFromSeek) {
                    (raw * 100f).roundToInt() / 100f
                } else raw
            }
        }
        var dragGeneration by remember { mutableIntStateOf(0) }
        val pressed = dragging || focused
        Box(Modifier.align(Alignment.TopEnd).offset {
            val topInset = topInsetPx()
            val travel = (trackSize.height - topInset - handleHeightPx).coerceAtLeast(1f)
            IntOffset(0, topInset + (displayFraction.value * travel).roundToInt())
        }.graphicsLayer {
            val progress = reveal.value
            alpha = progress
            translationX = (1f - progress) * (this.size.width * 0.65f)
        }.size(48.dp, HANDLE_TARGET_HEIGHT).testTag("photos_fast_scroll_handle").semantics {
            contentDescription = description
            stateDescription = semanticLabel.value
            progressBarRangeInfo = ProgressBarRangeInfo(semanticFraction.value, 0f..1f)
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
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (revealTargetState.value <= 0f && reveal.value < 0.2f) return@awaitEachGesture
                down.consume()
                val generation = ++dragGeneration
                var position = currentDisplayFraction.value
                dragFraction = position
                haptics.play(KliszaHaptic.SELECTION_TICK)
                onDragging(true)
                scope.launch { grid.stopScroll(MutatePriority.PreventUserInput) }
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val deltaY = change.positionChange().y
                        if (deltaY != 0f) {
                            change.consume()
                            val travel = (currentTrackSize.height - topInsetPx() - handleHeightPx).coerceAtLeast(1f)
                            position = (position + deltaY / travel).coerceIn(0f, 1f)
                            dragFraction = position
                            requests.trySend(position)
                        }
                    }
                } finally {
                    onDragging(false)
                    if (!animationsState.value) dragFraction = null
                    else scope.launch {
                        // Hold dragFraction until the final queued scroll jump lands to avoid a 1-frame snap-back.
                        withFrameNanos { }
                        withFrameNanos { }
                        if (dragGeneration == generation) dragFraction = null
                    }
                }
            }
        }, contentAlignment = Alignment.CenterEnd) {
            FastScrollThumb(pressed, animations, darkTheme)
        }
    }
}

@Composable
private fun BoxScope.FastScrollYearMarkers(years: List<PhotosYearMarker>, trackHeight: Int,
    handleHeightPx: Float, maxTopInsetPx: Int, topInsetPx: () -> Int, readReveal: () -> Float, hidden: Boolean) {
    val units = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val markerHeight = with(units) { (MaterialTheme.typography.labelSmall.lineHeight.toDp() + 8.dp).toPx() }
    val markerGap = with(units) { 4.dp.toPx() }
    val markerSlide = with(units) { 12.dp.toPx() }
    val minTravel = (trackHeight - maxTopInsetPx - handleHeightPx).coerceAtLeast(1f)
    val minMaxTop = (trackHeight - markerHeight).coerceAtLeast(maxTopInsetPx.toFloat())
    val visibleYears = remember(years, minTravel, minMaxTop, maxTopInsetPx, markerHeight, markerGap) {
        var previous = -Float.MAX_VALUE
        years.filter { marker ->
            val top = (maxTopInsetPx + marker.position * minTravel).coerceAtMost(minMaxTop)
            val fits = top - previous >= markerHeight + markerGap
            if (fits) previous = top
            fits
        }
    }
    val semanticsModifier = if (hidden) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier
    visibleYears.forEach { marker ->
        Text(marker.year.toString(), Modifier.align(Alignment.TopEnd)
            .offset {
                val topInset = topInsetPx()
                val travel = (trackHeight - topInset - handleHeightPx).coerceAtLeast(1f)
                val maxMarkerTop = (trackHeight - markerHeight).coerceAtLeast(topInset.toFloat())
                IntOffset(0, (topInset + marker.position * travel).coerceAtMost(maxMarkerTop).roundToInt())
            }
            .graphicsLayer {
                val p = readReveal().coerceIn(0f, 1f)
                alpha = p
                translationX = (1f - p) * markerSlide
            }
            .padding(end = 24.dp).then(semanticsModifier).testTag("photos_year_${marker.year}")
            .background(colors.surfaceContainerHigh.copy(alpha = 0.94f), YearChipShape)
            .border(0.75.dp, colors.outlineVariant.copy(alpha = 0.55f), YearChipShape)
            .padding(horizontal = 6.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall, color = colors.onSurface)
    }
}

@Composable
private fun BoxScope.FastScrollBubble(grid: LazyGridState, timeline: PhotosTimeline?, items: List<GridMediaItem>,
    sortField: SortField, leadingSlots: Int, readLabel: () -> String, fraction: State<Float>,
    trackSize: IntSize, handleHeightPx: Float, topInsetPx: () -> Int, readReveal: () -> Float) {
    val units = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val label by remember(grid, timeline, items, sortField, leadingSlots, readLabel) {
        derivedStateOf { readLabel() }
    }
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
        val progress = readReveal()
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FastScrollThumb(pressed: Boolean, animations: Boolean, darkTheme: Boolean) {
    val units = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val press = remember { Animatable(if (pressed) 1f else 0f) }
    LaunchedEffect(pressed, animations) {
        val target = if (pressed) 1f else 0f
        if (!animations) press.snapTo(target)
        else press.animateTo(target, motion.fastSpatialSpec())
    }
    val passiveSurface = if (darkTheme) colors.surfaceContainerHigh.copy(alpha = 0.94f)
        else colors.surfaceContainerLowest.copy(alpha = 0.94f)
    val activeSurface = colors.primary
    val borderColor = colors.outlineVariant
    val filamentColor = colors.primary
    val chevronColor = colors.onPrimary
    val maxBorderAlpha = if (darkTheme) 0.65f else 0.72f
    val pillPath = remember { Path() }
    val upPath = remember { Path() }
    val downPath = remember { Path() }
    val chevronStroke = remember(units) {
        Stroke(width = with(units) { 1.75.dp.toPx() }, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    val borderStroke = remember(units) { Stroke(width = with(units) { 0.75.dp.toPx() }) }
    Canvas(Modifier.padding(end = 4.dp).layout { measurable, _ ->
        val p = press.value.coerceIn(0f, 1f)
        val w = (PASSIVE_THUMB_WIDTH.toPx() + (ACTIVE_THUMB_WIDTH.toPx() - PASSIVE_THUMB_WIDTH.toPx()) * p).roundToInt()
        val h = (PASSIVE_THUMB_HEIGHT.toPx() + (ACTIVE_THUMB_HEIGHT.toPx() - PASSIVE_THUMB_HEIGHT.toPx()) * p).roundToInt()
        val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
        layout(w, h) { placeable.placeRelative(0, 0) }
    }.graphicsLayer {
        shadowElevation = 3.dp.toPx() + 3.dp.toPx() * press.value.coerceIn(0f, 1f)
        shape = ThumbShadowShape
    }.testTag("photos_fast_scroll_thumb")) {
        val p = press.value.coerceIn(0f, 1f)
        val startR = CornerRadius(26.dp.toPx())
        val endR = CornerRadius((6.dp.toPx() + 4.dp.toPx() * p))
        pillPath.reset()
        pillPath.addRoundRect(RoundRect(0f, 0f, size.width, size.height, startR, endR, endR, startR))
        drawPath(pillPath, lerp(passiveSurface, activeSurface, p))
        val borderAlpha = (1f - p) * maxBorderAlpha
        if (borderAlpha > 0.02f) {
            drawPath(pillPath, borderColor.copy(alpha = borderAlpha), style = borderStroke)
        }
        val cx = size.width / 2f
        val cy = size.height / 2f
        val passiveAlpha = (1f - p).coerceIn(0f, 1f)
        if (passiveAlpha > 0.02f) {
            val barW = 2.75.dp.toPx()
            val barH = 18.dp.toPx()
            drawRoundRect(filamentColor.copy(alpha = passiveAlpha),
                Offset(cx - barW / 2f, cy - barH / 2f), Size(barW, barH),
                CornerRadius(barW / 2f, barW / 2f))
        }
        if (p > 0.02f) {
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
            drawPath(upPath, chevronColor.copy(alpha = p), style = chevronStroke)
            drawPath(downPath, chevronColor.copy(alpha = p), style = chevronStroke)
        }
    }
}

private fun formatSortBubbleLabel(item: GridMediaItem?, field: SortField, noDimensions: String,
    noDuration: String, pixelAreaFormat: String): String = when (field) {
    SortField.NAME -> item?.displayName.orEmpty()
    SortField.SIZE -> item?.sizeBytes?.let { bytes ->
        when {
            bytes >= 1_000_000_000 -> PolishFormats.quantity(bytes / 1_000_000_000.0, "GB")
            bytes >= 1_000_000 -> PolishFormats.quantity(bytes / 1_000_000.0, "MB")
            bytes >= 1_000 -> PolishFormats.quantity(bytes / 1_000.0, "KB")
            else -> PolishFormats.quantity(bytes, "B", 0)
        }
    }.orEmpty()
    SortField.PIXEL_AREA -> if (item == null || item.width <= 0 || item.height <= 0) noDimensions
        else PolishFormats.text(String.format(pixelAreaFormat, PolishFormats.number().format(item.pixelArea)))
    SortField.DURATION -> item?.takeIf { it.mediaType == MediaType.VIDEO }?.durationMs?.takeIf { it >= 0 }
        ?.let(::mediaDuration) ?: noDuration
    SortField.DATE -> ""
}

private val HANDLE_TARGET_HEIGHT = 52.dp
private val PASSIVE_THUMB_WIDTH = 12.dp
private val PASSIVE_THUMB_HEIGHT = 44.dp
private val ACTIVE_THUMB_WIDTH = 22.dp
private val ACTIVE_THUMB_HEIGHT = 52.dp
private val YearChipShape = RoundedCornerShape(10.dp)
private val ThumbShadowShape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp, topEnd = 8.dp, bottomEnd = 8.dp)
private val BubbleShape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 20.dp)
private const val SCROLL_IDLE_HIDE_MS = 900L
private const val SEEK_IDLE_HIDE_MS = 1500L
private const val DRAG_BUBBLE_DISMISS_MS = 150L
