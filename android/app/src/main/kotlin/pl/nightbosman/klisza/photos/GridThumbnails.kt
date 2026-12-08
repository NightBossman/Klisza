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
    private val byMedia = HashMap<String, Pair<ThumbnailRequest, Bitmap?>>()
    private val jobs = mutableMapOf<ThumbnailRequest, Job>()

    fun loaded(item: GridMediaItem): Bitmap? {
        val entry = byMedia[item.mediaId] ?: return null
        return if (entry.first.matches(item)) entry.second else null
    }

    private var prefetch: Job? = null

    fun update(visible: List<ThumbnailRequest>, ahead: List<ThumbnailRequest>) {
        prefetch?.cancel()
        val retained = HashSet<ThumbnailRequest>(visible.size + ahead.size + 4).apply {
            addAll(visible); addAll(ahead)
        }
        val visibleSet = HashSet<ThumbnailRequest>(visible.size * 2 + 1).apply { addAll(visible) }
        jobs.keys.toList().forEach { request ->
            if (request !in retained || request !in visibleSet && jobs.getValue(request).isActive) {
                jobs.remove(request)?.cancel()
            }
        }
        val iterator = bitmaps.entries.iterator()
        while (iterator.hasNext()) {
            val request = iterator.next().key
            if (request !in retained) {
                iterator.remove()
                if (byMedia[request.mediaId]?.first == request) byMedia.remove(request.mediaId)
            }
        }
        val pending = ArrayList<ThumbnailRequest>(visible.size)
        for (i in visible.indices) {
            val request = visible[i]
            if (!bitmaps.containsKey(request)) {
                val cached = peek(request)
                if (cached != null) {
                    store(request, cached)
                    onLoaded(request, cached)
                } else pending += request
            }
        }
        val activeJobs = ArrayList<Job>()
        val unstarted = ArrayList<ThumbnailRequest>()
        for (i in pending.indices) {
            val request = pending[i]
            val existing = jobs[request]
            if (existing != null && existing.isActive) activeJobs += existing else unstarted += request
        }
        // Cap concurrent foreground coroutines to match IO/fetch permits and avoid 300+ main-thread jobs at 12 cols.
        val directCount = minOf(8, unstarted.size)
        for (i in 0 until directCount) start(unstarted[i])?.let(activeJobs::add)
        prefetch = scope.launch {
            if (unstarted.size > directCount) {
                var cursor = directCount
                val workers = List(minOf(8, unstarted.size - directCount)) {
                    launch {
                        while (cursor < unstarted.size) {
                            val next = unstarted[cursor++]
                            ensureActive()
                            start(next)?.join()
                        }
                    }
                }
                workers.joinAll()
            }
            activeJobs.joinAll()
            ahead.forEach { request -> ensureActive(); start(request)?.join() }
        }
    }

    // Cancels pending reads without discarding loaded bitmaps during fast scroll or brief screen switches.
    fun pause() {
        prefetch?.cancel(); prefetch = null
        jobs.values.forEach { it.cancel() }; jobs.clear()
    }

    fun close() {
        pause(); bitmaps.clear(); byMedia.clear()
    }

    private fun store(request: ThumbnailRequest, bitmap: Bitmap?) {
        bitmaps[request] = bitmap
        byMedia[request.mediaId] = request to bitmap
    }

    private fun start(request: ThumbnailRequest): Job? {
        if (!bitmaps.containsKey(request)) {
            peek(request)?.let { cached ->
                store(request, cached)
                onLoaded(request, cached)
                return null
            }
        }
        return jobs.getOrPut(request) {
            scope.launch(start = CoroutineStart.LAZY) {
                if (!bitmaps.containsKey(request)) {
                    val bitmap = load(request)
                    ensureActive()
                    store(request, bitmap)
                    onLoaded(request, bitmap)
                }
            }
        }.also { it.start() }
    }
}

internal fun ThumbnailRequest.matches(item: GridMediaItem) = generation == item.generationModified &&
    modifiedAtMs == item.modifiedAtMs && sizeBytes == item.sizeBytes && mediaType == item.mediaType

@Composable
internal fun rememberGridMotion(grid: LazyGridState, density: GridDensity, running: Boolean): GridMotion =
    rememberGridMotionState(grid, density, running).value

// Returning State<GridMotion> lets MediaGrid observe motion in snapshotFlow without recomposing tiles.
@Composable
internal fun rememberGridMotionState(grid: LazyGridState, density: GridDensity, running: Boolean): State<GridMotion> {
    val state = remember(density) { mutableStateOf(GridMotion()) }
    LaunchedEffect(grid, density, running) {
        if (!running) { state.value = GridMotion(); return@LaunchedEffect }
        val tracker = GridScroll(GridScroll.pauseRowsPerSecond(density))
        val previousOffsets = HashMap<Any, Int>(64)
        var previousFirstRow = 0
        var previousFirstOffsetY = 0
        var hasPrevious = false
        var rows = 0.0
        var edge = 1
        snapshotFlow { grid.isScrollInProgress }.collectLatest { scrolling ->
            fun position(): Double {
                val layout = grid.layoutInfo
                val visible = layout.visibleItemsInfo
                for (i in visible.indices) {
                    val item = visible[i]
                    if (item.key is String) { edge = item.size.height; break }
                }
                val step = (edge + layout.mainAxisItemSpacing).coerceAtLeast(1)
                var matched = false
                if (hasPrevious) {
                    for (i in visible.indices) {
                        val tile = visible[i]
                        val oldY = previousOffsets[tile.key]
                        if (oldY != null) {
                            // Spanning headers have a different height; shared tiles give actual displacement.
                            rows += (oldY - tile.offset.y).toDouble() / step
                            matched = true
                            break
                        }
                    }
                    if (!matched && visible.isNotEmpty()) {
                        val first = visible[0]
                        rows += first.row - previousFirstRow + (previousFirstOffsetY - first.offset.y).toDouble() / step
                    }
                }
                previousOffsets.clear()
                val headCount = minOf(24, visible.size)
                for (i in 0 until headCount) previousOffsets[visible[i].key] = visible[i].offset.y
                val tailStart = maxOf(headCount, visible.size - 12)
                for (i in tailStart until visible.size) previousOffsets[visible[i].key] = visible[i].offset.y
                hasPrevious = visible.isNotEmpty()
                if (hasPrevious) {
                    previousFirstRow = visible[0].row
                    previousFirstOffsetY = visible[0].offset.y
                }
                return rows
            }
            state.value = tracker.sample(position(), System.nanoTime(), false)
            if (scrolling) while (currentCoroutineContext().isActive) {
                withFrameNanos { state.value = tracker.sample(position(), it, true) }
            }
        }
    }
    return state
}
