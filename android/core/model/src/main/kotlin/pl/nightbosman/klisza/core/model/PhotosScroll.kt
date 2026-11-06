package pl.nightbosman.klisza.core.model

data class PhotosScrollTarget(val index: Int, val offset: Int)
data class PhotosYearMarker(val year: Int, val position: Float)

class PhotosScroll(private val timeline: PhotosTimeline?, tileHeight: Int, headerHeight: Int, spacing: Int,
    headerHeights: Map<Long, Int> = emptyMap(), itemCount: Int = 0, private val columns: Int = 4, leadingSlots: Int = 0) {
    private val rows = timeline?.entries?.distinctBy { it.row } ?: List((itemCount + leadingSlots + columns - 1) / columns) {
        PhotosTimelineEntry(it * columns, 0, it)
    }
    private val starts = FloatArray(rows.size + 1)
    private val indices = IntArray(rows.size)
    init {
        require(tileHeight > 0 && headerHeight > 0 && spacing >= 0)
        var index = 0
        rows.forEachIndexed { row, entry ->
            indices[row] = index
            val header = timeline?.groups?.get(entry.groupIndex)?.key?.let { headerHeights[it] } ?: headerHeight
            starts[row + 1] = starts[row] + (if (entry.mediaIndex == null) header else tileHeight) + spacing
            if (timeline == null) index += columns
            else while (index < timeline.entries.size && timeline.entries[index].row == entry.row) index++
        }
    }
    val height: Float = (starts.last() - spacing).coerceAtLeast(0f)
    fun extent(viewport: Int): Float = (height - viewport).coerceAtLeast(0f)
    fun fraction(index: Int, offset: Int, viewport: Int): Float {
        val row = if (timeline == null) (index / columns).takeIf { it in rows.indices } ?: return 0f
            else timeline.entries.getOrNull(index)?.row ?: return 0f
        val extent = extent(viewport)
        return if (extent == 0f) 0f else ((starts[row] + offset) / extent).coerceIn(0f, 1f)
    }
    fun target(fraction: Float, viewport: Int): PhotosScrollTarget {
        if (rows.isEmpty()) return PhotosScrollTarget(0, 0)
        val y = fraction.coerceIn(0f, 1f) * extent(viewport)
        val found = starts.binarySearch(y)
        val row = (if (found >= 0) found else -found - 2).coerceIn(rows.indices)
        return PhotosScrollTarget(indices[row], (y - starts[row]).toInt())
    }
    fun years(viewport: Int): List<PhotosYearMarker> {
        val extent = extent(viewport)
        if (extent == 0f || timeline == null) return emptyList()
        val seen = mutableSetOf<Int>()
        return rows.mapIndexedNotNull { row, entry ->
            val year = timeline.groups[entry.groupIndex].date?.year
            if (year != null && seen.add(year)) PhotosYearMarker(year, (starts[row] / extent).coerceIn(0f, 1f)) else null
        }
    }
}
