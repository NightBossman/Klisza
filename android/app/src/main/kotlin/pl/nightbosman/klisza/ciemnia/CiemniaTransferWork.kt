package pl.nightbosman.klisza.ciemnia

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.data.TransferQueue
import pl.nightbosman.klisza.core.model.QueueMode
import pl.nightbosman.klisza.core.transfer.CiemniaClient
import pl.nightbosman.klisza.core.transfer.PairedDevice
import pl.nightbosman.klisza.core.transfer.PairingStore

private const val TRANSFER_WORK = "ciemnia-transfer"
private const val PROGRESS_CHANNEL = "transfer_progress"
private val transferConstraints = Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()

@OptIn(ExperimentalCoroutinesApi::class)
internal class CiemniaTransferWork(context: Context, private val queue: TransferQueue,
    private val settings: SettingsRepository, private val store: PairingStore, private val sender: CiemniaQueueSender) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val manager by lazy { WorkManager.getInstance(context) }
    private val client = CiemniaClient(context)
    private val mutex = Mutex()
    private val visible = MutableStateFlow(false)
    private val paired = store.pairingChanges.map {
        try { store.read() } catch (_: IOException) { null }
    }.shareIn(appScope, SharingStarted.Eagerly, replay = 1)
    private val eligible = combine(queue.hasPendingBatches, queue.hasRequestedBatches,
        settings.settings.map { it.queueMode }.distinctUntilChanged()) { pending, requested, mode ->
        requested || pending && mode == QueueMode.IMMEDIATE
    }.distinctUntilChanged()
    private val targets = combine(eligible, paired) { allowed, device -> device.takeIf { allowed } }
        .distinctUntilChangedBy { it?.deviceId }
        .shareIn(appScope, SharingStarted.Eagerly, replay = 1)
    private val discoveries = combine(visible, eligible, paired) { foreground, allowed, device ->
        device.takeIf { foreground || allowed }
    }.distinctUntilChangedBy { it?.deviceId }.flatMapLatest { device ->
        if (device == null) flowOf(null to emptyList())
        else client.discover(flowOf(true), flowOf(false), flowOf(device.fingerprint))
            .map { device.deviceId to it }
    }.stateIn(appScope, SharingStarted.Eagerly, null to emptyList())

    private val mutableProgress = MutableStateFlow<Float?>(null)
    val progress = mutableProgress.asStateFlow()

    init {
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
    }

    fun addresses(device: PairedDevice) = discoveries.map { (id, addresses) ->
        addresses.takeIf { id == device.deviceId }.orEmpty()
    }.distinctUntilChanged()

    fun foreground(active: Boolean) {
        visible.value = active
        if (active) kick()
    }

    fun kick() {
        if (targets.replayCache.lastOrNull() != null) scheduleNow()
    }

    suspend fun request() {
        queue.requestPendingBatches()
        kick()
    }

    suspend fun retryFailed(ciemniaId: String) {
        queue.retryFailedBatches(ciemniaId)
        kick()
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
        manager.enqueueUniqueWork("$TRANSFER_WORK-retry-$at", ExistingWorkPolicy.KEEP, request).await()
    }

    private suspend fun immediate() = settings.settings.first().queueMode == QueueMode.IMMEDIATE

    suspend fun run(foreground: suspend (Int) -> Unit): Boolean = mutex.withLock {
        val revision = store.pairingChanges.value
        val device = store.read() ?: return@withLock true
        val batch = queue.nextBatch(immediate()) ?: return@withLock true
        if (!client.hasUnmeteredWifi()) return@withLock true
        val at = batch.retryAtMs
        if (at != null && at > System.currentTimeMillis()) {
            scheduleRetry(at)
            return@withLock true
        }
        coroutineScope {
            val send = async {
                foreground(0)
                mutableProgress.value = 0f
                val observer = launch {
                    progress.filterNotNull().map { (it * 100).toInt() }.distinctUntilChanged()
                        .dropWhile { it == 0 }.collect { foreground(it) }
                }
                try {
                    withTimeoutOrNull(1_500) { addresses(device).first { it.isNotEmpty() } }
                    val retryAt = sender.drain(client, device, {
                        val cached = discoveries.value
                        cached.second.takeIf { cached.first == device.deviceId }.orEmpty()
                    }, ::immediate) { mutableProgress.value = it }
                    retryAt?.let { scheduleRetry(it) }
                } finally {
                    observer.cancel()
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
                store.pairingChanges.value != revision
            } finally {
                pairingWatcher.cancel()
                networkWatcher.cancel()
            }
        }
    }
}

class CiemniaTransferWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    private val notifications = TransferProgressNotification(context)

    override suspend fun doWork(): Result = try {
        val app = applicationContext as KliszaApplication
        if (app.transferWork.run { setForeground(notifications.foreground(it)) }) Result.success()
        else Result.retry()
    } catch (_: IOException) {
        Result.retry()
    } catch (_: IllegalStateException) {
        Result.retry()
    }
}

internal class TransferProgressNotification(private val context: Context) {
    private val channel by lazy {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(PROGRESS_CHANNEL,
            context.getString(R.string.ciemnia_progress_channel), NotificationManager.IMPORTANCE_LOW))
        PROGRESS_CHANNEL
    }

    fun foreground(percent: Int): ForegroundInfo {
        val notification = Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_klisza)
            .setContentTitle(context.getString(R.string.ciemnia_progress_title))
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, false)
            .build()
        return ForegroundInfo(202, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }
}
