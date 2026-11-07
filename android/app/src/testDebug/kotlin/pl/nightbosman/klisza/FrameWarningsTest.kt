package pl.nightbosman.klisza

import org.junit.Assert.*
import org.junit.Test

class FrameWarningsTest {
    @Test fun fixedBudgetIncludesGpuAndKeepsDeadlineSeparate() {
        val warnings = FrameWarnings()
        assertNull(warnings.add(0, 3_000_000, 8_300_000, false))
        assertNull(warnings.add(1, 4_000_000, 8_300_001, false))
        assertEquals(FrameWarning(3, 2, 1, 5_000_000, 18_000_000),
            warnings.add(1_000_000_000, 5_000_000, 18_000_000, true))
        assertNull(warnings.flush())
    }

    @Test fun pauseFlushesPartialWindowAndHealthyFramesProduceNoWarning() {
        val warnings = FrameWarnings()
        warnings.add(1, 2, 3, true)
        assertEquals(FrameWarning(1, 0, 1, 2, 3), warnings.flush())
        warnings.add(2, 1, 2, false)
        assertNull(warnings.add(1_000_000_002, 1, 2, false))
        assertNull(warnings.flush())
    }
}
