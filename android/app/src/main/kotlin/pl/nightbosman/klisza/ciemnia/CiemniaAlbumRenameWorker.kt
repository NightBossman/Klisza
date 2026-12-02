package pl.nightbosman.klisza.ciemnia

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import androidx.work.workDataOf
import java.io.IOException
import java.util.UUID
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.core.data.TransferEvent
import pl.nightbosman.klisza.core.transfer.CiemniaClient
import pl.nightbosman.klisza.core.transfer.ErrorClass
import pl.nightbosman.klisza.core.transfer.ProtocolFailure

private const val RECEIVER = "receiver"
private const val ALBUM = "album"
private const val NAME = "name"

class CiemniaAlbumRenameWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        rename()
    } catch (_: IOException) {
        Result.retry()
    } catch (_: SQLiteException) {
        Result.retry()
    }

    private suspend fun rename(): Result {
        val receiver = inputData.getString(RECEIVER) ?: return Result.failure()
        val id = inputData.getString(ALBUM)?.let { UUID.fromString(it) } ?: return Result.failure()
        val name = inputData.getString(NAME) ?: return Result.failure()
        val context = applicationContext
        val app = context as KliszaApplication
        val device = app.pairingStore.read()?.takeIf { it.ciemniaId == receiver } ?: return Result.success()
        val client = CiemniaClient(context)
        try {
            val renamed = client.withArchiveAddresses(device) { client.renameAlbum(device, it, id, name) }
            app.transferQueue.recordEvent(if (renamed) TransferEvent.ALBUM_RENAMED else TransferEvent.ALBUM_RENAME_UNMAPPED)
        } catch (failure: ProtocolFailure) {
            if (failure.code.classAfterAttempts(runAttemptCount + 1) != ErrorClass.PERMANENT) return Result.retry()
            app.transferQueue.recordEvent(TransferEvent.ALBUM_RENAME_FAILED, failure.code.wireCode)
        }
        return Result.success()
    }

    companion object {
        internal suspend fun enqueue(context: Context, receiver: String, albumId: UUID, name: String) {
            val request = OneTimeWorkRequestBuilder<CiemniaAlbumRenameWorker>().setInputData(
                workDataOf(RECEIVER to receiver, ALBUM to albumId.toString(), NAME to name))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(context).enqueueUniqueWork("ciemnia-rename-$receiver-$albumId",
                ExistingWorkPolicy.APPEND_OR_REPLACE, request).await()
        }
    }
}
