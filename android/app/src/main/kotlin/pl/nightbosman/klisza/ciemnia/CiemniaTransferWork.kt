package pl.nightbosman.klisza.ciemnia

import android.os.SystemClock
import java.util.UUID

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.data.TransferQueue
import pl.nightbosman.klisza.core.model.QueueMode
import pl.nightbosman.klisza.core.transfer.CiemniaClient
import pl.nightbosman.klisza.core.transfer.ErrorCode
import pl.nightbosman.klisza.core.transfer.CiemniaConnection
import pl.nightbosman.klisza.core.transfer.PairedDevice
import pl.nightbosman.klisza.core.transfer.PairingStore
import pl.nightbosman.klisza.core.transfer.ProtocolFailure

private const val TRANSFER_WORK = "ciemnia-transfer"
private val transferConstraints = Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()
private class TransferInterruptedByAction : CancellationException()

internal data class BatchProgress(val batchId: String, val completed: Int, val total: Int, val percent: Int,
    val bytesPerSecond: Long = 0, val entireBatch: Boolean = true)

@OptIn(ExperimentalCoroutinesApi::class)
internal class CiemniaTransferWork(private val context: Context, private val queue: TransferQueue,
    private val settings: SettingsRepository, private val store: PairingStore, private val sender: CiemniaQueueSender,
    private val notifications: TransferNotifications) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val manager by lazy { WorkManager.getInstance(context) }
    private val client = CiemniaClient(context)
    private val mutex = Mutex()
    private val controlMutex = Mutex()
    private val scannedVolumes = Channel<Set<String>>(Channel.CONFLATED)
    private val availabilityMutex = Mutex()
    private var announcedReceiver: String? = null
    private val activeAttempt = MutableStateFlow<Pair<String, Job>?>(null)
    private val visible = MutableStateFlow(false)
    private val paired = store.pairingChanges.map { readPaired() }
        .shareIn(appScope, SharingStarted.Eagerly, replay = 1)
    private val eligible = combine(queue.hasUnpausedBatches, queue.hasRequestedBatches,
        settings.settings.map { it.queueMode }.distinctUntilChanged()) { pending, requested, mode ->
        requested || pending && mode == QueueMode.IMMEDIATE
    }.distinctUntilChanged()
    private val watchAvailability = combine(queue.hasUnpausedBatches, notifications.availabilityEnabled) { pending, enabled ->
        pending && enabled
    }.distinctUntilChanged()
    private val targets = combine(eligible, watchAvailability, paired) { allowed, watch, device ->
        device.takeIf { allowed || watch }
    }
        .distinctUntilChangedBy { it?.deviceId }
        .shareIn(appScope, SharingStarted.Eagerly, replay = 1)
    private val discoveries = combine(visible, eligible, watchAvailability, paired) { foreground, allowed, watch, device ->
        device.takeIf { foreground || allowed || watch }
    }.distinctUntilChangedBy { it?.deviceId }.flatMapLatest { device ->
        if (device == null) flowOf(null to emptyList())
        else client.discover(flowOf(true), flowOf(false), flowOf(device.fingerprint))
            .map { device.deviceId to it }
    }.stateIn(appScope, SharingStarted.Eagerly, null to emptyList())

    private val mutableProgress = MutableStateFlow<BatchProgress?>(null)
    val progress = mutableProgress.asStateFlow()

    init {
        appScope.launch {
            queue.hasAutomaticArchivePending.filter { it }.collect { CiemniaArchiveBatchWorker.schedule(context) }
        }
        appScope.launch {
            for (volumes in scannedVolumes) {
                try {
                    mutex.withLock {
                        controlMutex.withLock {
                            for (batchId in sender.failMissingSources(volumes)) {
                                notifications.failed(batchId, ErrorCode.F1, terminal = true)
                            }
                        }
                    }
                } catch (_: SQLiteException) {
                    // The next completed scan retries without changing the saved queue.
                }
            }
        }
        appScope.launch {
            targets.collectLatest { device ->
                if (device == null) {
                    manager.cancelAllWorkByTag(TRANSFER_WORK).await()
                } else {
                    val periodic = PeriodicWorkRequestBuilder<CiemniaTransferWorker>(30, TimeUnit.MINUTES)
                        .setInitialDelay(30, TimeUnit.MINUTES).setConstraints(transferConstraints).addTag(TRANSFER_WORK).build()
                    manager.enqueueUniquePeriodicWork("$TRANSFER_WORK-periodic", ExistingPeriodicWorkPolicy.KEEP, periodic).await()
                    scheduleNow()
                    combine(client.watchUnmeteredWifi(), addresses(device)) { wifi, _ -> wifi }
                        .drop(1).collect { if (it) scheduleNow() }
                }
            }
        }
        appScope.launch {
            combine(watchAvailability, paired) { enabled, device -> device.takeIf { enabled } }
                .distinctUntilChangedBy { it?.deviceId }.collectLatest { device ->
                    if (device == null) {
                        availabilityMutex.withLock { clearAvailability() }
                    } else {
                        combine(client.watchUnmeteredWifi(), addresses(device)) { wifi, addresses -> wifi to addresses }
                            .distinctUntilChanged().collectLatest { (wifi, _) ->
                                if (wifi) checkAvailability(device)
                                else availabilityMutex.withLock { clearAvailability() }
                            }
                    }
                }
        }
    }

    fun addresses(device: PairedDevice) = discoveries.map { (id, addresses) ->
        addresses.takeIf { id == device.deviceId }.orEmpty()
    }.distinctUntilChanged()

    fun foreground(active: Boolean) {
        visible.value = active
        if (active) kick()
    }

    fun checkMissingSources(volumes: Set<String>) {
        scannedVolumes.trySend(volumes)
        requestReceiptRecovery()
    }

    fun requestReceiptRecovery(device: PairedDevice? = null) {
        appScope.launch {
            val receiver = device ?: readPaired() ?: return@launch
            CiemniaReceiptRecoveryWorker.request(context, receiver.ciemniaId)
        }
    }

    suspend fun renameAlbum(receiver: String, albumId: String, name: String): Boolean {
        if (readPaired()?.ciemniaId != receiver) return false
        CiemniaAlbumRenameWorker.enqueue(context, receiver, UUID.fromString(albumId), name)
        return true
    }

    fun kick() {
        if (targets.replayCache.lastOrNull() != null) scheduleNow()
    }

    suspend fun request(receiverId: String? = null, includePaused: Boolean = receiverId == null) = controlMutex.withLock {
        if (receiverId != null && readPaired()?.deviceId?.toString() != receiverId) return@withLock
        queue.requestPendingBatches(includePaused)
        kick()
    }

    suspend fun pause(batchId: String, onlyIfActive: Boolean = true) = controlMutex.withLock {
        if (onlyIfActive && activeAttempt.value?.first != batchId) return@withLock
        interrupt(batchId)
        queue.pauseBatch(batchId)
        kick()
    }

    suspend fun resume(batchId: String) = controlMutex.withLock {
        queue.resumeBatch(batchId)
        kick()
    }

    suspend fun sendNow(batchId: String, fileId: String) = controlMutex.withLock {
        if (interrupt(batchId)) queue.resetInterruptedTransfers(batchId)
        queue.prioritizeTransfer(batchId, fileId)
        kick()
    }

    suspend fun discard(batchId: String, fileId: String? = null, remove: Boolean = false) {
        val discarded = controlMutex.withLock {
            interrupt(batchId)
            queue.discard(batchId, fileId, remove).also { kick() }
        } ?: return
        if (!discarded.closed && discarded.files.isEmpty()) return
        if (discarded.closed) notifications.clearError(batchId)
        appScope.launch {
            val device = readPaired()?.takeIf { it.ciemniaId == discarded.ciemniaId } ?: return@launch
            try {
                withTimeoutOrNull(5_000) {
                    client.cancelFiles(device, addresses(device).first(), discarded.files,
                        UUID.fromString(batchId).takeIf { discarded.closed })
                }
            } catch (_: ProtocolFailure) {
                // The local cancellation still applies when the receiver is offline.
            }
        }
    }

    suspend fun retryFailed(ciemniaId: String, batchId: String? = null) = controlMutex.withLock {
        if (batchId != null && interrupt(batchId)) queue.resetInterruptedTransfers(batchId)
        queue.retryFailedBatches(ciemniaId, batchId)
        kick()
    }

    suspend fun retryError(ciemniaId: String, batchId: String, code: ErrorCode) = controlMutex.withLock {
        if (interrupt(batchId)) queue.resetInterruptedTransfers(batchId)
        queue.retryHubError(ciemniaId, batchId, code.wireCode)
        kick()
    }

    private suspend fun interrupt(batchId: String): Boolean {
        val active = activeAttempt.value?.takeIf { it.first == batchId } ?: return false
        active.second.cancel(TransferInterruptedByAction())
        active.second.join()
        return true
    }

    private fun scheduleNow() {
        val request = OneTimeWorkRequestBuilder<CiemniaTransferWorker>()
            .setConstraints(transferConstraints).addTag(TRANSFER_WORK).build()
        manager.enqueueUniqueWork(TRANSFER_WORK, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    private suspend fun scheduleRetry(at: Long) {
        val request = OneTimeWorkRequestBuilder<CiemniaTransferWorker>()
            .setInitialDelay((at - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setConstraints(transferConstraints).addTag(TRANSFER_WORK).build()
        manager.enqueueUniqueWork("$TRANSFER_WORK-retry", ExistingWorkPolicy.REPLACE, request).await()
    }

    private suspend fun immediate() = settings.settings.first().queueMode == QueueMode.IMMEDIATE
    private suspend fun readPaired() = try { store.read() } catch (_: IOException) { null }

    private suspend fun checkAvailability(device: PairedDevice) = availabilityMutex.withLock {
        val receiverId = device.deviceId.toString()
        val revision = store.pairingChanges.value
        if (readPaired()?.deviceId != device.deviceId) return@withLock
        if (!notifications.availabilityEnabled.value || !notifications.hasPermission() || !client.hasUnmeteredWifi()) {
            clearAvailability()
            return@withLock
        }
        val addresses = withTimeoutOrNull(1_500) { addresses(device).first { it.isNotEmpty() } }.orEmpty()
        val response = client.connect(device, addresses) as? CiemniaConnection.Connected
        if (store.pairingChanges.value != revision) return@withLock
        val pending = queue.waitingTransferCount()
        if (response?.status?.receiving != true || pending == 0) {
            clearAvailability()
        } else if (announcedReceiver != receiverId && notifications.available(receiverId, pending)) {
            announcedReceiver = receiverId
        }
    }

    private fun clearAvailability() {
        notifications.clearAvailability()
        announcedReceiver = null
    }

    suspend fun run(foreground: suspend (BatchProgress) -> Unit): Boolean = mutex.withLock {
        val revision = store.pairingChanges.value
        val device = store.read() ?: return@withLock true
        val batch = queue.nextBatch(immediate())
        if (batch == null) {
            if (notifications.availabilityEnabled.value && queue.waitingTransferCount() > 0) checkAvailability(device)
            return@withLock true
        }
        if (!client.hasUnmeteredWifi()) return@withLock true
        coroutineScope {
            val send = async {
                val attempt = requireNotNull(currentCoroutineContext()[Job])
                val updates = MutableStateFlow<BatchProgress?>(null)
                val observer = launch {
                    updates.filterNotNull().collect {
                        foreground(it)
                        delay(500)
                    }
                }
                try {
                    var current = BatchProgress(batch.batchId, 0, 0, 0)
                    var inForeground = false
                    var started = 0L
                    var transferred = 0L
                    var lastUiAt = 0L
                    var lastUiCompleted = -1
                    var lastUiPercent = -1
                    withTimeoutOrNull(1_500) { addresses(device).first { it.isNotEmpty() } }
                    val retryAt = sender.drain(client, device, {
                        val cached = discoveries.value
                        cached.second.takeIf { cached.first == device.deviceId }.orEmpty()
                    }, takeBatch = {
                        controlMutex.withLock {
                            val immediate = immediate()
                            val next = sender.nextBatch(immediate)
                            activeAttempt.value = next?.let { it.batchId to attempt }
                            next?.let { it to immediate }
                        }
                    }, onBatch = { batchId, total, entireBatch ->
                        current = BatchProgress(batchId, 0, total, 0, entireBatch = entireBatch)
                        started = SystemClock.elapsedRealtime()
                        transferred = 0L
                        lastUiAt = started
                        lastUiCompleted = 0
                        lastUiPercent = 0
                        if (inForeground) updates.value = current else {
                            foreground(current)
                            inForeground = true
                        }
                        mutableProgress.value = current
                    }) { completed, fraction, bytes ->
                        transferred += bytes
                        val now = SystemClock.elapsedRealtime()
                        val elapsed = (now - started).coerceAtLeast(1)
                        val percent = (fraction * 100).toInt()
                        val progress = current.copy(completed = completed, percent = percent,
                            bytesPerSecond = (transferred * 1000.0 / elapsed).toLong())
                        updates.value = progress
                        if (now - lastUiAt >= 250L || (completed >= current.total && completed != lastUiCompleted)) {
                            lastUiAt = now
                            lastUiCompleted = completed
                            lastUiPercent = percent
                            mutableProgress.value = progress
                        }
                    }
                    retryAt?.let { scheduleRetry(it) }
                } finally {
                    observer.cancel()
                    activeAttempt.value = null
                    mutableProgress.value = null
                }
            }
            val pairingWatcher = launch {
                store.pairingChanges.first { it != revision }
                send.cancel()
            }
            val networkWatcher = launch {
                client.watchUnmeteredWifi().first { !it }
                send.cancel()
            }
            try {
                send.await()
                true
            } catch (cancelled: CancellationException) {
                currentCoroutineContext().ensureActive()
                cancelled is TransferInterruptedByAction || store.pairingChanges.value != revision
            } finally {
                pairingWatcher.cancel()
                networkWatcher.cancel()
            }
        }
    }
}

class CiemniaTransferWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        val app = applicationContext as KliszaApplication
        if (app.transferWork.run { setForeground(app.transferNotifications.foreground(it)) }) Result.success()
        else Result.retry()
    } catch (_: IOException) {
        Result.retry()
    } catch (_: IllegalStateException) {
        Result.retry()
    }
}
