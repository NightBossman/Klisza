package pl.nightbosman.klisza.ciemnia

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import java.util.concurrent.TimeUnit
import pl.nightbosman.klisza.KliszaApplication

private const val ARCHIVE_BATCH_WORK = "ciemnia-archive-batch"

class CiemniaArchiveBatchWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        val app = applicationContext as KliszaApplication
        val next = app.transferQueue.enqueueAutomaticArchive()
        if (next != null) schedule(applicationContext, next) else app.transferWork.kick()
        Result.success()
    } catch (_: SQLiteException) {
        Result.retry()
    }

    companion object {
        internal suspend fun schedule(context: Context, at: Long = System.currentTimeMillis()) {
            val request = OneTimeWorkRequestBuilder<CiemniaArchiveBatchWorker>()
                .setInitialDelay((at - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS).build()
            WorkManager.getInstance(context).enqueueUniqueWork(ARCHIVE_BATCH_WORK, ExistingWorkPolicy.APPEND_OR_REPLACE,
                request).await()
        }
    }
}
