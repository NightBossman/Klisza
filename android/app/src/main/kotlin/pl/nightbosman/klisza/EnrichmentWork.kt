package pl.nightbosman.klisza

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.work.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import pl.nightbosman.klisza.core.data.MediaEnrichmentStore
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.model.InitialIndexState

object EnrichmentWork {
    fun canRead(context: Context) = listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        .all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    suspend fun scheduleIfPending(context: Context, index: MediaIndex, append: Boolean = false) {
        if (BenchmarkMediaSetup.isolated) return
        val pending = withContext(Dispatchers.IO) {
            val dao = index.media()
            dao.pendingEnrichmentCount(MediaEnrichmentStore.VERSION) > 0 || dao.hasPendingContentHashes()
        }
        if (pending) withContext(Dispatchers.IO) { schedule(context, append) }
    }

    fun schedule(context: Context, append: Boolean = false) {
        if (BenchmarkMediaSetup.isolated) return
        val manager = WorkManager.getInstance(context)
        requests().forEach { (name, request) ->
            manager.enqueueUniqueWork(name,
                if (append) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP, request)
        }
    }

    internal fun requests(): List<Pair<String, OneTimeWorkRequest>> =
        listOf(true, false).map { charging ->
            val constraints = Constraints.Builder().apply {
                if (charging) setRequiresCharging(true) else setRequiresBatteryNotLow(true)
            }.build()
            val request = OneTimeWorkRequestBuilder<MediaEnrichmentWorker>().setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build()
            (if (charging) "media-enrichment-charging" else "media-enrichment-battery") to request
        }
}

class EnrichmentWorkerFactory(private val perform: suspend () -> Boolean) : WorkerFactory() {
    override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker? =
        if (workerClassName == MediaEnrichmentWorker::class.java.name)
            MediaEnrichmentWorker(appContext, workerParameters, perform) else null
}

class MediaEnrichmentWorker(context: Context, parameters: WorkerParameters,
    private val perform: suspend () -> Boolean) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        val done = withTimeoutOrNull(8 * 60_000L) { perform() }
        if (done == true) Result.success() else Result.retry()
    } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: SecurityException) { Result.success() }
        catch (_: Exception) { Result.retry() }
}

suspend fun KliszaApplication.enrichInBackground(): Boolean {
    if (BenchmarkMediaSetup.isolated || !EnrichmentWork.canRead(this)) return true
    indexSync.synchronize()
    if (indexSync.state.value !is InitialIndexState.Ready) return false
    val pass = enrichmentQueue.drain()
    return pass.pending == 0 && !pass.duplicatesPending
}
