package pl.nightbosman.klisza.core.model

import java.util.Locale

data class AlbumTransferFile<T>(val key: T, val name: String, val size: Long, val onTargetVolume: Boolean = true)

data class AlbumTransferEntry<T>(val source: AlbumTransferFile<T>, val name: String)

data class AlbumTransferPlan<T>(val entries: List<AlbumTransferEntry<T>>, val alreadyInAlbum: Int,
    val repeatedInSelection: Int) {
    val duplicates = alreadyInAlbum + repeatedInSelection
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
    var alreadyInAlbum = 0
    var repeatedInSelection = 0
    for (source in sources) {
        val candidates = bySize.getOrPut(source.size) { mutableListOf() }
        if (source.key in targetKeys) {
            alreadyInAlbum++
            continue
        }
        val duplicate = if (candidates.isEmpty()) null else digest(source)?.let { value ->
            candidates.firstOrNull { digest(it) == value }
        }
        if (duplicate != null) {
            if (duplicate.key in targetKeys) alreadyInAlbum++ else repeatedInSelection++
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
    return AlbumTransferPlan(entries, alreadyInAlbum, repeatedInSelection)
}

fun numberedFileName(name: String, number: Int): String {
    val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
    return "${name.take(dot)} ($number)${name.substring(dot)}"
}
