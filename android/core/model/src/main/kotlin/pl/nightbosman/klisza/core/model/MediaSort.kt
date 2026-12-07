package pl.nightbosman.klisza.core.model

import java.text.CollationKey
import java.text.Collator

data class MediaSort(val field: SortField = SortField.DATE, val direction: SortDirection = SortDirection.DESCENDING) {
    fun sorted(items: List<GridMediaItem>): List<GridMediaItem> {
        if (items.size <= 1 || isAlreadySorted(items)) return items
        val names = if (field == SortField.NAME) {
            val collator = Collator.getInstance(PolishFormats.locale).apply {
                strength = Collator.SECONDARY
                decomposition = Collator.CANONICAL_DECOMPOSITION
            }
            items.associate { it.mediaId to NaturalName(it.displayName, collator) }
        } else emptyMap()
        return items.sortedWith { a, b ->
            val order = if (field == SortField.NAME) names.getValue(a.mediaId).compareTo(names.getValue(b.mediaId))
                .let { if (direction == SortDirection.ASCENDING) it else -it.sign() }
            else compare(value(a), value(b))
            val widthOrder = if (order == 0 && field == SortField.PIXEL_AREA && value(a) != null)
                compare(a.width.toLong(), b.width.toLong()) else 0
            if (order != 0) order else if (widthOrder != 0) widthOrder else a.mediaId.compareTo(b.mediaId)
        }
    }

    // SQLite already returns the default grid order; verifying linearly avoids copying and sorting 20k rows.
    private fun isAlreadySorted(items: List<GridMediaItem>): Boolean {
        if (field == SortField.NAME) return false
        for (index in 1 until items.size) {
            val a = items[index - 1]
            val b = items[index]
            val order = compare(value(a), value(b))
            val widthOrder = if (order == 0 && field == SortField.PIXEL_AREA && value(a) != null)
                compare(a.width.toLong(), b.width.toLong()) else 0
            val result = if (order != 0) order else if (widthOrder != 0) widthOrder else a.mediaId.compareTo(b.mediaId)
            if (result > 0) return false
        }
        return true
    }

    private fun value(item: GridMediaItem): Long? = when (field) {
        SortField.DATE -> item.takenAt
        SortField.SIZE -> item.sizeBytes
        SortField.PIXEL_AREA -> item.pixelArea.takeIf { item.width > 0 && item.height > 0 }
        SortField.DURATION -> item.durationMs?.takeIf { item.mediaType == MediaType.VIDEO && it >= 0 }
        SortField.NAME -> null
    }

    private fun compare(a: Long?, b: Long?): Int = when {
        a == null -> if (b == null) 0 else 1
        b == null -> -1
        direction == SortDirection.ASCENDING -> a.compareTo(b)
        else -> b.compareTo(a)
    }
}

private fun Int.sign() = compareTo(0)

private val nameParts = Regex("[0-9]+|[^0-9]+")

private class NaturalName(name: String, collator: Collator) : Comparable<NaturalName> {
    private class Part(val number: String?, val text: CollationKey)
    private val parts = nameParts.findAll(name).map { match ->
        Part(match.value.takeIf { it[0] in '0'..'9' }?.trimStart('0')?.ifEmpty { "0" },
            collator.getCollationKey(match.value))
    }.toList()

    override fun compareTo(other: NaturalName): Int {
        for (index in 0 until minOf(parts.size, other.parts.size)) {
            val a = parts[index]; val b = other.parts[index]
            val order = if (a.number != null && b.number != null) {
                a.number.length.compareTo(b.number.length).takeIf { it != 0 } ?: a.number.compareTo(b.number)
            } else a.text.compareTo(b.text)
            if (order != 0) return order
        }
        return parts.size.compareTo(other.parts.size)
    }
}
