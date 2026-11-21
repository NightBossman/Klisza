package pl.nightbosman.klisza

import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.viewer.resumableVideoPosition
import pl.nightbosman.klisza.viewer.shouldLoopVideo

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
}
