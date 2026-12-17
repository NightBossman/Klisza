package pl.nightbosman.klisza

import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.viewer.resumableVideoPosition
import pl.nightbosman.klisza.viewer.shouldLoopVideo
import pl.nightbosman.klisza.viewer.videoAspectRatio

class ViewerVideoTest {
    @Test fun loopIncludesThirtySecondsAndRequiresKnownPositiveDuration() {
        assertFalse(shouldLoopVideo(-1))
        assertFalse(shouldLoopVideo(0))
        assertTrue(shouldLoopVideo(1))
        assertTrue(shouldLoopVideo(30_000))
        assertFalse(shouldLoopVideo(30_001))
    }

    @Test fun onlyLongFilmsResumeAndFinishedFilmsRestart() {
        assertNull(resumableVideoPosition(-1, 1_000))
        assertNull(resumableVideoPosition(30_000, 1_000))
        assertEquals(1_000L, resumableVideoPosition(30_001, 1_000))
        assertEquals(0L, resumableVideoPosition(30_001, 30_001))
    }

    @Test fun aspectRatioUsesFallbackOnlyWhenVideoSizeIsUnknown() {
        assertEquals(16f / 9f, videoAspectRatio(1920, 1080, 1f, 0.5f), 0.001f)
        assertEquals(2f, videoAspectRatio(100, 100, 2f, 0.5f), 0.001f)
        assertEquals(9f / 16f, videoAspectRatio(0, 0, 1f, 9f / 16f), 0.001f)
        assertEquals(1f, videoAspectRatio(0, 1080, 1f, null), 0.001f)
        assertEquals(1f, videoAspectRatio(0, 0, 1f, Float.NaN), 0.001f)
    }
}
