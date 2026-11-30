package pl.nightbosman.klisza.ciemnia

import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.transfer.ErrorClass
import pl.nightbosman.klisza.core.transfer.ErrorCode

class TransferRetryTest {
    @Test fun transientDelayDoublesWithJitterAndIsCapped() {
        assertEquals(4_000L, transferRetry(ErrorCode.N5, null, 0, 0, 0.0).retryAtMs)
        assertEquals(12_000L, transferRetry(ErrorCode.N5, "E-N5", 1, 0, 1.0).retryAtMs)
        assertEquals(900_000L, transferRetry(ErrorCode.N5, "E-N5", 100, 0, 1.0).retryAtMs)
        assertEquals(TransferRetry(ErrorClass.TRANSIENT, 1, 5_100L),
            transferRetry(ErrorCode.N4, "E-N5", 7, 100, 0.5))
    }

    @Test fun waitAndPermanentFailuresHaveNoRetryDeadline() {
        assertEquals(TransferRetry(ErrorClass.WAIT, 1, null), transferRetry(ErrorCode.C1, null, 0, 0))
        assertEquals(TransferRetry(ErrorClass.PERMANENT, 1, null), transferRetry(ErrorCode.S2, null, 0, 0))
        for (code in listOf(ErrorCode.C6, ErrorCode.F2, ErrorCode.X1)) {
            assertEquals(ErrorClass.TRANSIENT, transferRetry(code, code.wireCode, 1, 0).errorClass)
            assertEquals(TransferRetry(ErrorClass.PERMANENT, 3, null), transferRetry(code, code.wireCode, 2, 0))
        }
    }
}
