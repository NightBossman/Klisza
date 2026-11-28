package pl.nightbosman.klisza.cleaner

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import pl.nightbosman.klisza.core.data.SimilarCandidate
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaType

class SimilarAnalysisTest {
    @Test fun sixDifferencesCanMatchWithoutAnIdenticalBandButCannotChainGroups() = runBlocking {
        val original = 0L
        val near = 0x0003_0003_0001_0001L
        val chained = near or 0x000c_000c_0002_0002L
        val justOutside = near or 0x0010L
        assertEquals(MAX_SIMILAR_DISTANCE, (original xor near).countOneBits())
        assertEquals(MAX_SIMILAR_DISTANCE, (near xor chained).countOneBits())
        assertEquals(MAX_SIMILAR_DISTANCE + 1, (original xor justOutside).countOneBits())
        val groups = groupSimilar(listOf(candidate("keeper", original), candidate("near", near),
            candidate("outside", justOutside), candidate("chained", chained)))
        assertEquals(listOf("keeper"), groups.map { it.keeper.mediaId })
        assertEquals(listOf("near"), groups.single().others.map { it.mediaId })
    }

    @Test fun aCandidateThatMatchesTwoKeepersJoinsTheHigherRankedGroup() = runBlocking {
        val groups = groupSimilar(listOf(candidate("first", 0L), candidate("second", 0xffL),
            candidate("between", 0x3fL), candidate("second-copy", 0xffL)))
        assertEquals(listOf("first", "second"), groups.map { it.keeper.mediaId })
        assertEquals(listOf(listOf("between"), listOf("second-copy")), groups.map { group ->
            group.others.map { it.mediaId }
        })
    }

    private fun candidate(id: String, hash: Long) = SimilarCandidate(GridMediaItem(id, "demo", 1,
        "Pictures/$id.jpg", "$id.jpg", MediaType.IMAGE, 100, 1, 0, null, null), hash)
}
