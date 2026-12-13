package pl.nightbosman.klisza.core.model

import java.text.CollationKey
import java.text.Collator
import java.util.Arrays

data class MediaSort(val field: SortField = SortField.DATE, val direction: SortDirection = SortDirection.DESCENDING) {
    fun sorted(items: List<GridMediaItem>): List<GridMediaItem> {
        if (items.size <= 1) return items
        if (field == SortField.NAME) return sortByName(items)
        if (isAlreadySorted(items)) return items
        val ascending = direction == SortDirection.ASCENDING
        val comparator = Comparator<GridMediaItem> { a, b -> compareItems(a, b, ascending) }
        return items.sortedWith(comparator)
    }

    private fun sortByName(items: List<GridMediaItem>): List<GridMediaItem> {
        val collator = Collator.getInstance(PolishFormats.locale).apply {
            strength = Collator.SECONDARY
            decomposition = Collator.CANONICAL_DECOMPOSITION
        }
        val entries = Array(items.size) { idx ->
            val item = items[idx]
            NameSortEntry(item, NaturalName(item.displayName, collator))
        }
        val ascending = direction == SortDirection.ASCENDING
        Arrays.sort(entries) { a, b ->
            val raw = a.name.compareTo(b.name)
            val order = if (ascending) raw else -raw.sign()
            if (order != 0) order else a.item.mediaId.compareTo(b.item.mediaId)
        }
        return ArrayList<GridMediaItem>(entries.size).apply {
            for (entry in entries) add(entry.item)
        }
    }

    // SQLite already returns the default grid order; verifying linearly avoids copying and sorting 20k rows.
    private fun isAlreadySorted(items: List<GridMediaItem>): Boolean {
        val ascending = direction == SortDirection.ASCENDING
        for (index in 1 until items.size) {
            if (compareItems(items[index - 1], items[index], ascending) > 0) return false
        }
        return true
    }

    private fun compareItems(a: GridMediaItem, b: GridMediaItem, ascending: Boolean): Int {
        val order = when (field) {
            SortField.DATE -> compareNullableLong(a.takenAt, b.takenAt, ascending)
            SortField.SIZE -> compareLong(a.sizeBytes, b.sizeBytes, ascending)
            SortField.PIXEL_AREA -> {
                val aValid = a.width > 0 && a.height > 0
                val bValid = b.width > 0 && b.height > 0
                when {
                    !aValid && !bValid -> 0
                    !aValid -> 1
                    !bValid -> -1
                    else -> {
                        val area = compareLong(a.pixelArea, b.pixelArea, ascending)
                        if (area != 0) area else compareLong(a.width.toLong(), b.width.toLong(), ascending)
                    }
                }
            }
            SortField.DURATION -> {
                val aVal = if (a.mediaType == MediaType.VIDEO) a.durationMs?.takeIf { it >= 0 } else null
                val bVal = if (b.mediaType == MediaType.VIDEO) b.durationMs?.takeIf { it >= 0 } else null
                compareNullableLong(aVal, bVal, ascending)
            }
            SortField.NAME -> 0
        }
        return if (order != 0) order else a.mediaId.compareTo(b.mediaId)
    }

    private fun compareLong(a: Long, b: Long, ascending: Boolean): Int =
        if (ascending) a.compareTo(b) else b.compareTo(a)

    private fun compareNullableLong(a: Long?, b: Long?, ascending: Boolean): Int = when {
        a == null -> if (b == null) 0 else 1
        b == null -> -1
        ascending -> a.compareTo(b)
        else -> b.compareTo(a)
    }
}

private class NameSortEntry(val item: GridMediaItem, val name: NaturalName)

private fun Int.sign() = compareTo(0)

private class NaturalName(name: String, private val collator: Collator) : Comparable<NaturalName> {
    private class Part(val raw: String, val number: String?, var textKey: CollationKey?)
    private val parts: List<Part>

    init {
        val result = ArrayList<Part>(4)
        var i = 0
        val len = name.length
        while (i < len) {
            val isDigit = name[i] in '0'..'9'
            val start = i
            i++
            while (i < len && (name[i] in '0'..'9') == isDigit) i++
            val segment = name.substring(start, i)
            if (isDigit) {
                var nz = 0
                while (nz < segment.length && segment[nz] == '0') nz++
                val normalized = if (nz == segment.length) "0" else if (nz == 0) segment else segment.substring(nz)
                result.add(Part(segment, normalized, null))
            } else {
                result.add(Part(segment, null, collator.getCollationKey(segment)))
            }
        }
        parts = result
    }

    private fun Part.key(): CollationKey = textKey ?: collator.getCollationKey(raw).also { textKey = it }

    override fun compareTo(other: NaturalName): Int {
        val limit = minOf(parts.size, other.parts.size)
        for (index in 0 until limit) {
            val a = parts[index]; val b = other.parts[index]
            val order = if (a.number != null && b.number != null) {
                val lenDiff = a.number.length.compareTo(b.number.length)
                if (lenDiff != 0) lenDiff else a.number.compareTo(b.number)
            } else a.key().compareTo(b.key())
            if (order != 0) return order
        }
        return parts.size.compareTo(other.parts.size)
    }
}
