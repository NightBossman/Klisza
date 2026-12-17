package pl.nightbosman.klisza.photos

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.LocalGalleryVisibleTopInset
import kotlin.math.abs

@Stable
internal class GridSelection(private val grid: LazyGridState, private val haptics: KliszaHaptics) {
    var dragging by mutableStateOf(false)
        private set
    var edgeDirection by mutableIntStateOf(0)
        private set
    private var point = Offset.Zero
    private var range: SelectionMode? = null
    private var target: String? = null
    var items: List<GridMediaItem> = emptyList()
    var positions: Map<String, Int> = emptyMap()
    var selected: Set<String> = emptySet()
    var onSelection: ((Set<String>) -> Unit)? = null
    var visibleTopInset: () -> Int = { 0 }
    var edgeBand: Float = 0f

    private fun updateEdgeDirection() {
        val height = grid.layoutInfo.viewportSize.height
        val top = visibleTopInset().toFloat().coerceAtLeast(0f)
        edgeDirection = when {
            !dragging || height <= 0 || edgeBand <= 0f -> 0
            point.y < top + edgeBand -> -1
            point.y > height - edgeBand -> 1
            else -> 0
        }
    }

    fun hit(point: Offset, nearest: Boolean): String? {
        val layout = grid.layoutInfo
        val topPad = layout.beforeContentPadding
        val visible = layout.visibleItemsInfo
        if (!nearest) {
            for (i in visible.indices) {
                val it = visible[i]
                val key = it.key as? String ?: continue
                if (point.x >= it.offset.x && point.x < it.offset.x + it.size.width &&
                    point.y >= it.offset.y + topPad && point.y < it.offset.y + topPad + it.size.height) {
                    return key
                }
            }
            return null
        }
        val minY = visibleTopInset().toFloat().coerceAtLeast(0f)
        val clampedY = point.y.coerceAtLeast(minY)
        var bestKey: String? = null
        var bestDist = Float.MAX_VALUE
        for (i in visible.indices) {
            val it = visible[i]
            val key = it.key as? String ?: continue
            val itemTop = (it.offset.y + topPad).toFloat()
            val itemBottom = (it.offset.y + topPad + it.size.height).toFloat()
            if (itemBottom <= minY) continue
            val x = point.x.coerceIn(it.offset.x.toFloat(), (it.offset.x + it.size.width).toFloat())
            val y = clampedY.coerceIn(itemTop, itemBottom)
            val dist = abs(point.x - x) + abs(clampedY - y)
            if (dist < bestDist) {
                bestDist = dist
                bestKey = key
            }
        }
        return bestKey
    }
    fun start(point: Offset) {
        if (onSelection == null || point.y < visibleTopInset()) return
        val id = hit(point, false) ?: return
        if (id !in positions) return
        range = SelectionMode.indexed(items, positions, selected, id)
        this.point = point; target = id; dragging = true
        updateEdgeDirection()
        haptics.play(KliszaHaptic.SELECTION_START)
        onSelection?.invoke(requireNotNull(range).rangeTo(id))
    }
    fun move(point: Offset) {
        this.point = point
        updateEdgeDirection()
        val id = hit(point, true) ?: return
        if (id == target || !dragging) return
        target = id
        val next = range?.rangeTo(id) ?: return
        onSelection?.invoke(next)
        haptics.play(KliszaHaptic.SELECTION_TICK)
    }
    fun speed(band: Float, maximum: Float): Float {
        if (!dragging || band <= 0f) return 0f
        val height = grid.layoutInfo.viewportSize.height
        val top = visibleTopInset().toFloat().coerceAtLeast(0f)
        return when {
            point.y < top + band -> -maximum * ((top + band - point.y) / band).coerceIn(0f, 1f)
            point.y > height - band -> maximum * ((point.y - height + band) / band).coerceIn(0f, 1f)
            else -> 0f
        }
    }
    fun refresh() = move(point)
    fun finish() { dragging = false; edgeDirection = 0; range = null; target = null }
    fun toggle(id: String) {
        haptics.play(if (selected.isEmpty()) KliszaHaptic.SELECTION_START else KliszaHaptic.SELECTION_TICK)
        onSelection?.invoke(if (id in selected) selected - id else selected + id)
    }
    fun group(ids: Set<String>) {
        haptics.play(if (selected.isEmpty()) KliszaHaptic.SELECTION_START else KliszaHaptic.SELECTION_TICK)
        onSelection?.invoke(toggleSelectionGroup(selected, ids))
    }
}

@Composable
internal fun rememberGridSelection(grid: LazyGridState, items: List<GridMediaItem>, positions: Map<String, Int>,
    selected: Set<String>, onSelection: ((Set<String>) -> Unit)?, running: Boolean): GridSelection {
    val haptics = rememberKliszaHaptics()
    val visibleTopInset = LocalGalleryVisibleTopInset.current
    val selection = remember(grid, haptics) { GridSelection(grid, haptics) }
    val pixels = LocalDensity.current
    val band = with(pixels) { 48.dp.toPx() }
    val maximum = with(pixels) { 800.dp.toPx() }
    SideEffect {
        selection.items = items; selection.positions = positions
        selection.selected = selected; selection.onSelection = onSelection
        selection.visibleTopInset = visibleTopInset; selection.edgeBand = band
    }
    LaunchedEffect(positions, selected) {
        if (selected.isNotEmpty() && selected.any { it !in positions }) {
            onSelection?.invoke(selected.filterTo(HashSet(selected.size * 2)) { it in positions })
        }
    }
    LaunchedEffect(selection, running) {
        if (!running) { selection.finish(); return@LaunchedEffect }
        snapshotFlow {
            when (selection.edgeDirection) {
                -1 -> grid.canScrollBackward
                1 -> grid.canScrollForward
                else -> false
            }
        }.collectLatest { scrolling ->
            if (!scrolling) return@collectLatest
            var previous = withFrameNanos { it }
            while (selection.dragging) {
                val velocity = selection.speed(band, maximum)
                if (velocity == 0f || !(if (velocity < 0f) grid.canScrollBackward else grid.canScrollForward)) break
                val now = withFrameNanos { it }
                grid.scrollBy(velocity * ((now - previous) / 1_000_000_000f).coerceAtMost(.05f))
                selection.refresh()
                previous = now
            }
        }
    }
    DisposableEffect(selection) { onDispose { selection.finish() } }
    return selection
}

internal fun Modifier.gridSelection(selection: GridSelection, enabled: Boolean): Modifier =
    pointerInput(selection, enabled) {
        if (enabled) try {
            detectDragGesturesAfterLongPress(onDragStart = selection::start, onDragEnd = selection::finish,
                onDragCancel = selection::finish) { change, _ -> selection.move(change.position); change.consume() }
        } finally { selection.finish() }
    }
