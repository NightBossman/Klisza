package pl.nightbosman.klisza.core.model

import java.util.Locale

data class AlbumTransferFile<T>(val key: T, val name: String, val size: Long, val onTargetVolume: Boolean = true)

data class AlbumTransferEntry<T>(val source: AlbumTransferFile<T>, val name: String)

data class AlbumTransferPlan<T>(val entries: List<AlbumTransferEntry<T>>, val duplicates: Int) {
    val copyBytes = bytes(entries)
    val moveBytes = bytes(entries.filterNot { it.source.onTargetVolume })

    private fun bytes(entries: List<AlbumTransferEntry<T>>) = entries.fold(0L) { total, entry ->
        total + entry.source.size.coerceIn(0L, Long.MAX_VALUE - total)
    }
}

fun <T> planAlbumTransfer(sources: List<AlbumTransferFile<T>>, target: List<AlbumTransferFile<T>>,
    hash: (AlbumTransferFile<T>) -> String?): AlbumTransferPlan<T> {
    val targetKeys = target.mapTo(mutableSetOf()) { it.key }
    val names = target.mapTo(mutableSetOf()) { it.name.lowercase(Locale.ROOT) }
    val bySize = target.groupBy { it.size }.mapValuesTo(mutableMapOf()) { (_, files) -> files.toMutableList() }
    val hashes = mutableMapOf<T, String?>()
    fun digest(file: AlbumTransferFile<T>): String? {
        if (file.key !in hashes) hashes[file.key] = hash(file)
        return hashes[file.key]
    }
    val entries = mutableListOf<AlbumTransferEntry<T>>()
    var duplicates = 0
    for (source in sources) {
        val candidates = bySize.getOrPut(source.size) { mutableListOf() }
        if (source.key in targetKeys || (candidates.isNotEmpty() &&
                digest(source)?.let { value -> candidates.any { digest(it) == value } } == true)) {
            duplicates++
            continue
        }
        var name = source.name
        var number = 2
        while (!names.add(name.lowercase(Locale.ROOT))) {
            name = numberedFileName(source.name, number++)
        }
        entries += AlbumTransferEntry(source, name)
        candidates += source
    }
    return AlbumTransferPlan(entries, duplicates)
}

fun numberedFileName(name: String, number: Int): String {
    val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
    return "${name.take(dot)} ($number)${name.substring(dot)}"
}
