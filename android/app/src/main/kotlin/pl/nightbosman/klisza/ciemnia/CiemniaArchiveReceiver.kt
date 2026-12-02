package pl.nightbosman.klisza.ciemnia

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withTimeoutOrNull
import pl.nightbosman.klisza.core.transfer.CiemniaAddress
import pl.nightbosman.klisza.core.transfer.CiemniaClient
import pl.nightbosman.klisza.core.transfer.ErrorCode
import pl.nightbosman.klisza.core.transfer.PairedDevice
import pl.nightbosman.klisza.core.transfer.ProtocolFailure

internal suspend fun <T> CiemniaClient.withArchiveAddresses(device: PairedDevice,
    call: suspend (List<CiemniaAddress>) -> T): T {
    try {
        return call(emptyList())
    } catch (failure: ProtocolFailure) {
        if (failure.code !in setOf(ErrorCode.N3, ErrorCode.N4)) throw failure
        val addresses = withTimeoutOrNull(1_500) {
            discover(flowOf(true), flowOf(false), flowOf(device.fingerprint)).first { it.isNotEmpty() }
        } ?: throw failure
        return call(addresses)
    }
}
