package pl.nightbosman.klisza.core.transfer

import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorCodeTest {
    @Test
    fun responseCodesDistinguishPairingUploadAndAmbiguousServerFailures() {
        val expected = mapOf(
            401 to ErrorCode.S2, 403 to ErrorCode.C4, 413 to ErrorCode.F4, 415 to ErrorCode.F3,
            422 to ErrorCode.F2, 426 to ErrorCode.S3, 507 to ErrorCode.C2, 500 to ErrorCode.X1,
            503 to ErrorCode.X1,
        )
        for ((status, code) in expected) {
            assertEquals(HttpFailure.Error(code), mapHttpFailure(status, null, ErrorContext.REQUEST, null))
        }
        assertEquals(HttpFailure.Error(ErrorCode.S4), mapHttpFailure(401, null, ErrorContext.PAIRING, null))
        assertEquals(HttpFailure.Error(ErrorCode.C5), mapHttpFailure(409, null, ErrorContext.RENAME_ALBUM, null))
        assertEquals(HttpFailure.OffsetConflict(17), mapHttpFailure(409, null, ErrorContext.UPLOAD, 17))
        assertEquals(HttpFailure.Error(ErrorCode.X1), mapHttpFailure(409, null, ErrorContext.UPLOAD, -1))
        assertEquals(HttpFailure.Error(ErrorCode.C6), mapHttpFailure(500, "E-C6", ErrorContext.REQUEST, null))
        assertEquals(HttpFailure.Error(ErrorCode.C1), mapHttpFailure(503, "E-C1", ErrorContext.REQUEST, null))
        assertEquals(HttpFailure.Error(ErrorCode.C3), mapHttpFailure(503, "E-C3", ErrorContext.REQUEST, null))
    }

    @Test
    fun onlyTheCatalogsThreeAttemptFailuresBecomePermanent() {
        val limited = setOf(ErrorCode.C6, ErrorCode.F2, ErrorCode.X1)
        for (code in ErrorCode.entries) {
            assertEquals(code.errorClass, code.classAfterAttempts(2))
            assertEquals(if (code in limited) ErrorClass.PERMANENT else code.errorClass, code.classAfterAttempts(3))
        }
    }
}
