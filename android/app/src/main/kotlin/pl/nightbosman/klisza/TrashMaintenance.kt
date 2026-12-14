package pl.nightbosman.klisza

import android.content.Context
import android.os.Environment
import androidx.work.*
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.files.DeleteCoordinator

internal class TrashMaintenance(private val context: Context, private val settings: SettingsRepository,
    private val coordinator: DeleteCoordinator) {
    private val mutex = Mutex()
    private val retention = TrashRetention()
    private val notifications = TrashNotifications(context)
    private val entries = coordinator.observeExpiry().throttleLatest(INDEX_UPDATE_PERIOD_MS).distinctUntilChanged()

    suspend fun changeRetention(days: Int?, acceptedCount: Int): Int = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = settings.settings.first().trashRetention
            if (days == current) return@withLock 0
            val toExpire = retention.newlyDue(entries.first(), current, days, System.currentTimeMillis())
            if (toExpire > acceptedCount) return@withLock toExpire
            settings.update { it.copy(trashRetention = days) }
            0
        }
    }

    suspend fun observeWhileOpen() {
        if (BenchmarkMediaSetup.isolated) return
        val retentionChanges = settings.settings.map { it.onboardingCompleted to it.trashRetention }.distinctUntilChanged()
        combine(retentionChanges, entries) { _, _ -> Unit }.collectLatest {
            while (true) {
                val pass = try { run() } catch (_: IOException) { break }
                val next = pass.nextAt ?: break
                delay((next - System.currentTimeMillis()).coerceAtLeast(1))
            }
        }
    }

    suspend fun run(): TrashMaintenancePass = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = settings.settings.first()
            if (BenchmarkMediaSetup.isolated || !current.onboardingCompleted || !Environment.isExternalStorageManager()) {
                notifications.clear()
                return@withLock TrashMaintenancePass(true, null)
            }
            TrashExpiryWork.scheduleDailyOnce(context)
            val now = System.currentTimeMillis()
            val days = current.trashRetention
            val initialEntries = entries.first()
            val cutoff = days?.let { now - it * retention.dayMs }
            val hasDue = cutoff != null && initialEntries.any {
                !it.isExpiryHeld && (it.retentionStartedAtMs ?: it.trashedAtMs) <= cutoff
            }
            val complete = !hasDue || coordinator.expire(requireNotNull(cutoff), now)
            val currentEntries = if (hasDue) entries.first() else initialEntries
            val window = retention.window(currentEntries, days, now)
            notifications.update(window)
            window.nextAt?.let { TrashExpiryWork.scheduleBoundary(context, it, now) }
            TrashMaintenancePass(complete, window.nextAt)
        }
    }
}

internal data class TrashMaintenancePass(val complete: Boolean, val nextAt: Long?)

internal object TrashExpiryWork {
    private val dailyScheduled = AtomicBoolean(false)

    fun scheduleAfterReceipt(context: Context) {
        val request = OneTimeWorkRequestBuilder<TrashExpiryWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork("trash-receipt", ExistingWorkPolicy.KEEP, request)
    }

    fun scheduleDailyOnce(context: Context) {
        if (dailyScheduled.compareAndSet(false, true)) scheduleDaily(context)
    }

    fun scheduleDaily(context: Context) {
        val request = PeriodicWorkRequestBuilder<TrashExpiryWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("trash-daily", ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun scheduleBoundary(context: Context, at: Long, now: Long) {
        val request = OneTimeWorkRequestBuilder<TrashExpiryWorker>()
            .setInitialDelay((at - now).coerceAtLeast(0), TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork("trash-deadline", ExistingWorkPolicy.REPLACE, request)
    }
}

class TrashExpiryWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        val maintenance = (applicationContext as KliszaApplication).trashMaintenance
        if (maintenance.run().complete) Result.success() else Result.retry()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        Result.retry()
    }
}
