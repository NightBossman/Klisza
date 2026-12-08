package pl.nightbosman.klisza.core.model

class SelectionMode(private val order: List<String>, private val initial: Set<String>, anchorId: String,
    private val positions: Map<String, Int>? = null) {
    private val anchor = (positions?.get(anchorId) ?: order.indexOf(anchorId)).also { require(it >= 0) }
    private val adding = anchorId !in initial

    fun rangeTo(mediaId: String): Set<String> {
        val end = positions?.get(mediaId) ?: order.indexOf(mediaId)
        if (end < 0) return initial
        val range = order.subList(minOf(anchor, end), maxOf(anchor, end) + 1).toSet()
        return if (adding) initial + range else initial - range
    }

    companion object {
        // Avoids copying a 20k-element mediaId list when the grid already holds an O(1) position map.
        fun indexed(items: List<GridMediaItem>, positions: Map<String, Int>, initial: Set<String>,
            anchorId: String): SelectionMode {
            val view = object : AbstractList<String>() {
                override val size: Int get() = items.size
                override fun get(index: Int): String = items[index].mediaId
            }
            return SelectionMode(view, initial, anchorId, positions)
        }
    }
}

fun toggleSelectionGroup(selected: Set<String>, group: Set<String>): Set<String> =
    if (selected.containsAll(group)) selected - group else selected + group

data class SelectionSummary(val count: Int, val sizeBytes: Long, val onPc: Int, val favoriteCount: Int = 0) {
    companion object {
        fun from(items: List<GridMediaItem>, selected: Set<String>,
            positions: Map<String, Int>? = null): SelectionSummary {
            if (selected.isEmpty()) return SelectionSummary(0, 0L, 0, 0)
            var count = 0; var bytes = 0L; var onPc = 0; var favoriteCount = 0
            if (positions != null && selected.size * 4 < items.size) {
                for (id in selected) {
                    val item = positions[id]?.let(items::getOrNull) ?: continue
                    count++
                    bytes += item.sizeBytes.coerceIn(0, Long.MAX_VALUE - bytes)
                    if (item.isOnPc) onPc++
                    if (item.isFavorite) favoriteCount++
                }
                return SelectionSummary(count, bytes, onPc, favoriteCount)
            }
            for (item in items) if (item.mediaId in selected) {
                count++
                bytes += item.sizeBytes.coerceIn(0, Long.MAX_VALUE - bytes)
                if (item.isOnPc) onPc++
                if (item.isFavorite) favoriteCount++
            }
            return SelectionSummary(count, bytes, onPc, favoriteCount)
        }
    }
}
