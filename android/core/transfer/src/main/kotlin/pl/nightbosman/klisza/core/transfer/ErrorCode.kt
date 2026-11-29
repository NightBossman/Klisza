package pl.nightbosman.klisza.core.transfer

enum class ErrorClass { TRANSIENT, WAIT, PERMANENT }

enum class ErrorCode(
    val errorClass: ErrorClass,
    private val transientAttempts: Int? = null,
) {
    N1(ErrorClass.WAIT),
    N2(ErrorClass.WAIT),
    N3(ErrorClass.WAIT),
    N4(ErrorClass.TRANSIENT),
    N5(ErrorClass.TRANSIENT),
    S1(ErrorClass.PERMANENT),
    S2(ErrorClass.PERMANENT),
    S3(ErrorClass.PERMANENT),
    S4(ErrorClass.PERMANENT),
    C1(ErrorClass.WAIT),
    C2(ErrorClass.PERMANENT),
    C3(ErrorClass.PERMANENT),
    C4(ErrorClass.PERMANENT),
    C5(ErrorClass.PERMANENT),
    C6(ErrorClass.TRANSIENT, 3),
    F1(ErrorClass.PERMANENT),
    F2(ErrorClass.TRANSIENT, 3),
    F3(ErrorClass.PERMANENT),
    F4(ErrorClass.PERMANENT),
    A1(ErrorClass.TRANSIENT),
    A2(ErrorClass.PERMANENT),
    A3(ErrorClass.PERMANENT),
    X1(ErrorClass.TRANSIENT, 3);

    val wireCode: String get() = "E-$name"

    fun classAfterAttempts(failedAttempts: Int): ErrorClass =
        if (transientAttempts != null && failedAttempts >= transientAttempts) ErrorClass.PERMANENT
        else errorClass
}

internal enum class ErrorContext { REQUEST, PAIRING, UPLOAD, RENAME_ALBUM }

internal sealed interface HttpFailure {
    data class Error(val code: ErrorCode) : HttpFailure
    data class OffsetConflict(val receivedBytes: Long) : HttpFailure
}

internal fun mapHttpFailure(
    status: Int,
    wireCode: String?,
    context: ErrorContext,
    receivedBytes: Long?,
): HttpFailure {
    val code = when (status) {
        401 -> if (context == ErrorContext.PAIRING) ErrorCode.S4 else ErrorCode.S2
        403 -> ErrorCode.C4
        409 -> when (context) {
            ErrorContext.UPLOAD -> {
                if (receivedBytes != null && receivedBytes >= 0) {
                    return HttpFailure.OffsetConflict(receivedBytes)
                }
                ErrorCode.X1
            }
            ErrorContext.RENAME_ALBUM -> ErrorCode.C5
            else -> ErrorCode.X1
        }
        413 -> ErrorCode.F4
        415 -> ErrorCode.F3
        422 -> ErrorCode.F2
        426 -> ErrorCode.S3
        500 -> if (wireCode == ErrorCode.C6.wireCode) ErrorCode.C6 else ErrorCode.X1
        503 -> when (wireCode) {
            ErrorCode.C1.wireCode -> ErrorCode.C1
            ErrorCode.C3.wireCode -> ErrorCode.C3
            else -> ErrorCode.X1
        }
        507 -> ErrorCode.C2
        else -> ErrorCode.X1
    }
    return HttpFailure.Error(code)
}
