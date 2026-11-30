package pl.nightbosman.klisza.ciemnia

import kotlin.random.Random
import pl.nightbosman.klisza.core.transfer.ErrorClass
import pl.nightbosman.klisza.core.transfer.ErrorCode

private const val MAX_RETRY_DELAY_MS = 15 * 60_000L

internal data class TransferRetry(val errorClass: ErrorClass, val attempts: Int, val retryAtMs: Long?)

internal fun transferRetry(code: ErrorCode, previousCode: String?, previousAttempts: Int, now: Long,
    jitter: Double = Random.nextDouble()): TransferRetry {
    val attempts = if (previousCode == code.wireCode) previousAttempts.coerceIn(0, Int.MAX_VALUE - 1) + 1 else 1
    val errorClass = code.classAfterAttempts(attempts)
    val retryAt = if (errorClass == ErrorClass.TRANSIENT) {
        val base = (5_000L shl (attempts - 1).coerceAtMost(8)).coerceAtMost(MAX_RETRY_DELAY_MS)
        val low = base * 0.8
        val high = (base * 1.2).coerceAtMost(MAX_RETRY_DELAY_MS.toDouble())
        now + (low + (high - low) * jitter).toLong()
    } else null
    return TransferRetry(errorClass, attempts, retryAt)
}
