package pl.nightbosman.klisza.cleaner

import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.model.CleanerCategory

internal class ImageQualityAnalysis(database: MediaIndex) {
    private val media = database.media()

    fun observeDark(albumId: String? = null) =
        media.observeImageQualityCandidates(CleanerCategory.DARK, DARK_BRIGHTNESS, albumId)

    fun observeBlurry(albumId: String? = null) =
        media.observeImageQualityCandidates(CleanerCategory.BLURRY, BLURRY_VARIANCE, albumId)

    fun observeTiny(tinyPx: Int, albumId: String? = null) =
        media.observeImageQualityCandidates(CleanerCategory.TINY, tinyPx.toDouble(), albumId)
}

private const val DARK_BRIGHTNESS = 0.08
private const val BLURRY_VARIANCE = 16.0
