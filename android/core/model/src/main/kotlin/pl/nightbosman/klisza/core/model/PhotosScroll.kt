package pl.nightbosman.klisza.core.model

data class PhotosScrollTarget(val index: Int, val offset: Int)
data class PhotosYearMarker(val year: Int, val position: Float)

class PhotosScroll(private val timeline: PhotosTimeline?, tileHeight: Int, headerHeight: Int, spacing: Int,
    headerHeights: Map<Long, Int> = emptyMap(), itemCount: Int = 0, private val columns: Int = 4, leadingSlots: Int = 0) {
    private val rowStep = (tileHeight + spacing).toFloat()
    private val rowCount: Int
    private val starts: FloatArray
    private val indices: IntArray
    val height: Float

    init {
        require(tileHeight > 0 && headerHeight > 0 && spacing >= 0)
        if (timeline == null) {
            val totalSlots = itemCount + leadingSlots
            rowCount = if (totalSlots <= 0) 0 else (totalSlots + columns - 1) / columns
            starts = FloatArray(0)
            indices = IntArray(0)
            height = if (rowCount == 0) 0f else (rowCount * rowStep - spacing).coerceAtLeast(0f)
        } else {
            val entries = timeline.entries
            rowCount = if (entries.isEmpty()) 0 else entries.last().row + 1
            starts = FloatArray(rowCount + 1)
            indices = IntArray(rowCount)
            val hasCustomHeaders = headerHeights.isNotEmpty()
            var previousRow = -1
            for (i in entries.indices) {
                val entry = entries[i]
                val row = entry.row
                if (row == previousRow) continue
                previousRow = row
                indices[row] = i
                val rowHeight = if (entry.mediaIndex == null) {
                    if (hasCustomHeaders) headerHeights[timeline.groups[entry.groupIndex].key] ?: headerHeight else headerHeight
                } else tileHeight
                starts[row + 1] = starts[row] + rowHeight + spacing
            }
            height = (starts[rowCount] - spacing).coerceAtLeast(0f)
        }
    }

    fun extent(viewport: Int): Float = (height - viewport).coerceAtLeast(0f)

    fun fraction(index: Int, offset: Int, viewport: Int): Float {
        val extent = extent(viewport)
        if (timeline == null) {
            if (index < 0) return 0f
            val row = index / columns
            if (row >= rowCount) return 0f
            return if (extent == 0f) 0f else ((row * rowStep + offset) / extent).coerceIn(0f, 1f)
        }
        val row = timeline.entries.getOrNull(index)?.row ?: return 0f
        return if (extent == 0f) 0f else ((starts[row] + offset) / extent).coerceIn(0f, 1f)
    }

    fun target(fraction: Float, viewport: Int): PhotosScrollTarget {
        if (rowCount == 0) return PhotosScrollTarget(0, 0)
        val y = fraction.coerceIn(0f, 1f) * extent(viewport)
        if (timeline == null) {
            val row = (y / rowStep).toInt().coerceIn(0, rowCount - 1)
            return PhotosScrollTarget(row * columns, (y - row * rowStep).toInt())
        }
        val found = starts.binarySearch(y)
        val row = (if (found >= 0) found else -found - 2).coerceIn(0, rowCount - 1)
        return PhotosScrollTarget(indices[row], (y - starts[row]).toInt())
    }

    fun years(viewport: Int): List<PhotosYearMarker> {
        val extent = extent(viewport)
        if (extent == 0f || timeline == null) return emptyList()
        val seen = HashSet<Int>()
        val markers = ArrayList<PhotosYearMarker>()
        for (group in timeline.groups) {
            val year = group.date?.year ?: continue
            if (seen.add(year)) {
                val headerRow = timeline.entries[timeline.gridIndex(group.start) - 1].row
                markers.add(PhotosYearMarker(year, (starts[headerRow] / extent).coerceIn(0f, 1f)))
            }
        }
        return markers
    }
}
