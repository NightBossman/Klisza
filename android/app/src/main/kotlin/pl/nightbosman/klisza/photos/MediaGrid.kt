package pl.nightbosman.klisza.photos

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import pl.nightbosman.klisza.albums.galleryUri
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.LocalGalleryBottomPadding
import pl.nightbosman.klisza.navigation.LocalGalleryRevealTopBar
import pl.nightbosman.klisza.navigation.LocalGalleryTopPadding
import pl.nightbosman.klisza.navigation.LocalGalleryVisibleTopInset

@Composable
internal fun PhotosTab(state: PhotosState = PhotosState(loading = false), active: Boolean = true,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap? = { null },
    onVisibleItems: (List<String>) -> Unit = {}, onRetry: () -> Unit = {}, density: GridDensity = GridDensity.COLS_4,
    densityEnabled: Boolean = true, onDensityChange: ((GridDensity) -> Unit)? = null, densityWriteFailed: Boolean = false,
    dateHeaders: Boolean = true, canReadMedia: Boolean = true, onGrantAccess: () -> Unit = {},
    indexing: Boolean = false, accessActionFailed: Boolean = false, sparseBadges: Boolean = false,
    selected: Set<String> = emptySet(), onSelection: ((Set<String>) -> Unit)? = null,
    sortWriteFailed: Boolean = false, onGridPlaced: () -> Unit = {},
    onOpen: ((GridMediaItem, Bitmap?) -> Unit)? = null, viewerAnchor: GridViewerAnchor? = null,
    emptyMessage: Int = R.string.photos_empty, gridTarget: String? = null,
    onGridTargetReached: (String) -> Unit = {}, localUris: Map<String, Uri> = emptyMap(),
    monthTarget: YearMonth? = null, onMonthReached: (YearMonth, Boolean) -> Unit = { _, _ -> },
    peekThumbnail: (ThumbnailRequest) -> Bitmap? = { null },
    peekBestThumbnail: (ThumbnailRequest) -> Bitmap? = peekThumbnail) {
    val calendar = rememberPhotosCalendar(active)
    LaunchedEffect(active, monthTarget, canReadMedia, state.failed, state.loading, state.items.isEmpty(), indexing) {
        if (active && monthTarget != null && canReadMedia && !state.failed && !state.loading && state.items.isEmpty() && !indexing)
            onMonthReached(monthTarget, false)
    }
    when {
        !canReadMedia -> PhotosEmptyState(KliszaIcons.Lock, stringResource(
            if (accessActionFailed) R.string.photos_access_failed else R.string.onboarding_media_description),
            stringResource(R.string.onboarding_grant), onGrantAccess, error = accessActionFailed)
        state.failed -> PhotosEmptyState(KliszaIcons.TriangleAlert, stringResource(R.string.photos_read_failed),
            stringResource(R.string.onboarding_retry), onRetry, error = true)
        state.loading -> Box(Modifier.fillMaxSize().testTag("photos_content"), contentAlignment = Alignment.Center) {
            KliszaLoadingIndicator(Modifier.size(48.dp))
        }
        state.items.isEmpty() && indexing -> Column(Modifier.fillMaxSize().testTag("photos_content")
            .padding(top = LocalGalleryTopPadding.current).padding(KliszaSpacing.screen),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            KliszaLoadingIndicator(Modifier.size(48.dp))
            Spacer(Modifier.height(KliszaSpacing.section))
            Text(stringResource(R.string.photos_indexing), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        }
        state.items.isEmpty() -> PhotosEmptyState(KliszaIcons.Image, stringResource(emptyMessage))
        else -> {
            val hasBanners = sortWriteFailed || densityWriteFailed
            Column(if (hasBanners) Modifier.padding(top = LocalGalleryTopPadding.current) else Modifier) {
                if (sortWriteFailed) Text(stringResource(R.string.sort_write_failed),
                    Modifier.padding(KliszaSpacing.screen), color = MaterialTheme.colorScheme.error)
                if (densityWriteFailed) Text(stringResource(R.string.grid_density_write_failed),
                    Modifier.padding(KliszaSpacing.screen), color = MaterialTheme.colorScheme.error)
                CompositionLocalProvider(LocalGalleryTopPadding provides if (hasBanners) 0.dp else LocalGalleryTopPadding.current) {
                    MediaGrid(state.items, active, loadThumbnail, onVisibleItems, density = density,
                        densityEnabled = densityEnabled, onDensityChange = onDensityChange,
                        dateHeaders = dateHeaders && state.sort.field == SortField.DATE,
                        today = calendar.first, zone = calendar.second, sparseBadges = sparseBadges,
                        selected = selected, onSelection = onSelection, sort = state.sort, onGridPlaced = onGridPlaced,
                        onOpen = onOpen, viewerAnchor = viewerAnchor, gridTarget = gridTarget,
                        onGridTargetReached = onGridTargetReached, localUris = localUris,
                        monthTarget = monthTarget, onMonthReached = onMonthReached,
                        precomputedLayout = state.layout, peekThumbnail = peekThumbnail,
                        peekBestThumbnail = peekBestThumbnail)
                }
            }
        }
    }
}

@Composable
internal fun MediaGrid(items: List<GridMediaItem>, active: Boolean,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onVisibleItems: (List<String>) -> Unit,
    grid: LazyGridState = rememberLazyGridState(), density: GridDensity = GridDensity.COLS_4,
    densityEnabled: Boolean = true, onDensityChange: ((GridDensity) -> Unit)? = null, dateHeaders: Boolean = false,
    today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault(), sparseBadges: Boolean = false,
    selected: Set<String> = emptySet(), onSelection: ((Set<String>) -> Unit)? = null, sort: MediaSort = MediaSort(),
    onGridPlaced: () -> Unit = {}, onOpen: ((GridMediaItem, Bitmap?) -> Unit)? = null,
    viewerAnchor: GridViewerAnchor? = null, gridTarget: String? = null,
    onGridTargetReached: (String) -> Unit = {}, localUris: Map<String, Uri> = emptyMap(),
    monthTarget: YearMonth? = null, onMonthReached: (YearMonth, Boolean) -> Unit = { _, _ -> },
    precomputedLayout: GridLayoutCache? = null, peekThumbnail: (ThumbnailRequest) -> Bitmap? = { null },
    peekBestThumbnail: (ThumbnailRequest) -> Bitmap? = peekThumbnail) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val labels = remember(resources) { TileLabels(resources) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = active && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val positions = precomputedLayout?.positions ?: remember(items) {
        HashMap<String, Int>(items.size * 2).apply {
            for (index in items.indices) this[items[index].mediaId] = index
        }
    }
    val tileSelection = remember { GridTileSelection() }
    tileSelection.selected = selected
    val selection = rememberGridSelection(grid, items, positions, selected, onSelection, running)
    val onSelect: ((String) -> Unit)? = remember(selection, onSelection != null) {
        if (onSelection == null) null else selection::toggle
    }
    var fastScrolling by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val images = remember(scope) { TileImages(scope) }
    val zoom = rememberGridZoom(grid, items, positions, density, running,
        densityEnabled && onDensityChange != null && !fastScrolling && !selection.dragging,
        dateHeaders, zone, images::thumbnail, precomputedLayout) { onDensityChange?.invoke(it) }
    val sortKey = sort.field.name + sort.direction.name
    var appliedSort by rememberSaveable { mutableStateOf(sortKey) }
    LaunchedEffect(sortKey) {
        if (appliedSort != sortKey) {
            zoom.leadingSlots = 0
            grid.requestScrollToItem(0)
            appliedSort = sortKey
        }
    }
    val timeline = if (!dateHeaders) null
        else if (precomputedLayout != null && precomputedLayout.density == zoom.density && precomputedLayout.zone == zone)
            precomputedLayout.timeline
        else zoom.timelineFor(items, zoom.density, zone) ?: run {
            val dates = remember(items) { items.map { it.takenAt } }
            remember(dates, zoom.density, zone) { PhotosTimeline.create(items, zoom.density, zone) }
        }
    val reportTargetReached by rememberUpdatedState(onGridTargetReached)
    LaunchedEffect(running, gridTarget, positions, timeline, zoom.leadingSlots) {
        val index = gridTarget?.let(positions::get)
        if (running && gridTarget != null && index != null) {
            grid.scrollToItem(timeline?.gridIndex(index) ?: index + zoom.leadingSlots)
            tileSelection.highlighted = gridTarget
            reportTargetReached(gridTarget)
        }
    }
    val reportMonthReached by rememberUpdatedState(onMonthReached)
    LaunchedEffect(running, monthTarget, timeline) {
        if (running && monthTarget != null && timeline != null) {
            val group = timeline.groupForMonth(monthTarget)
            if (group != null) grid.scrollToItem(timeline.gridIndex(group.start) - 1)
            reportMonthReached(monthTarget, group?.date?.let(YearMonth::from) == monthTarget)
        }
    }
    LaunchedEffect(tileSelection.highlighted) {
        if (tileSelection.highlighted != null) {
            kotlinx.coroutines.delay(1_200)
            tileSelection.highlighted = null
        }
    }
    var headerHeights by remember(timeline, androidx.compose.ui.platform.LocalDensity.current) { mutableStateOf(emptyMap<Long, Int>()) }
    val headerStyle = if (zoom.density == GridDensity.COLS_4) {
        MaterialTheme.typography.labelLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
    } else MaterialTheme.typography.titleMedium
    val defaultHeaderHeight = with(androidx.compose.ui.platform.LocalDensity.current) { (headerStyle.lineHeight.toDp() + 24.dp).roundToPx() }
    val densityDescription = stringResource(when (zoom.density) {
        GridDensity.COLS_4 -> R.string.grid_density_4
        GridDensity.COLS_8 -> R.string.grid_density_8
        GridDensity.COLS_12 -> R.string.grid_density_12
    })
    val tileBackground = MaterialTheme.colorScheme.surfaceContainer
    val badges = rememberTileBadges(zoom.density)
    // LazyLayout keeps seven deactivated items per content type, while a handle jump replaces the viewport.
    val reusePools = zoom.density.columns * zoom.density.columns * 3 / 7 + 1
    val motionState = rememberGridMotionState(grid, zoom.density, running && !zoom.pinching && zoom.pending == null && zoom.transition == null)
    val load by rememberUpdatedState(loadThumbnail)
    val peekExact by rememberUpdatedState(peekThumbnail)
    val peekDisplay by rememberUpdatedState(peekBestThumbnail)
    val currentLocalUris by rememberUpdatedState(localUris)
    images.peek = remember(images, context, zoom.density) {
        { item -> peekDisplay(item.request(context, zoom.density, currentLocalUris[item.mediaId])) }
    }
    // Keep GridThumbnails alive across running toggles; only clear bitmaps when the grid leaves composition.
    val thumbnails = remember(grid) {
        GridThumbnails(scope, images::publish, { peekExact(it) }) { load(it) }.also { images.thumbnails = it }
    }
    DisposableEffect(grid) {
        onDispose {
            thumbnails.close()
            images.close()
        }
    }
    val currentItems by rememberUpdatedState(items)
    val currentPositions by rememberUpdatedState(positions)
    val currentTimeline by rememberUpdatedState(timeline)
    val currentOnOpen by rememberUpdatedState(onOpen)
    val currentSelectionMode by rememberUpdatedState(selected.isNotEmpty())
    val visibleTopInset = LocalGalleryVisibleTopInset.current
    fun exposedIndices(): List<Int> {
        val info = grid.layoutInfo
        // Exclude tiles completely tucked behind the opaque top bar overlay.
        val threshold = visibleTopInset() - info.beforeContentPadding
        val visible = info.visibleItemsInfo
        val pos = currentPositions
        val result = ArrayList<Int>(visible.size)
        for (i in visible.indices) {
            val item = visible[i]
            if (item.offset.y + item.size.height > threshold) {
                pos[item.key]?.let(result::add)
            }
        }
        return result
    }
    LaunchedEffect(grid, running, zoom.density, zoom.leadingSlots, localUris) {
        try {
            if (running) snapshotFlow {
                val observedMotion = motionState.value
                if (observedMotion.paused || fastScrolling) null
                else Quad(exposedIndices(), observedMotion.direction, currentItems, currentTimeline)
            }.distinctUntilChanged { old, new ->
                old === new || (old != null && new != null && old.direction == new.direction &&
                    old.items === new.items && old.timeline === new.timeline && old.indices == new.indices)
            }.collect { state ->
                if (state == null) thumbnails.pause()
                else {
                    val (indices, direction, snapshot, grouped) = state
                    val ahead = grouped?.prefetch(indices.map { grouped.gridIndex(it) }, direction)
                        ?: gridPrefetch(indices, snapshot.size, zoom.density.columns, direction)
                    fun request(index: Int): ThumbnailRequest {
                        val item = snapshot[index]
                        return item.request(context, zoom.density, currentLocalUris[item.mediaId])
                    }
                    thumbnails.update(indices.map(::request), ahead.map(::request))
                }
            }
        } finally { thumbnails.pause() }
    }
    val reportVisible by rememberUpdatedState(onVisibleItems)
    LaunchedEffect(grid, running) {
        try {
            if (running) snapshotFlow { Triple(exposedIndices(), currentItems, fastScrolling || grid.isScrollInProgress) }
                .distinctUntilChanged { a, b ->
                    a.second === b.second && a.third == b.third && a.first == b.first
                }.collectLatest { (indices, snapshot, scrolling) ->
                    if (!fastScrolling) {
                        val exposed = indices.map { snapshot[it] }
                        images.requestPreviews(exposed)
                        // Defer enrichment visibility updates while flinging to avoid 60 fps main-thread churn at 12 cols.
                        if (scrolling) kotlinx.coroutines.delay(120)
                        reportVisible(exposed.map { it.mediaId })
                    }
                }
        } finally {
            images.close()
            reportVisible(emptyList())
        }
    }
    val topPadding = LocalGalleryTopPadding.current
    val bottomPadding = LocalGalleryBottomPadding.current
    val revealTopBar = LocalGalleryRevealTopBar.current
    val fling = rememberKliszaFlingBehavior()
    LaunchedEffect(grid, running) {
        if (running) snapshotFlow { !grid.canScrollBackward }.distinctUntilChanged().collect { atTop ->
            if (atTop) revealTopBar()
        }
    }
    val tapInteractive = running && !fastScrolling && !zoom.pinching && zoom.pending == null && zoom.transition == null
    Box(Modifier.fillMaxSize().clipToBounds().gridSelection(selection, tapInteractive && onSelection != null)
        .pointerInput(zoom, running) {
        if (running) detectGridPinch({ zoom.setPinching(it) }, { scale, point -> zoom.request(scale, point) })
    }) {
        LazyVerticalGrid(EqualColumns(zoom.density.columns), Modifier.fillMaxSize().testTag("photos_content")
            // One grid-level tap detector avoids 300+ per-tile pointerInput/clickable modifier swaps.
            .pointerInput(grid, tapInteractive) {
                if (!tapInteractive) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.isConsumed || down.position.y < visibleTopInset()) return@awaitEachGesture
                    val up = waitForUpOrCancellation()
                    if (up != null && !up.isConsumed &&
                        up.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis &&
                        (up.position - down.position).getDistance() <= viewConfiguration.touchSlop) {
                        val id = selection.hit(down.position, false) ?: return@awaitEachGesture
                        if (currentSelectionMode) onSelect?.invoke(id)
                        else currentPositions[id]?.let { idx ->
                            val item = currentItems.getOrNull(idx) ?: return@awaitEachGesture
                            currentOnOpen?.invoke(item, images.openingPreview(item))
                        }
                    }
                }
            }
            .onGloballyPositioned {
                viewerAnchor?.update(it, grid)
                if (it.size.height > 0 && grid.layoutInfo.visibleItemsInfo.isNotEmpty()) onGridPlaced()
            }
            .semantics { stateDescription = densityDescription }
            .graphicsLayer {
                zoom.transition?.let { change ->
                    val initial = change.oldEdge.toFloat() / change.newEdge
                    val scale = initial + (1f - initial) * zoom.spatial.value
                    scaleX = scale; scaleY = scale
                    alpha = zoom.effects.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(change.point.x / size.width, change.point.y / size.height)
                } ?: run { scaleX = 1f; scaleY = 1f; alpha = 1f }
            }, state = grid, contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding), flingBehavior = fling,
            userScrollEnabled = !selection.dragging && !zoom.pinching && zoom.transition == null && zoom.pending == null,
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (timeline == null) {
                items(zoom.leadingSlots, key = { it }, contentType = { "spacing" }) {
                    Spacer(Modifier.fillMaxWidth().aspectRatio(1f))
                }
                itemsIndexed(items, key = { _, item -> item.mediaId }, contentType = { index, _ -> index % reusePools }) { _, item ->
                    GridTile(item, images, tileBackground, labels, badges, tileSelection, sparseBadges, onSelect, onOpen)
                }
            } else {
                items(timeline.entries.size, key = { index ->
                    val entry = timeline.entries[index]
                    entry.mediaIndex?.let { items[it].mediaId } ?: timeline.groups[entry.groupIndex].key
                }, span = { index -> GridItemSpan(if (timeline.mediaIndex(index) == null) maxLineSpan else 1) },
                    contentType = { index -> timeline.mediaIndex(index)?.let { it % reusePools } ?: "date" }) { index ->
                    val entry = timeline.entries[index]
                    val item = entry.mediaIndex?.let { items[it] }
                    if (item == null) DateHeaderText(timeline.groups[entry.groupIndex], timeline.header, today,
                        onSelect = if (onSelection == null) null else ({
                            val group = timeline.groups[entry.groupIndex]
                            val ids = items.subList(group.start, group.endExclusive).mapTo(HashSet()) { it.mediaId }
                            selection.group(ids)
                        })) { key, height ->
                        if (height != defaultHeaderHeight && headerHeights[key] != height) headerHeights = headerHeights + (key to height)
                        else if (height == defaultHeaderHeight && key in headerHeights) headerHeights = headerHeights - key
                    } else GridTile(item, images, tileBackground, labels, badges, tileSelection, sparseBadges, onSelect, onOpen)
                }
            }
        }
        GridZoomOverlay(zoom)
        PhotosFastScroll(grid, timeline, zoom.density,
            running && !zoom.pinching && !selection.dragging && zoom.pending == null && zoom.transition == null,
            fastScrolling, { fastScrolling = it }, headerHeights, items, sort.field, zoom.leadingSlots)
    }
}

private data class Quad(val indices: List<Int>, val direction: Int, val items: List<GridMediaItem>,
    val timeline: PhotosTimeline?)

/** Every column gets the same whole-pixel edge; the leftover pixels go to the two outer margins. */
internal class EqualColumns(private val count: Int) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val edge = ((availableSize - spacing * (count - 1)) / count).coerceAtLeast(0)
        return List(count) { edge }
    }
    override fun equals(other: Any?) = other is EqualColumns && other.count == count
    override fun hashCode() = count
}

internal fun GridMediaItem.request(context: android.content.Context, density: GridDensity, uri: Uri? = null,
    coverEdgePx: Int? = null) = ThumbnailRequest((uri ?: galleryUri(context)).toString(), mediaId,
        generationModified, modifiedAtMs, sizeBytes, density, mediaType, coverEdgePx)
