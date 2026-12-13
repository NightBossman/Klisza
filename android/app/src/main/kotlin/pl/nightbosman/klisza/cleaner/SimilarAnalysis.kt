package pl.nightbosman.klisza.cleaner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.SimilarCandidate
import pl.nightbosman.klisza.core.data.SimilarHashCandidate
import pl.nightbosman.klisza.core.model.GridMediaItem

internal data class SimilarGroup(val keeper: GridMediaItem, val others: List<GridMediaItem>)
internal data class SimilarIdGroup(val keeperId: String, val otherIds: List<String>)

internal class SimilarAnalysis(database: MediaIndex) {
    private val dao = database.media()

    fun observeGroups(albumId: String? = null) = dao.observeCleanerBaseInvalidations()
        .map {
            val idGroups = groupIds(albumId)
            if (idGroups.isEmpty()) return@map emptyList()
            val needed = HashSet<String>(idGroups.sumOf { 1 + it.otherIds.size } * 2)
            for (group in idGroups) {
                needed.add(group.keeperId)
                needed.addAll(group.otherIds)
            }
            hydrateSimilarGroups(idGroups, dao.loadGridItemsByIds(needed))
        }.distinctUntilChanged().flowOn(Dispatchers.Default)

    suspend fun groupIds(albumId: String? = null): List<SimilarIdGroup> =
        groupSimilarHashes(dao.similarHashCandidates(albumId))
}

internal fun hydrateSimilarGroups(groups: List<SimilarIdGroup>, items: Map<String, GridMediaItem>): List<SimilarGroup> =
    groups.mapNotNull { group ->
        val keeper = items[group.keeperId] ?: return@mapNotNull null
        val others = group.otherIds.mapNotNull(items::get)
        if (others.isEmpty()) null else SimilarGroup(keeper, others)
    }

internal const val MAX_SIMILAR_DISTANCE = 6
private const val BAND_BITS = 16
private const val BAND_COUNT = 4
private const val BAND_MASK = (1 shl BAND_BITS) - 1

internal suspend fun groupSimilar(rankedCandidates: List<SimilarCandidate>): List<SimilarGroup> =
    groupSimilarIndices(rankedCandidates.size) { rankedCandidates[it].perceptualHash }.map { group ->
        SimilarGroup(rankedCandidates[group.keeperIndex].item, group.otherIndices.map { rankedCandidates[it].item })
    }

internal suspend fun groupSimilarHashes(rankedCandidates: List<SimilarHashCandidate>): List<SimilarIdGroup> =
    groupSimilarIndices(rankedCandidates.size) { rankedCandidates[it].perceptualHash }.map { group ->
        SimilarIdGroup(rankedCandidates[group.keeperIndex].mediaId, group.otherIndices.map { rankedCandidates[it].mediaId })
    }

private class SimilarIndexGroup(val keeperIndex: Int, val otherIndices: IntArray)

private suspend inline fun groupSimilarIndices(count: Int, hashAt: (Int) -> Long): List<SimilarIndexGroup> {
    if (count < 2) return emptyList()
    val bucketCount = 1 shl BAND_BITS
    val heads = Array(BAND_COUNT) { IntArray(bucketCount) { -1 } }
    val next = Array(BAND_COUNT) { IntArray(count) { -1 } }
    val keeperIndices = IntArray(count)
    val keeperHashes = LongArray(count)
    var keeperCount = 0
    var groupHeads: IntArray? = null
    var groupTails: IntArray? = null
    var groupCounts: IntArray? = null
    var memberNext: IntArray? = null
    val context = currentCoroutineContext()
    for (i in 0 until count) {
        if ((i and 255) == 0) context.ensureActive()
        val hash = hashAt(i)
        var firstMatch = keeperCount
        // A pair at distance six must differ in at most one bit in some band.
        bands@ for (band in 0 until BAND_COUNT) {
            val bandHeads = heads[band]
            val bandNext = next[band]
            val value = hash.band(band)
            for (bit in -1 until BAND_BITS) {
                val key = if (bit == -1) value else value xor (1 shl bit)
                var k = bandHeads[key]
                while (k != -1) {
                    if (k < firstMatch && (hash xor keeperHashes[k]).countOneBits() <= MAX_SIMILAR_DISTANCE) {
                        firstMatch = k
                        if (firstMatch == 0) break@bands
                    }
                    k = bandNext[k]
                }
            }
        }
        if (firstMatch < keeperCount) {
            val gHeads = groupHeads ?: IntArray(count) { -1 }.also { groupHeads = it }
            val gTails = groupTails ?: IntArray(count) { -1 }.also { groupTails = it }
            val gCounts = groupCounts ?: IntArray(count).also { groupCounts = it }
            val mNext = memberNext ?: IntArray(count) { -1 }.also { memberNext = it }
            val tail = gTails[firstMatch]
            if (tail == -1) gHeads[firstMatch] = i else mNext[tail] = i
            gTails[firstMatch] = i
            gCounts[firstMatch]++
        } else {
            val k = keeperCount++
            keeperIndices[k] = i
            keeperHashes[k] = hash
            for (band in 0 until BAND_COUNT) {
                val key = hash.band(band)
                next[band][k] = heads[band][key]
                heads[band][key] = k
            }
        }
    }
    val gHeads = groupHeads ?: return emptyList()
    val gCounts = groupCounts!!
    val mNext = memberNext!!
    val result = ArrayList<SimilarIndexGroup>()
    for (k in 0 until keeperCount) {
        val size = gCounts[k]
        if (size == 0) continue
        val others = IntArray(size)
        var cur = gHeads[k]
        var pos = 0
        while (cur != -1) {
            others[pos++] = cur
            cur = mNext[cur]
        }
        result.add(SimilarIndexGroup(keeperIndices[k], others))
    }
    return result
}

private fun Long.band(index: Int) = (this ushr (index * BAND_BITS)).toInt() and BAND_MASK
