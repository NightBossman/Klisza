package pl.nightbosman.klisza.photos

import android.graphics.Bitmap
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import pl.nightbosman.klisza.core.model.*

internal class GridThumbnails(private val scope: CoroutineScope,
    private val onLoaded: (ThumbnailRequest, Bitmap?) -> Unit = { _, _ -> },
    private val peek: (ThumbnailRequest) -> Bitmap? = { null },
    private val load: suspend (ThumbnailRequest) -> Bitmap?) {
    val bitmaps = mutableMapOf<ThumbnailRequest, Bitmap?>()
    private val jobs = mutableMapOf<ThumbnailRequest, Job>()

    fun loaded(item: GridMediaItem): Bitmap? = bitmaps.entries.firstOrNull { (request, _) ->
        request.mediaId == item.mediaId && request.matches(item)
    }?.value
    private var prefetch: Job? = null

    fun update(visible: List<ThumbnailRequest>, ahead: List<ThumbnailRequest>) {
        prefetch?.cancel()
        val retained = (visible + ahead).toSet()
        jobs.keys.toList().forEach { request ->
            if (request !in retained || request !in visible && jobs.getValue(request).isActive) {
                jobs.remove(request)?.cancel()
            }
        }
        bitmaps.keys.retainAll(retained)
        val foreground = visible.mapNotNull { start(it) }
        prefetch = scope.launch {
            foreground.joinAll()
            ahead.forEach { request -> ensureActive(); start(request)?.join() }
        }
    }

    fun close() {
        prefetch?.cancel(); prefetch = null
        jobs.values.forEach { it.cancel() }; jobs.clear(); bitmaps.clear()
    }

    private fun start(request: ThumbnailRequest): Job? {
        if (!bitmaps.containsKey(request)) {
            peek(request)?.let { cached ->
                bitmaps[request] = cached
                onLoaded(request, cached)
                return null
            }
        }
        return jobs.getOrPut(request) {
            scope.launch(start = CoroutineStart.LAZY) {
                if (!bitmaps.containsKey(request)) {
                    val bitmap = load(request)
                    ensureActive()
                    bitmaps[request] = bitmap
                    onLoaded(request, bitmap)
                }
            }
        }.also { it.start() }
    }
}

internal fun ThumbnailRequest.matches(item: GridMediaItem) = generation == item.generationModified &&
    modifiedAtMs == item.modifiedAtMs && sizeBytes == item.sizeBytes && mediaType == item.mediaType

@Composable
internal fun rememberGridMotion(grid: LazyGridState, density: GridDensity, running: Boolean): GridMotion {
    var motion by remember(density) { mutableStateOf(GridMotion()) }
    LaunchedEffect(grid, density, running) {
        if (!running) { motion = GridMotion(); return@LaunchedEffect }
        val tracker = GridScroll(GridScroll.pauseRowsPerSecond(density))
        var previous = emptyList<androidx.compose.foundation.lazy.grid.LazyGridItemInfo>()
        var rows = 0.0
        var edge = 1
        snapshotFlow { grid.isScrollInProgress }.collectLatest { scrolling ->
            fun position(): Double {
                val layout = grid.layoutInfo
                val visible = layout.visibleItemsInfo
                visible.firstOrNull { it.key is String }?.let { edge = it.size.height }
                val step = (edge + layout.mainAxisItemSpacing).coerceAtLeast(1)
                val common = visible.firstNotNullOfOrNull { tile -> previous.find { it.key == tile.key }?.let { it to tile } }
                // Spanning headers have a different height; shared tiles give actual displacement.
                rows += if (common != null) (common.first.offset.y - common.second.offset.y).toDouble() / step
                    else if (previous.isNotEmpty() && visible.isNotEmpty())
                        visible.first().row - previous.first().row + (previous.first().offset.y - visible.first().offset.y).toDouble() / step
                    else 0.0
                previous = visible
                return rows
            }
            motion = tracker.sample(position(), System.nanoTime(), false)
            if (scrolling) while (currentCoroutineContext().isActive) {
                withFrameNanos { motion = tracker.sample(position(), it, true) }
            }
        }
    }
    return motion
}
