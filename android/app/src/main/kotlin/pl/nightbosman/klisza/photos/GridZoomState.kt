package pl.nightbosman.klisza.photos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import kotlin.math.abs
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.model.*

internal class GridZoomState(initial: GridDensity, slots: Int = 0) {
    var density by mutableStateOf(initial)
    var leadingSlots by mutableIntStateOf(slots)
    var pinching by mutableStateOf(false)
    var liveScale by mutableFloatStateOf(1f)
    var livePivot by mutableStateOf(Offset.Unspecified)
    var liveScaleReturn: Job? = null
    var pending by mutableStateOf<GridZoomChange?>(null)
    var transition by mutableStateOf<GridZoomChange?>(null)
    private var cachedTimeline: Triple<List<GridMediaItem>, Pair<GridDensity, ZoneId>, PhotosTimeline>? = null
    val spatial = Animatable(1f)
    val effects = Animatable(1f)
    var request: (Float, Offset) -> Boolean = { _, _ -> false }
    var setPinching: (Boolean) -> Unit = {}
    var updateLiveScale: (Float, Offset) -> Unit = { _, _ -> }

    fun cacheTimeline(items: List<GridMediaItem>, density: GridDensity, zone: ZoneId, timeline: PhotosTimeline) {
        cachedTimeline = Triple(items, density to zone, timeline)
    }

    fun timelineFor(items: List<GridMediaItem>, density: GridDensity, zone: ZoneId): PhotosTimeline? {
        val entry = cachedTimeline ?: return null
        return if (entry.first === items && entry.second.first == density && entry.second.second == zone) entry.third else null
    }

    companion object {
        val Saver = listSaver<GridZoomState, Any>(save = { listOf(it.density.name, it.leadingSlots) },
            restore = { GridZoomState(GridDensity.valueOf(it[0] as String), it[1] as Int) })
    }
}

internal data class GridZoomChange(val target: GridDensity, val anchor: String, val point: Offset,
    val fractionY: Float, val oldEdge: Int, val tiles: List<GridZoomTile>, val newEdge: Int = oldEdge,
    val startScale: Float = 1f)
internal data class GridZoomTile(val offset: IntOffset, val size: IntSize, val image: ImageBitmap?)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun rememberGridZoom(grid: LazyGridState, items: List<GridMediaItem>, positions: Map<String, Int>,
    density: GridDensity, running: Boolean, enabled: Boolean, dateHeaders: Boolean, zone: ZoneId,
    thumbnail: (String) -> ImageBitmap?, precomputedLayout: GridLayoutCache? = null,
    densityWriteFailed: Boolean = false, onDensityChange: (GridDensity) -> Unit): GridZoomState {
    val zoom = rememberSaveable(saver = GridZoomState.Saver) { GridZoomState(density) }
    val scope = rememberCoroutineScope()
    val gap = with(LocalDensity.current) { 2.dp.roundToPx() }
    val animations = LocalKliszaAnimationsEnabled.current
    val haptics = rememberKliszaHaptics()
    SideEffect {
        zoom.setPinching = { pinching ->
            zoom.pinching = pinching
            if (pinching) {
                zoom.liveScaleReturn?.cancel()
                scope.launch { grid.stopScroll(MutatePriority.PreventUserInput) }
            } else if (zoom.pending == null && zoom.transition == null) {
                zoom.liveScaleReturn?.cancel()
                if (animations && abs(zoom.liveScale - 1f) > 0.001f) {
                    val start = zoom.liveScale
                    zoom.liveScaleReturn = scope.launch {
                        animate(start, 1f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 1200f, visibilityThreshold = 0.001f)) { value, _ ->
                            zoom.liveScale = value
                        }
                        zoom.liveScale = 1f
                        zoom.livePivot = Offset.Unspecified
                    }
                } else {
                    zoom.liveScale = 1f
                    zoom.livePivot = Offset.Unspecified
                }
            }
        }
        zoom.updateLiveScale = { scale, point ->
            if (running && enabled && zoom.pending == null && zoom.transition == null && animations) {
                zoom.liveScaleReturn?.cancel()
                val damped = (1f + (scale - 1f) * 0.25f).coerceIn(0.92f, 1.08f)
                zoom.liveScale = damped
                zoom.livePivot = point
            }
        }
        zoom.request = request@{ scale, point ->
            if (!running || !enabled || zoom.pending != null || zoom.transition != null) return@request false
            val target = GridZoom.target(zoom.density, scale) ?: return@request false
            val topPad = grid.layoutInfo.beforeContentPadding
            val tiles = grid.layoutInfo.visibleItemsInfo.filter { it.key is String }
            val anchor = tiles.minByOrNull { tile ->
                val dx = maxOf(tile.offset.x - point.x, 0f, point.x - tile.offset.x - tile.size.width)
                val dy = maxOf(tile.offset.y + topPad - point.y, 0f, point.y - (tile.offset.y + topPad) - tile.size.height)
                dx * dx + dy * dy
            } ?: return@request false
            // Keep liveScale active until the density reflow transition takes over so the pinch does not snap back.
            val carryScale = zoom.liveScale
            zoom.liveScaleReturn?.cancel()
            haptics.play(KliszaHaptic.GRID_DENSITY)
            zoom.pending = GridZoomChange(target, anchor.key as String, point,
                ((point.y - (anchor.offset.y + topPad)) / anchor.size.height).coerceIn(0f, 1f), anchor.size.width,
                tiles.map { GridZoomTile(IntOffset(it.offset.x, it.offset.y + topPad), it.size, thumbnail(it.key as String)) },
                startScale = carryScale)
            onDensityChange(target)
            true
        }
    }
    LaunchedEffect(density) {
        if (density == zoom.density) return@LaunchedEffect
        val gesture = zoom.pending?.takeIf { it.target == density }
        val topPad = grid.layoutInfo.beforeContentPadding
        val tiles = grid.layoutInfo.visibleItemsInfo.filter { it.key is String }
        val change = gesture ?: tiles.firstOrNull()?.let { anchor ->
            GridZoomChange(density, anchor.key as String, Offset(anchor.offset.x.toFloat(), (anchor.offset.y + topPad).toFloat()),
                0f, anchor.size.width,
                tiles.map { GridZoomTile(IntOffset(it.offset.x, it.offset.y + topPad), it.size, thumbnail(it.key as String)) })
        }
        val index = change?.let { value -> positions[value.anchor] } ?: -1
        if (change != null && index >= 0 && grid.layoutInfo.viewportSize.width > gap * (density.columns - 1)) {
            val timeline = if (!dateHeaders) null
                else precomputedLayout?.takeIf { it.density == density && it.zone == zone }?.timeline
                    ?: zoom.timelineFor(items, density, zone)
                    ?: (if (items.size > 500) withContext(Dispatchers.Default) { PhotosTimeline.create(items, density, zone) }
                        else PhotosTimeline.create(items, density, zone)).also { zoom.cacheTimeline(items, density, zone, it) }
            val layout = GridZoom.reflow(index - (timeline?.groupStart(index) ?: 0), density.columns,
                grid.layoutInfo.viewportSize.width, gap, change.point.x, change.point.y - topPad, change.fractionY,
                alignColumn = timeline == null)
            zoom.spatial.snapTo(0f)
            zoom.effects.snapTo(0f)
            zoom.liveScale = 1f
            zoom.livePivot = Offset.Unspecified
            zoom.leadingSlots = layout.leadingSlots
            zoom.density = density
            zoom.transition = change.copy(newEdge = layout.edge)
            // The old measure policy must not consume the new row's scroll offset.
            snapshotFlow { grid.layoutInfo.maxSpan }.first { it == density.columns }
            grid.scrollToItem(timeline?.gridIndex(index) ?: layout.scrollIndex, layout.scrollOffset)
            zoom.pending = null
            if (animations) coroutineScope {
                launch { zoom.spatial.animateTo(1f, spring(dampingRatio = 0.92f, stiffness = 1100f, visibilityThreshold = 0.004f)) }
                launch { zoom.effects.animateTo(1f, spring(dampingRatio = 1.0f, stiffness = 2600f, visibilityThreshold = 0.005f)) }
            }
            zoom.transition = null
        } else {
            zoom.leadingSlots = 0
            zoom.density = density
            zoom.pending = null
            zoom.liveScale = 1f
            zoom.livePivot = Offset.Unspecified
        }
    }
    LaunchedEffect(densityWriteFailed, zoom.pending) {
        if (densityWriteFailed && zoom.pending != null) {
            zoom.pending = null; zoom.liveScale = 1f; zoom.livePivot = Offset.Unspecified
        } else if (zoom.pending != null) {
            delay(1_500)
            zoom.pending = null; zoom.liveScale = 1f; zoom.livePivot = Offset.Unspecified
        }
    }
    LaunchedEffect(enabled, running) {
        if (enabled && density == zoom.density) zoom.pending = null
        if (!running) {
            zoom.liveScaleReturn?.cancel()
            zoom.pending = null; zoom.transition = null; zoom.pinching = false
            zoom.liveScale = 1f; zoom.livePivot = Offset.Unspecified
        }
    }
    return zoom
}

@Composable
internal fun GridZoomOverlay(zoom: GridZoomState) {
    val change = zoom.transition ?: return
    if (change.oldEdge <= 0 || change.newEdge <= 0) return
    val background = MaterialTheme.colorScheme.surfaceContainer
    Canvas(Modifier.fillMaxSize().testTag("grid_zoom_transition")) {
        val progress = zoom.spatial.value
        val scale = change.startScale + (change.newEdge.toFloat() / change.oldEdge - change.startScale) * progress
        val alpha = (1f - zoom.effects.value).coerceIn(0f, 1f)
        scale(scale, pivot = change.point) {
            change.tiles.forEach { tile ->
                val offset = Offset(tile.offset.x.toFloat(), tile.offset.y.toFloat())
                drawRect(background, offset, Size(tile.size.width.toFloat(), tile.size.height.toFloat()), alpha)
                tile.image?.let { drawImage(it, dstOffset = tile.offset, dstSize = tile.size, alpha = alpha) }
            }
        }
    }
}
