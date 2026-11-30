package pl.nightbosman.klisza.ciemnia

import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.BuildConfig
import pl.nightbosman.klisza.core.data.EnqueueResult
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.data.TransferQueue
import pl.nightbosman.klisza.core.model.QueueMode
import pl.nightbosman.klisza.core.transfer.*

internal enum class CiemniaStatus { UNPAIRED, UNREACHABLE, CONNECTED, TRANSFERRING, ERROR }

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
    val queuePending: Boolean = false,
    val queueMode: QueueMode = QueueMode.IMMEDIATE,
    val transferProgress: Float? = null,
    val transferError: ErrorCode? = null,
    val hasFailedTransfers: Boolean = false,
    val queueSettingsFailed: Boolean = false,
) {
    val indicator: CiemniaIndicator
        get() = CiemniaIndicator.resolve(device != null, opened, discovered.isNotEmpty(), recentlyReached,
            transferProgress, hasFailedTransfers || transferError?.errorClass == ErrorClass.PERMANENT)
}

internal class CiemniaViewModel(context: Context, private val store: PairingStore,
    private val queue: TransferQueue? = null, private val sender: CiemniaQueueSender? = null,
    private val settings: SettingsRepository? = null) : ViewModel() {
    private val client = CiemniaClient(context)
    private val preferences = context.getSharedPreferences("ciemnia-ui", Context.MODE_PRIVATE)
    private val mutableState = MutableStateFlow(CiemniaState(loading = true, opened = preferences.getBoolean("opened", false)))
    val state = mutableState.asStateFlow()
    private val foreground = MutableStateFlow(false)
    private val refresh = MutableStateFlow(0L)
    private val manualSend = MutableStateFlow(0L)
    private val pending = (queue?.hasPendingBatches ?: flowOf(false))
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    private val mode = (settings?.settings?.map { it.queueMode } ?: flowOf(QueueMode.IMMEDIATE))
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private var pendingCode: PairingCode? = null
    private var expiry: Job? = null
    private var lastReachedAt: Long? = null
    val canEnqueue get() = queue != null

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
            combine(pending, mode, failed) { queued, choice, failed -> Triple(queued, choice, failed) }
                .collect { (queued, choice, failed) ->
                    if (!queued) manualSend.value = 0L
                    mutableState.update { it.copy(queuePending = queued, queueMode = choice ?: it.queueMode,
                        hasFailedTransfers = failed) }
                }
        }
        if (sender != null) viewModelScope.launch { observeTransfers(sender) }
    }

    suspend fun enqueue(ids: List<String>, approvedPrivate: Set<String>, omitPrivate: Boolean): EnqueueResult =
        queue?.enqueue(ids, approvedPrivate, omitPrivate) ?: EnqueueResult.Empty

    fun requestTransfer() {
        if (state.value.transferProgress == null) manualSend.update { it + 1 }
    }

    fun setQueueMode(mode: QueueMode) {
        val repository = settings ?: return
        viewModelScope.launch {
            try {
                repository.update { it.copy(queueMode = mode) }
                mutableState.update { it.copy(queueSettingsFailed = false) }
            } catch (_: IOException) {
                mutableState.update { it.copy(queueSettingsFailed = true) }
            }
        }
    }

    private suspend fun observeTransfers(sender: CiemniaQueueSender) {
        val pairing = state.map { it.device?.takeUnless { _ -> it.saving }?.deviceId }.distinctUntilChanged()
        val readiness = combine(foreground, pending, mode, manualSend, pairing) { visible, queued, choice, manual, id ->
            if (id != null && visible && queued && choice != null && (choice == QueueMode.IMMEDIATE || manual > 0)) {
                id to manual
            } else null
        }.distinctUntilChanged()
        val discovery = state.map { it.discovered }.distinctUntilChanged()
        combine(readiness, client.watchWifiAvailability(), discovery) { target, wifi, addresses ->
            target?.takeIf { wifi }?.let { it to addresses }
        }.distinctUntilChanged().collectLatest { attempt ->
            if (attempt == null) return@collectLatest
            val (target, addresses) = attempt
            val device = state.value.device?.takeIf { it.deviceId == target.first } ?: return@collectLatest
            mutableState.update { it.copy(transferError = null) }
            fun progress(value: Float?) {
                mutableState.update { it.copy(transferProgress = value) }
            }
            val first = sender.drain(client, device, addresses, ::progress)
            val error = if (first == ErrorCode.N5) {
                delay(350)
                sender.drain(client, device, addresses, ::progress)
            } else first
            mutableState.update { it.copy(transferError = error) }
        }
    }

    fun foreground(active: Boolean) {
        if (active && lastReachedAt?.let { SystemClock.elapsedRealtime() - it >= REACHABLE_MS } == true) {
            mutableState.update { it.copy(recentlyReached = false) }
        }
        foreground.value = active
    }

    fun openHub() {
        if (!state.value.opened) {
            preferences.edit().putBoolean("opened", true).apply()
            mutableState.update { it.copy(opened = true) }
        }
        refresh.update { it + 1 }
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
                val name = listOf(Build.MANUFACTURER, Build.MODEL).distinct().joinToString(" ").trim()
                when (val result = client.pair(code, name.ifBlank { "Android" }, BuildConfig.VERSION_NAME,
                    onConnect = { mutableState.update { it.copy(step = PairingStep.Connecting) } },
                    onVerify = { mutableState.update { it.copy(step = PairingStep.Verifying) } })) {
                    is PairingResult.Failed -> mutableState.update { it.copy(step = PairingStep.Failure(result.code)) }
                    is PairingResult.Paired -> {
                        store.save(result.device)
                        mutableState.update { it.copy(device = result.device, step = PairingStep.Success,
                            discovered = emptyList(), connectionError = null, storageFailed = false) }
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
                    transferError = null) }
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
                }
            } catch (_: IOException) {
                mutableState.update { it.copy(storageFailed = true) }
            } finally {
                mutableState.update { it.copy(saving = false) }
            }
        }
    }

    private suspend fun monitor(device: PairedDevice) = coroutineScope {
        val discovery = client.discover(flowOf(true), flowOf(false), flowOf(device.fingerprint))
            .onEach { addresses ->
                mutableState.update { it.copy(discovered = addresses) }
            }.stateIn(this, SharingStarted.Eagerly, emptyList())
        combine(client.watchWifiAvailability(), discovery, refresh) { _, addresses, _ -> addresses }
            .collectLatest { addresses ->
                val current = state.value.device?.takeIf { it.deviceId == device.deviceId } ?: return@collectLatest
                when (val result = client.connect(current, addresses)) {
                    is CiemniaConnection.Failed -> mutableState.update { it.copy(connectionError = result.code) }
                    is CiemniaConnection.Connected -> {
                        reached(current)
                        if (current.addresses.lastSuccessful != result.address) rememberAddress(current, result.address)
                    }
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
    }
}
