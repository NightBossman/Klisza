package pl.nightbosman.klisza.photos

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource as rawStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.ZoneId
import pl.nightbosman.klisza.BenchmarkMediaSetup
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.core.media.ThumbHashPreview

@Composable
fun PhotosTab(state: PhotosState = PhotosState(loading = false), active: Boolean = true,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap? = { null },
    onVisibleItems: (List<String>) -> Unit = {}, onRetry: () -> Unit = {}, density: GridDensity = GridDensity.COLS_4,
    densityEnabled: Boolean = true, onDensityChange: ((GridDensity) -> Unit)? = null, densityWriteFailed: Boolean = false,
    dateHeaders: Boolean = true, canReadMedia: Boolean = true, onGrantAccess: () -> Unit = {},
    indexing: Boolean = false, accessActionFailed: Boolean = false) {
    val calendar = rememberPhotosCalendar(active)
    when {
        !canReadMedia -> PhotosEmptyState(KliszaIcons.Lock, stringResource(
            if (accessActionFailed) R.string.photos_access_failed else R.string.onboarding_media_description),
            stringResource(R.string.onboarding_grant), onGrantAccess, error = accessActionFailed)
        state.failed -> PhotosEmptyState(KliszaIcons.TriangleAlert, stringResource(R.string.photos_read_failed),
            stringResource(R.string.onboarding_retry), onRetry, error = true)
        state.loading -> Box(Modifier.fillMaxSize().testTag("photos_content"), contentAlignment = Alignment.Center) {
            KliszaLoadingIndicator(Modifier.size(48.dp))
        }
        state.items.isEmpty() && indexing -> Column(Modifier.fillMaxSize().testTag("photos_content").padding(KliszaSpacing.screen),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            KliszaLoadingIndicator(Modifier.size(48.dp))
            Spacer(Modifier.height(KliszaSpacing.section))
            Text(stringResource(R.string.photos_indexing), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        }
        state.items.isEmpty() -> PhotosEmptyState(KliszaIcons.Image, stringResource(R.string.photos_empty))
        else -> Column {
            if (densityWriteFailed) Text(stringResource(R.string.grid_density_write_failed),
                Modifier.padding(KliszaSpacing.screen), color = MaterialTheme.colorScheme.error)
            MediaGrid(state.items, active, loadThumbnail, onVisibleItems, density = density,
                densityEnabled = densityEnabled, onDensityChange = onDensityChange, dateHeaders = dateHeaders,
                today = calendar.first, zone = calendar.second)
        }
    }
}

@Composable
fun MediaGrid(items: List<GridMediaItem>, active: Boolean,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onVisibleItems: (List<String>) -> Unit,
    grid: LazyGridState = rememberLazyGridState(), density: GridDensity = GridDensity.COLS_4,
    densityEnabled: Boolean = true, onDensityChange: ((GridDensity) -> Unit)? = null, dateHeaders: Boolean = false,
    today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = active && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    var fastScrolling by remember { mutableStateOf(false) }
    val zoom = rememberGridZoom(grid, items, density, running, densityEnabled && onDensityChange != null && !fastScrolling,
        dateHeaders, zone) { onDensityChange?.invoke(it) }
    val dates = remember(items) { items.map { it.takenAt } }
    val ids = remember(items) { items.map { it.mediaId } }
    val timeline = remember(dates, zoom.density, dateHeaders, zone) {
        if (dateHeaders) PhotosTimeline.create(items, zoom.density, zone) else null
    }
    val positions = remember(ids) { ids.mapIndexed { index, id -> id to index }.toMap() }
    var headerHeights by remember(timeline, androidx.compose.ui.platform.LocalDensity.current) { mutableStateOf(emptyMap<Long, Int>()) }
    val headerStyle = if (zoom.density == GridDensity.COLS_4) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium
    val defaultHeaderHeight = with(androidx.compose.ui.platform.LocalDensity.current) { (headerStyle.lineHeight.toDp() + 24.dp).roundToPx() }
    val densityDescription = stringResource(when (zoom.density) {
        GridDensity.COLS_4 -> R.string.grid_density_4
        GridDensity.COLS_8 -> R.string.grid_density_8
        GridDensity.COLS_12 -> R.string.grid_density_12
    })
    var visible by remember { mutableStateOf(emptySet<String>()) }
    val motion = rememberGridMotion(grid, zoom.density, running && !zoom.pinching && zoom.pending == null && zoom.transition == null)
    val scope = rememberCoroutineScope()
    val load by rememberUpdatedState(loadThumbnail)
    val thumbnails = remember(grid, running, zoom.density, zoom.leadingSlots) { GridThumbnails(scope) { load(it) } }
    val currentItems by rememberUpdatedState(items)
    val currentPositions by rememberUpdatedState(positions)
    val currentTimeline by rememberUpdatedState(timeline)
    val currentMotion by rememberUpdatedState(motion)
    LaunchedEffect(grid, running, zoom.density, zoom.leadingSlots) {
        try {
            if (running) snapshotFlow {
                val indices = grid.layoutInfo.visibleItemsInfo.mapNotNull { currentPositions[it.key] }
                val grouped = currentTimeline
                val ahead = grouped?.prefetch(indices.map { grouped.gridIndex(it) }, currentMotion.direction)
                    ?: gridPrefetch(indices, currentItems.size, zoom.density.columns, currentMotion.direction)
                if (currentMotion.paused || fastScrolling) emptyList<ThumbnailRequest>() to emptyList() else
                    indices.map { currentItems[it].request(context, zoom.density) } to
                    ahead.map { currentItems[it].request(context, zoom.density) }
            }.distinctUntilChanged().collect { (foreground, ahead) -> thumbnails.update(foreground, ahead) }
        } finally { thumbnails.close() }
    }
    val reportVisible by rememberUpdatedState(onVisibleItems)
    LaunchedEffect(grid, running) {
        try {
            if (running) snapshotFlow { grid.layoutInfo.visibleItemsInfo.mapNotNull { (it.key as? String)?.takeIf(currentPositions::containsKey) } }
                .distinctUntilChanged().collect { ids -> visible = ids.toSet(); reportVisible(ids) }
        } finally { visible = emptySet(); reportVisible(emptyList()) }
    }
    Box(Modifier.fillMaxSize().clipToBounds().pointerInput(zoom, running) {
        if (running) detectGridPinch({ zoom.setPinching(it) }, { scale, point -> zoom.request(scale, point) })
    }) {
        LazyVerticalGrid(GridCells.Fixed(zoom.density.columns), Modifier.fillMaxSize().testTag("photos_content")
            .semantics { stateDescription = densityDescription }
            .graphicsLayer {
                zoom.transition?.let { change ->
                    val initial = change.oldEdge.toFloat() / change.newEdge
                    val scale = initial + (1f - initial) * zoom.spatial.value
                    scaleX = scale; scaleY = scale
                    alpha = zoom.effects.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(change.point.x / size.width, change.point.y / size.height)
                } ?: run { scaleX = 1f; scaleY = 1f; alpha = 1f }
            }, state = grid, userScrollEnabled = !zoom.pinching && zoom.transition == null && zoom.pending == null,
            horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (timeline == null) {
                items(zoom.leadingSlots, key = { it }, contentType = { "spacing" }) {
                    Spacer(Modifier.fillMaxWidth().aspectRatio(1f))
                }
                items(items, key = { it.mediaId }, contentType = { "media" }) { item ->
                    GridTile(item, zoom, running && item.mediaId in visible, thumbnails, motion.paused || fastScrolling)
                }
            } else {
                items(timeline.entries.size, key = { index ->
                    val entry = timeline.entries[index]
                    entry.mediaIndex?.let { items[it].mediaId } ?: timeline.groups[entry.groupIndex].key
                }, span = { index -> GridItemSpan(if (timeline.mediaIndex(index) == null) maxLineSpan else 1) },
                    contentType = { index -> if (timeline.mediaIndex(index) == null) "date" else "media" }) { index ->
                    val entry = timeline.entries[index]
                    val item = entry.mediaIndex?.let { items[it] }
                    if (item == null) DateHeaderText(timeline.groups[entry.groupIndex], timeline.header, today) { key, height ->
                        if (height != defaultHeaderHeight && headerHeights[key] != height) headerHeights = headerHeights + (key to height)
                        else if (height == defaultHeaderHeight && key in headerHeights) headerHeights = headerHeights - key
                    } else GridTile(item, zoom, running && item.mediaId in visible, thumbnails, motion.paused || fastScrolling)
                }
            }
        }
        GridZoomOverlay(zoom)
        if (timeline != null) PhotosFastScroll(grid, timeline, zoom.density,
            running && !zoom.pinching && zoom.pending == null && zoom.transition == null,
            fastScrolling, { fastScrolling = it }, headerHeights)
    }
}

@Composable
private fun GridTile(item: GridMediaItem, zoom: GridZoomState, visible: Boolean, thumbnails: GridThumbnails, paused: Boolean) {
    val context = LocalContext.current
    val request = remember(item.mediaId, item.volumeName, item.mediaStoreId, item.path,
        item.generationModified, item.modifiedAtMs, item.sizeBytes, item.mediaType, zoom.density) {
        item.request(context, zoom.density)
    }
    Tile(item, request, visible, thumbnails.bitmaps[request], paused, zoom.bitmaps)
}

@Composable
private fun Tile(item: GridMediaItem, request: ThumbnailRequest, visible: Boolean,
    loaded: Bitmap?, paused: Boolean, displayed: MutableMap<String, Bitmap>) {
    var bitmap by remember(request.copy(density = GridDensity.COLS_4)) { mutableStateOf<Bitmap?>(null) }
    val preview by key(item.thumbHash?.toList()) {
        produceState<Bitmap?>(null, visible) {
            value = if (visible) ThumbHashPreview.load(item.thumbHash) else null
        }
    }
    LaunchedEffect(request, loaded) { if (loaded != null) bitmap = loaded }
    DisposableEffect(item.mediaId, bitmap) {
        bitmap?.let { displayed[item.mediaId] = it }
        onDispose { if (displayed[item.mediaId] === bitmap) displayed.remove(item.mediaId) }
    }
    val type = rawStringResource(if (item.mediaType == MediaType.VIDEO) R.string.media_type_video else R.string.media_type_image)
    val description = rawStringResource(R.string.media_tile_description, type, item.displayName)
    Box(Modifier.fillMaxWidth().aspectRatio(1f).testTag("tile_${item.mediaId}")
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .semantics { contentDescription = description }) {
        val image = if (paused) preview else bitmap ?: preview
        image?.let { Image(it.asImageBitmap(), null,
            Modifier.fillMaxSize().testTag(if (image === preview) "thumbhash_${item.mediaId}" else "thumbnail_${item.mediaId}"),
            contentScale = ContentScale.Crop) }
    }
}

private fun GridMediaItem.request(context: android.content.Context, density: GridDensity) =
    ThumbnailRequest(BenchmarkMediaSetup.thumbnailUri(context, this).toString(), mediaId,
        generationModified, modifiedAtMs, sizeBytes, density, mediaType)
