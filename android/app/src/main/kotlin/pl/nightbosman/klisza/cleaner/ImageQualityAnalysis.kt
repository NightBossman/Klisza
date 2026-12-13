package pl.nightbosman.klisza.cleaner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import pl.nightbosman.klisza.core.data.MediaIndex

internal class ImageQualityAnalysis(database: MediaIndex) {
    private val media = database.media()

    fun observeDark(albumId: String? = null) = observeByIds { media.darkCandidateIds(DARK_BRIGHTNESS, albumId) }

    fun observeBlurry(albumId: String? = null) = observeByIds { media.blurryCandidateIds(BLURRY_VARIANCE, albumId) }

    fun observeTiny(tinyPx: Int, albumId: String? = null) = observeByIds { media.tinyCandidateIds(tinyPx, albumId) }

    private fun observeByIds(loadIds: suspend () -> List<String>) = media.observeCleanerBaseInvalidations()
        .map {
            val ids = loadIds()
            if (ids.isEmpty()) emptyList()
            else {
                val items = media.loadGridItemsByIds(ids)
                ids.mapNotNull(items::get)
            }
        }.distinctUntilChanged().flowOn(Dispatchers.Default)
}

internal const val DARK_BRIGHTNESS = 0.08
internal const val BLURRY_VARIANCE = 16.0
