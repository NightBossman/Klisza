package pl.nightbosman.klisza.ciemnia

import android.content.Context
import android.database.sqlite.SQLiteException
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import pl.nightbosman.klisza.BuildConfig
import pl.nightbosman.klisza.core.data.EnqueueResult
import pl.nightbosman.klisza.core.data.HubTransferEntry
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.data.TransferEvent
import pl.nightbosman.klisza.core.data.TransferQueue
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.QueueMode
import pl.nightbosman.klisza.core.transfer.*

internal enum class CiemniaStatus { UNPAIRED, UNREACHABLE, CONNECTED, TRANSFERRING, ERROR }
internal enum class HubTransferAction { PAUSE, RESUME, CANCEL, RETRY_FAILED, SEND_NOW, SKIP, REMOVE }

internal data class CiemniaIndicator internal constructor(
    val status: CiemniaStatus = CiemniaStatus.UNPAIRED,
    val showNew: Boolean = true,
    val progress: Float? = null,
) {
    companion object {
        fun resolve(paired: Boolean, opened: Boolean, visible: Boolean, recentlyReached: Boolean,
            progress: Float? = null, permanentQueueError: Boolean = false): CiemniaIndicator {
            val status = when {
                !paired -> CiemniaStatus.UNPAIRED
                permanentQueueError -> CiemniaStatus.ERROR
                progress != null -> CiemniaStatus.TRANSFERRING
                visible || recentlyReached -> CiemniaStatus.CONNECTED
                else -> CiemniaStatus.UNREACHABLE
            }
            return CiemniaIndicator(status, showNew = !paired && !opened, progress = progress)
        }
    }
}

internal sealed interface PairingStep {
    data object Idle : PairingStep
    data class Confirm(val name: String) : PairingStep
    data object Connecting : PairingStep
    data object Verifying : PairingStep
    data object Success : PairingStep
    data object InvalidCode : PairingStep
    data class Failure(val code: ErrorCode) : PairingStep
}

internal data class CiemniaSettingsState(
    val device: PairedDevice? = null,
    val saving: Boolean = false,
    val storageFailed: Boolean = false,
    val queueMode: QueueMode = QueueMode.IMMEDIATE,
    val queueSettingsFailed: Boolean = false,
    val sendNotice: Boolean = true,
)

internal data class CiemniaState(
    val device: PairedDevice? = null,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val storageFailed: Boolean = false,
    val opened: Boolean = false,
    val step: PairingStep = PairingStep.Idle,
    val discovered: List<CiemniaAddress> = emptyList(),
    val recentlyReached: Boolean = false,
    val connectionError: ErrorCode? = null,
    val connection: CiemniaConnection.Connected? = null,
    val queueMode: QueueMode = QueueMode.IMMEDIATE,
    val batchProgress: BatchProgress? = null,
    val activeBatchId: String? = null,
    val transferError: ErrorCode? = null,
    val hasFailedTransfers: Boolean = false,
    val queueSettingsFailed: Boolean = false,
    val eventLogFailed: Boolean = false,
    val sendNotice: Boolean = true,
) {
    val transferProgress get() = batchProgress?.percent?.div(100f)
    val transferring get() = activeBatchId != null || batchProgress != null
    val indicator: CiemniaIndicator
        get() = CiemniaIndicator.resolve(device != null, opened, discovered.isNotEmpty(), recentlyReached,
            transferProgress, hasFailedTransfers || transferError?.errorClass == ErrorClass.PERMANENT)
    fun toSettingsState() = CiemniaSettingsState(device, saving, storageFailed, queueMode, queueSettingsFailed, sendNotice)
}

internal data class DiagnosticsState(
    val checks: List<DiagnosticCheck> = emptyList(),
    val running: Boolean = false,
    val canMeasure: Boolean = false,
    val measuring: Boolean = false,
    val bytesPerSecond: Long? = null,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal class CiemniaViewModel(context: Context, private val store: PairingStore,
    private val queue: TransferQueue? = null, private val transferWork: CiemniaTransferWork? = null,
    private val settings: SettingsRepository? = null) : ViewModel() {
    private val client = CiemniaClient(context)
    private val deviceName = context.applicationContext.let { app -> { deviceDisplayName(app) } }
    private val preferences = context.getSharedPreferences("ciemnia-ui", Context.MODE_PRIVATE)
    private val mutableState = MutableStateFlow(CiemniaState(loading = true, opened = preferences.getBoolean("opened", false)))
    val state = mutableState.asStateFlow()
    // Keep high-frequency transfer progress outside CiemniaState so hub and settings do not recompose per tick.
    val batchProgress: StateFlow<BatchProgress?> = transferWork?.progress ?: MutableStateFlow(null)
    val settingsState: StateFlow<CiemniaSettingsState> = state.map { it.toSettingsState() }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), mutableState.value.toSettingsState())
    val indicator: StateFlow<CiemniaIndicator> = combine(state, batchProgress) { s, progress ->
        CiemniaIndicator.resolve(s.device != null, s.opened, s.discovered.isNotEmpty(), s.recentlyReached,
            progress?.percent?.div(100f), s.hasFailedTransfers || s.transferError?.errorClass == ErrorClass.PERMANENT)
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, mutableState.value.indicator)
    private val foreground = MutableStateFlow(false)
    private val hubVisible = MutableStateFlow(false)
    private val refresh = MutableStateFlow(0L)
    private val diagnosticState = MutableStateFlow(DiagnosticsState())
    val diagnostics = diagnosticState.asStateFlow()
    private var diagnosticJob: Job? = null
    private var diagnosticTarget: Pair<PairedDevice, CiemniaAddress>? = null
    private val pending = (queue?.hasPendingBatches ?: flowOf(false))
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    private val mode = (settings?.settings?.map { it.queueMode } ?: flowOf(QueueMode.IMMEDIATE))
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val sendNotice = settings?.settings?.map { it.sendNotice } ?: flowOf(true)
    private var pendingCode: PairingCode? = null
    private var expiry: Job? = null
    private var lastReachedAt: Long? = null
    val canEnqueue get() = queue != null
    val canSendInBackground get() = transferWork != null
    internal fun lastMeasuredThroughput(): Long? = state.value.device?.ciemniaId?.let {
        preferences.getLong("throughput_$it", 0).takeIf { rate -> rate > 0 }
    }
    internal fun archiveRenameReceiver(): String? = state.value.device?.ciemniaId?.takeIf {
        transferWork != null && preferences.getString("layout_$it", null) == SubfolderLayout.BY_ALBUM.name
    }

    internal suspend fun renameAlbumOnPc(receiver: String, albumId: String, name: String) =
        transferWork?.renameAlbum(receiver, albumId, name) == true
    val batches = queue?.hubBatches ?: flowOf(emptyList())
    val eventLog = queue?.eventLog ?: flowOf(emptyList())
    val transferErrors = queue?.hubErrors ?: flowOf(emptyList())
    fun batchEntries(batchId: String, limit: Int = -1, errorCode: String? = null) =
        queue?.hubEntries(batchId, limit, errorCode) ?: flowOf(emptyList())
    suspend fun findGridTarget(mediaId: String) = queue?.hubGridTarget(mediaId)

    suspend fun checkPresence(entry: HubTransferEntry): Boolean {
        val snapshot = state.value
        val device = snapshot.device?.takeIf { it.ciemniaId == entry.receiptCiemniaId }
            ?: throw ProtocolFailure(ErrorCode.S2)
        val hash = entry.receiptHash ?: throw ProtocolFailure()
        val present = client.checkPresence(device, snapshot.discovered, hash)
        if (state.value.device?.deviceId != device.deviceId) throw ProtocolFailure(ErrorCode.S2)
        return present
    }

    init {
        viewModelScope.launch {
            try {
                val device = store.read()
                mutableState.update { it.copy(device = device, loading = false) }
            } catch (_: IOException) {
                mutableState.update { it.copy(storageFailed = true, loading = false) }
            }
        }
        viewModelScope.launch {
            val paired = state.map { it.device }.distinctUntilChangedBy { it?.deviceId }
            combine(foreground, pending, paired) { active, queued, device -> device.takeIf { active || queued } }
                .distinctUntilChangedBy { it?.deviceId }.collectLatest { device ->
                    mutableState.update { it.copy(discovered = emptyList()) }
                    if (device != null) monitor(device)
                }
        }
        viewModelScope.launch {
            val failed = queue?.hasFailedTransfers ?: flowOf(false)
            combine(mode, failed, ::Pair).collect { (choice, failed) ->
                mutableState.update { it.copy(queueMode = choice ?: it.queueMode, hasFailedTransfers = failed) }
            }
        }
        viewModelScope.launch { sendNotice.collect { shown -> mutableState.update { it.copy(sendNotice = shown) } } }
        if (transferWork != null) viewModelScope.launch {
            val activeBatch = transferWork.progress.map { it?.batchId }.distinctUntilChanged()
            combine(activeBatch, queue?.transferError ?: flowOf(null), ::Pair).collect { (batchId, code) ->
                val error = code?.let(ERROR_CODES_BY_WIRE::get)
                mutableState.update { it.copy(activeBatchId = batchId, transferError = error) }
            }
        }
    }

    suspend fun enqueue(ids: List<String>, approvedPrivate: Set<String>, omitPrivate: Boolean): EnqueueResult =
        queue?.enqueue(ids, approvedPrivate, omitPrivate) ?: EnqueueResult.Empty

    suspend fun enqueueMissingArchive(albumId: String): EnqueueResult =
        queue?.enqueueMissingArchive(albumId) ?: EnqueueResult.Empty

    fun requestQueue() {
        viewModelScope.launch { transferWork?.request(includePaused = false) }
    }

    fun requestAvailableTransfer(receiverId: String) {
        viewModelScope.launch { transferWork?.request(receiverId) }
    }

    fun retryConnection() {
        refresh.update { it + 1 }
        transferWork?.kick()
    }

    fun retryTransferError(batchId: String, code: ErrorCode) {
        val receiver = state.value.device?.ciemniaId ?: return
        viewModelScope.launch { transferWork?.retryError(receiver, batchId, code) }
    }

    fun transferAction(action: HubTransferAction, batchId: String, fileId: String? = null) {
        val work = transferWork ?: return
        viewModelScope.launch {
            when (action) {
                HubTransferAction.PAUSE -> work.pause(batchId, onlyIfActive = false)
                HubTransferAction.RESUME -> work.resume(batchId)
                HubTransferAction.CANCEL -> work.discard(batchId)
                HubTransferAction.RETRY_FAILED -> state.value.device?.ciemniaId?.let { work.retryFailed(it, batchId) }
                HubTransferAction.SEND_NOW -> if (fileId != null) work.sendNow(batchId, fileId)
                HubTransferAction.SKIP, HubTransferAction.REMOVE -> if (fileId != null) {
                    work.discard(batchId, fileId, remove = action == HubTransferAction.REMOVE)
                }
            }
        }
    }

    fun setQueueMode(mode: QueueMode) = updateQueueSettings { it.copy(queueMode = mode) }

    fun setSendNotice(shown: Boolean) = updateQueueSettings { it.copy(sendNotice = shown) }

    private fun updateQueueSettings(change: (AppSettings) -> AppSettings) {
        val repository = settings ?: return
        viewModelScope.launch {
            try {
                repository.update(change)
                mutableState.update { it.copy(queueSettingsFailed = false) }
            } catch (_: IOException) {
                mutableState.update { it.copy(queueSettingsFailed = true) }
            }
        }
    }

    fun foreground(active: Boolean) {
        if (active && lastReachedAt?.let { SystemClock.elapsedRealtime() - it >= REACHABLE_MS } == true) {
            mutableState.update { it.copy(recentlyReached = false) }
        }
        foreground.value = active
        transferWork?.foreground(active)
    }

    fun openHub() {
        if (!state.value.opened) {
            preferences.edit().putBoolean("opened", true).apply()
            mutableState.update { it.copy(opened = true) }
        }
        hubVisible.value = true
    }

    fun offerPairing(value: String) {
        if (state.value.saving) return
        val code = PairingCode.parse(value)
        pendingCode = code
        mutableState.update {
            it.copy(step = code?.let { candidate -> PairingStep.Confirm(candidate.name) } ?: PairingStep.InvalidCode)
        }
    }

    fun closeHub() {
        hubVisible.value = false
        clearDiagnostics()
    }

    fun runDiagnostics() {
        val device = state.value.device ?: return
        clearDiagnostics()
        diagnosticState.value = DiagnosticsState(running = true)
        diagnosticJob = viewModelScope.launch {
            val address = client.diagnose(device, discover = {
                withTimeoutOrNull(3_000) {
                    state.map { it.discovered }.first { it.isNotEmpty() }
                }.orEmpty()
            }, report = { if (isActive) reportDiagnostic(it) })
            diagnosticTarget = address?.let { device to it }
            logDiagnostic(TransferEvent.DIAGNOSTICS_FINISHED, diagnosticState.value.checks.firstNotNullOfOrNull { it.code })
            diagnosticState.update { it.copy(running = false, canMeasure = diagnosticTarget != null) }
        }
    }

    fun measureThroughput() {
        val (device, address) = diagnosticTarget ?: return
        if (diagnosticJob?.isActive == true || state.value.device?.deviceId != device.deviceId) return
        diagnosticState.update {
            it.copy(measuring = true, bytesPerSecond = null,
                checks = it.checks.filterNot { check -> check.step == DiagnosticStep.THROUGHPUT })
        }
        diagnosticJob = viewModelScope.launch {
            try {
                val rate = client.measureThroughput(device, address)
                if (rate > 0) preferences.edit().putLong("throughput_${device.ciemniaId}", rate).apply()
                diagnosticState.update { it.copy(bytesPerSecond = rate) }
                reportDiagnostic(DiagnosticCheck(DiagnosticStep.THROUGHPUT))
                logDiagnostic(TransferEvent.THROUGHPUT_FINISHED)
            } catch (failure: ProtocolFailure) {
                reportDiagnostic(DiagnosticCheck(DiagnosticStep.THROUGHPUT, failure.code))
                logDiagnostic(TransferEvent.THROUGHPUT_FINISHED, failure.code)
            } finally {
                if (isActive) diagnosticState.update { it.copy(measuring = false) }
            }
        }
    }

    fun clearDiagnostics() {
        diagnosticJob?.cancel()
        diagnosticJob = null
        diagnosticTarget = null
        diagnosticState.value = DiagnosticsState()
    }

    private fun reportDiagnostic(check: DiagnosticCheck) {
        diagnosticState.update {
            it.copy(checks = (it.checks.filterNot { result -> result.step == check.step } + check).sortedBy { result -> result.step })
        }
    }

    private suspend fun logDiagnostic(event: TransferEvent, code: ErrorCode? = null) {
        try {
            queue?.recordEvent(event, code?.wireCode)
            mutableState.update { if (it.eventLogFailed) it.copy(eventLogFailed = false) else it }
        } catch (_: SQLiteException) {
            mutableState.update { it.copy(eventLogFailed = true) }
        }
    }

    fun dismissPairing() {
        pendingCode = null
        if (!state.value.saving) mutableState.update { it.copy(step = PairingStep.Idle) }
    }

    fun confirmPairing() {
        val code = pendingCode ?: return
        val previous = state.value
        if (previous.saving || previous.loading) return
        pendingCode = null
        mutableState.update { it.copy(saving = true, step = PairingStep.Connecting) }
        viewModelScope.launch {
            var oldDevice: PairedDevice? = null
            try {
                when (val result = client.pair(code, deviceName(), BuildConfig.VERSION_NAME,
                    onConnect = { mutableState.update { it.copy(step = PairingStep.Connecting) } },
                    onVerify = { mutableState.update { it.copy(step = PairingStep.Verifying) } })) {
                    is PairingResult.Failed -> mutableState.update { it.copy(step = PairingStep.Failure(result.code)) }
                    is PairingResult.Paired -> {
                        store.save(result.device)
                        mutableState.update { it.copy(device = result.device, step = PairingStep.Success,
                            discovered = emptyList(), connectionError = null, connection = null, storageFailed = false) }
                        reached(result.device)
                        oldDevice = previous.device?.takeIf { it.fingerprint != result.device.fingerprint }
                    }
                }
            } catch (_: IOException) {
                mutableState.update { it.copy(step = PairingStep.Idle, storageFailed = true) }
            } finally {
                mutableState.update { it.copy(saving = false) }
            }
            oldDevice?.let { client.forget(it, previous.discovered) }
        }
    }

    fun forget() {
        val current = state.value
        if (current.loading || current.saving || (current.device == null && !current.storageFailed)) return
        mutableState.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                store.forget(current.device?.deviceId)
                expiry?.cancel()
                lastReachedAt = null
                mutableState.update { it.copy(device = null, step = PairingStep.Idle, discovered = emptyList(),
                    recentlyReached = false, connectionError = null, storageFailed = false, saving = false,
                    transferError = null, connection = null) }
                current.device?.let { client.forget(it, current.discovered) }
            } catch (_: IOException) {
                mutableState.update { it.copy(storageFailed = true, saving = false) }
            }
        }
    }

    fun setManualAddress(address: CiemniaAddress?) {
        val current = state.value
        val device = current.device ?: return
        if (current.saving) return
        mutableState.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                store.setManualAddress(device.deviceId, address)?.let { updated ->
                    mutableState.update { it.copy(device = updated, storageFailed = false) }
                    refresh.update { it + 1 }
                    transferWork?.kick()
                }
            } catch (_: IOException) {
                mutableState.update { it.copy(storageFailed = true) }
            } finally {
                mutableState.update { it.copy(saving = false) }
            }
        }
    }

    private suspend fun monitor(device: PairedDevice) = coroutineScope {
        val discovery = (transferWork?.addresses(device) ?: client.discover(flowOf(true), flowOf(false), flowOf(device.fingerprint)))
            .onEach { addresses ->
                mutableState.update { it.copy(discovered = addresses) }
            }.stateIn(this, SharingStarted.Eagerly, emptyList())
        val changes = combine(client.watchWifiAvailability(), discovery, refresh, ::Triple)
        val polling = combine(hubVisible, foreground) { open, active -> open && active }.distinctUntilChanged()
        var lastCheck: Triple<Boolean, List<CiemniaAddress>, Long>? = null
        combine(changes, polling, ::Pair).collectLatest { (change, poll) ->
            if (!poll && change == lastCheck) return@collectLatest
            do {
                lastCheck = change
                val started = SystemClock.elapsedRealtime()
                val current = state.value.device?.takeIf { it.deviceId == device.deviceId } ?: return@collectLatest
                checkConnection(current, change.second, poll)
                if (poll) delay((HUB_REFRESH_MS - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(0))
            } while (poll)
        }
    }

    private suspend fun checkConnection(device: PairedDevice, addresses: List<CiemniaAddress>, poll: Boolean) {
        when (val result = client.connect(device, addresses, measurePing = poll)) {
            is CiemniaConnection.Failed -> mutableState.update {
                it.copy(connectionError = result.code, connection = null)
            }
            is CiemniaConnection.Connected -> {
                reached(device)
                val layout = "layout_${device.ciemniaId}"
                result.status?.subfolderLayout?.name?.let { name ->
                    if (preferences.getString(layout, null) != name) preferences.edit().putString(layout, name).apply()
                }
                transferWork?.requestReceiptRecovery(device)
                mutableState.update { it.copy(connection = result) }
                if (device.addresses.lastSuccessful != result.address) rememberAddress(device, result.address)
            }
        }
    }

    private suspend fun rememberAddress(device: PairedDevice, address: CiemniaAddress) {
        try {
            store.rememberAddress(device.deviceId, address)?.let { updated ->
                mutableState.update { if (it.device?.deviceId == device.deviceId) it.copy(device = updated) else it }
            }
        } catch (_: IOException) {
            mutableState.update { if (it.device?.deviceId == device.deviceId) it.copy(storageFailed = true) else it }
        }
    }

    private fun reached(device: PairedDevice) {
        expiry?.cancel()
        lastReachedAt = SystemClock.elapsedRealtime()
        mutableState.update { it.copy(recentlyReached = true, connectionError = null) }
        expiry = viewModelScope.launch {
            delay(REACHABLE_MS)
            mutableState.update { if (it.device?.deviceId == device.deviceId) it.copy(recentlyReached = false) else it }
        }
    }

    private companion object {
        const val REACHABLE_MS = 60_000L
        const val HUB_REFRESH_MS = 10_000L
        val ERROR_CODES_BY_WIRE = ErrorCode.entries.associateBy { it.wireCode }
    }
}
