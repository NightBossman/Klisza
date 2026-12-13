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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.EnrichmentWork
import pl.nightbosman.klisza.EnrichmentDispatcher
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.core.data.MediaEnrichmentStore
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.data.RecoveredReceipt
import pl.nightbosman.klisza.core.files.MediaContentHashReader
import pl.nightbosman.klisza.core.transfer.CiemniaClient
import pl.nightbosman.klisza.core.transfer.CiemniaConnection
import pl.nightbosman.klisza.core.transfer.ErrorClass
import pl.nightbosman.klisza.core.transfer.ProtocolFailure

private const val RECEIPT_RECOVERY_ID = "receiver"
private const val RECOVERY_DONE = "done"
private const val ARCHIVED = "archived"
private const val OTHER = "other"
private const val RECOVERY_PAGE_SIZE = 64
private const val RECOVERY_PAGE_BYTES = 256 * 1024 * 1024L
private val hexHash = Regex("[0-9a-f]{64}")

class CiemniaReceiptRecoveryWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        recoverPage()
    } catch (failure: ProtocolFailure) {
        if (failure.code.classAfterAttempts(runAttemptCount + 1) == ErrorClass.PERMANENT) Result.failure() else Result.retry()
    } catch (_: IOException) {
        Result.retry()
    } catch (_: SQLiteException) {
        Result.retry()
    }

    private suspend fun recoverPage(): Result {
        val receiver = inputData.getString(RECEIPT_RECOVERY_ID) ?: return Result.failure()
        val context = applicationContext
        val app = context as KliszaApplication
        val media = app.mediaIndex.media()
        val device = app.pairingStore.read()?.takeIf { it.ciemniaId == receiver } ?: return Result.success()
        if (!EnrichmentWork.canRead(context) || !media.hasScannedVolume()) return Result.success()
        val cursor = recoveryPreferences(context).getString(receiver, null) ?: ARCHIVED
        if (cursor == RECOVERY_DONE) return Result.success()
        val archived = cursor.substringBefore(':') == ARCHIVED
        val after = cursor.substringAfter(':', "")
        val client = CiemniaClient(context)
        if (!client.hasUnmeteredWifi()) return Result.retry()
        if (runAttemptCount > 0) client.withArchiveAddresses(device) { addresses ->
            when (val connection = client.connect(device, addresses)) {
                is CiemniaConnection.Failed -> throw ProtocolFailure(connection.code)
                is CiemniaConnection.Connected -> Unit
            }
        }

        var remaining = RECOVERY_PAGE_BYTES
        val candidates = media.receiptRecoveryCandidates(receiver, archived, after, RECOVERY_PAGE_SIZE)
        val page = candidates.takeWhile {
            val take = remaining > 0
            remaining -= it.sizeBytes.coerceIn(0, RECOVERY_PAGE_BYTES)
            take
        }
        if (page.isNotEmpty()) {
            val reader = MediaContentHashReader(context, EnrichmentDispatcher.io)
            val computed = mutableListOf<Pair<MediaItemEntity, String>>()
            val hashes = page.mapNotNull { item ->
                val existing = item.contentHash?.takeIf(hexHash::matches)
                val hash = existing ?: try {
                    reader.read(item)?.also { computed.add(item to it) }
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                } catch (_: UnsupportedOperationException) {
                    null
                }
                hash?.let { item to it }
            }
            if (computed.isNotEmpty()) {
                try { MediaEnrichmentStore(app.mediaIndex).applyContentHashes(computed) } catch (_: SQLiteException) { }
            }
            if (hashes.isNotEmpty()) {
                if (app.pairingStore.read()?.deviceId != device.deviceId) return Result.success()
                val paths = client.withArchiveAddresses(device) { addresses ->
                    client.queryPresentReceipts(device, addresses, hashes.mapTo(linkedSetOf()) { it.second })
                }
                if (app.pairingStore.read()?.deviceId != device.deviceId) return Result.success()
                app.transferQueue.restoreReceipts(receiver, hashes.mapNotNull { (item, hash) ->
                    paths[hash]?.let { RecoveredReceipt(item, hash, it) }
                })
            }
        }

        val next = when {
            page.isNotEmpty() -> "${if (archived) ARCHIVED else OTHER}:${page.last().mediaId}"
            archived -> OTHER
            else -> RECOVERY_DONE
        }
        val saved = withContext(Dispatchers.IO) {
            recoveryPreferences(context).edit().putString(receiver, next).commit()
        }
        if (!saved) return Result.retry()
        if (next != RECOVERY_DONE) enqueue(context, receiver, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    companion object {
        internal suspend fun request(context: Context, receiver: String) {
            if (recoveryPreferences(context).getString(receiver, null) != RECOVERY_DONE)
                enqueue(context, receiver, ExistingWorkPolicy.KEEP)
        }

        private suspend fun enqueue(context: Context, receiver: String, policy: ExistingWorkPolicy) {
            val request = OneTimeWorkRequestBuilder<CiemniaReceiptRecoveryWorker>()
                .setInputData(workDataOf(RECEIPT_RECOVERY_ID to receiver))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()).build()
            WorkManager.getInstance(context).enqueueUniqueWork("ciemnia-receipt-recovery-$receiver", policy, request).await()
        }
    }
}

private fun recoveryPreferences(context: Context) =
    context.getSharedPreferences("ciemnia-receipt-recovery", Context.MODE_PRIVATE)
