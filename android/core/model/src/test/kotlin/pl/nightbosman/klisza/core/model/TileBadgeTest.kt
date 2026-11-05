package pl.nightbosman.klisza.core.model

import org.junit.Assert.*
import org.junit.Test

class TileBadgeTest {
    private val image = GridMediaItem("demo", "demo", 1, "demo.png", "demo.png", MediaType.IMAGE, 1, 1, 1, null, null)
    @Test fun sparseBadgesHideOnlyOrdinaryImages() {
        assertEquals(TileBadge.IMAGE, image.typeBadge())
        assertNull(image.typeBadge(true))
        listOf(image.copy(mediaType = MediaType.VIDEO) to TileBadge.VIDEO,
            image.copy(isAnimated = true) to TileBadge.ANIMATION, image.copy(detectedFormat = "GIF") to TileBadge.ANIMATION,
            image.copy(isMotionPhoto = true) to TileBadge.MOTION_PHOTO, image.copy(isHdr = true) to TileBadge.HDR,
            image.copy(mimeType = "image/x-adobe-dng") to TileBadge.RAW).forEach { (item, badge) ->
            assertEquals(badge, item.typeBadge(true))
        }
        assertNull(image.copy(detectedFormat = "TIFF", displayName = "demo.dng").typeBadge(true))
    }
    @Test fun durationsKeepHoursAndNeverWrapOrBecomeNegative() {
        assertEquals("0:00", mediaDuration(-1)); assertEquals("0:42", mediaDuration(42_999))
        assertEquals("1:02:03", mediaDuration(3_723_000)); assertEquals("25:00:00", mediaDuration(90_000_000))
    }
    @Test fun projectionEqualityIncludesEveryBadgeTrait() {
        listOf(image.copy(isFavorite = true), image.copy(isOnPc = true), image.copy(isAnimated = true),
            image.copy(isMotionPhoto = true), image.copy(isHdr = true), image.copy(mimeType = "image/gif"),
            image.copy(detectedFormat = "GIF")).forEach { assertNotEquals(image, it) }
    }
}
