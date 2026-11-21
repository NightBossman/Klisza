package pl.nightbosman.klisza.core.model

class SelectionMode(private val order: List<String>, private val initial: Set<String>, anchorId: String) {
    private val anchor = order.indexOf(anchorId).also { require(it >= 0) }
    private val adding = anchorId !in initial
    fun rangeTo(mediaId: String): Set<String> {
        val end = order.indexOf(mediaId)
        if (end < 0) return initial
        val range = order.subList(minOf(anchor, end), maxOf(anchor, end) + 1).toSet()
        return if (adding) initial + range else initial - range
    }
}

fun toggleSelectionGroup(selected: Set<String>, group: Set<String>): Set<String> =
    if (selected.containsAll(group)) selected - group else selected + group

data class SelectionSummary(val count: Int, val sizeBytes: Long, val onPc: Int, val favoriteCount: Int = 0) {
    companion object {
        fun from(items: List<GridMediaItem>, selected: Set<String>): SelectionSummary {
            var count = 0; var bytes = 0L; var onPc = 0
            var favoriteCount = 0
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
