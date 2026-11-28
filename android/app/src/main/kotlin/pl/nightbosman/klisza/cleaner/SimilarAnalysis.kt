package pl.nightbosman.klisza.cleaner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.SimilarCandidate
import pl.nightbosman.klisza.core.model.GridMediaItem

internal data class SimilarGroup(val keeper: GridMediaItem, val others: List<GridMediaItem>)

internal class SimilarAnalysis(database: MediaIndex) {
    private val dao = database.media()

    fun observeGroups(albumId: String? = null) = dao.observeSimilarCandidates(albumId)
        .conflate().map(::groupSimilar).distinctUntilChanged().flowOn(Dispatchers.Default)
}

internal const val MAX_SIMILAR_DISTANCE = 6
private const val BAND_BITS = 16
private const val BAND_COUNT = 4
private const val BAND_MASK = (1 shl BAND_BITS) - 1

internal suspend fun groupSimilar(rankedCandidates: List<SimilarCandidate>): List<SimilarGroup> {
    val bands = Array(BAND_COUNT) { HashMap<Int, MutableList<Int>>() }
    val keepers = mutableListOf<SimilarCandidate>()
    val groups = mutableMapOf<Int, MutableList<GridMediaItem>>()
    val context = currentCoroutineContext()
    for (candidate in rankedCandidates) {
        context.ensureActive()
        val hash = candidate.perceptualHash
        var firstMatch = keepers.size
        // A pair at distance six must differ in at most one bit in some band.
        for (band in bands.indices) {
            val value = hash.band(band)
            for (bit in -1 until BAND_BITS) {
                val key = if (bit == -1) value else value xor (1 shl bit)
                for (index in bands[band][key].orEmpty()) {
                    if (index >= firstMatch) break
                    if ((hash xor keepers[index].perceptualHash).countOneBits() <= MAX_SIMILAR_DISTANCE) {
                        firstMatch = index
                        break
                    }
                }
            }
        }
        if (firstMatch < keepers.size) {
            groups.getOrPut(firstMatch) { mutableListOf() }.add(candidate.item)
        } else {
            bands.forEachIndexed { band, buckets -> buckets.getOrPut(hash.band(band)) { mutableListOf() }.add(keepers.size) }
            keepers.add(candidate)
        }
    }
    return groups.entries.sortedBy { it.key }.map { (index, others) -> SimilarGroup(keepers[index].item, others) }
}

private fun Long.band(index: Int) = (this ushr (index * BAND_BITS)).toInt() and BAND_MASK
