package pl.nightbosman.klisza.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val PRIORITY_TRANSFER = "EXISTS (SELECT 1 FROM transfer_queue q WHERE q.batchId = batches.batchId" +
    " AND q.sendNow = 1 AND q.state IN ('QUEUED', 'SENDING', 'VERIFYING'))"

internal data class FavoriteState(val mediaId: String, val isFavorite: Boolean)
internal data class BatchStats(val totalBytes: Long, val videoCount: Int)

@Dao
abstract class MetadataDao {
    @Upsert abstract suspend fun putFavorite(favorite: FavoriteEntity)

    @Query("""
        SELECT m.mediaId, f.mediaId IS NOT NULL AS isFavorite FROM media_items m
        LEFT JOIN favorites f ON f.mediaId = m.mediaId
        WHERE m.mediaId IN (:mediaIds) AND m.isMissing = 0
    """)
    internal abstract suspend fun favoriteStates(mediaIds: List<String>): List<FavoriteState>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertFavorites(favorites: List<FavoriteEntity>)

    @Query("DELETE FROM favorites WHERE mediaId IN (:mediaIds)")
    protected abstract suspend fun removeFavorites(mediaIds: List<String>)

    @Query("DELETE FROM favorites WHERE addedAtMs = :addedAtMs AND mediaId IN (:mediaIds)")
    protected abstract suspend fun removeAddedFavorites(mediaIds: List<String>, addedAtMs: Long)

    @Transaction open suspend fun addFavorites(mediaIds: Set<String>, addedAtMs: Long): List<String>? {
        val states = mediaIds.chunked(900).flatMap { favoriteStates(it) }
        if (states.isEmpty()) return null
        val added = states.filterNot { it.isFavorite }.map { it.mediaId }
        insertFavorites(added.map { FavoriteEntity(it, addedAtMs) })
        return added
    }

    @Transaction open suspend fun undoAddedFavorites(mediaIds: List<String>, addedAtMs: Long) {
        mediaIds.chunked(900).forEach { removeAddedFavorites(it, addedAtMs) }
    }

    @Transaction open suspend fun toggleFavorites(mediaIds: Set<String>, addedAtMs: Long): Boolean? {
        val states = mediaIds.chunked(900).flatMap { favoriteStates(it) }
        if (states.isEmpty()) return null
        val toAdd = states.filterNot { it.isFavorite }
        if (toAdd.isNotEmpty()) {
            insertFavorites(toAdd.map { FavoriteEntity(it.mediaId, addedAtMs) })
        } else {
            states.map { it.mediaId }.chunked(900).forEach { removeFavorites(it) }
        }
        return toAdd.isNotEmpty()
    }

    @Insert protected abstract suspend fun insertHideRule(rule: HideRuleEntity)
    @Update protected abstract suspend fun updateHideRule(rule: HideRuleEntity): Int
    @Transaction open suspend fun putHideRule(rule: HideRuleEntity) {
        if (updateHideRule(rule) == 0) insertHideRule(rule)
    }
    @Upsert abstract suspend fun putTrash(trash: TrashEntity)
    @Upsert abstract suspend fun putBatch(batch: BatchEntity)
    @Insert internal abstract suspend fun insertTransfers(transfers: List<TransferQueueEntity>)
    @Insert protected abstract suspend fun insertTransfer(transfer: TransferQueueEntity)
    @Update protected abstract suspend fun updateTransfer(transfer: TransferQueueEntity): Int
    @Transaction open suspend fun putTransfer(transfer: TransferQueueEntity) {
        if (updateTransfer(transfer) == 0) insertTransfer(transfer)
    }
    @Query("UPDATE transfer_queue SET offsetBytes = :offsetBytes WHERE fileId = :fileId")
    internal abstract suspend fun updateTransferOffset(fileId: String, offsetBytes: Long)
    @Query("""
        SELECT COALESCE(SUM(CASE WHEN q.removedFromQueue = 0 THEN MAX(0, m.sizeBytes) ELSE 0 END), 0) AS totalBytes,
            COUNT(CASE WHEN m.mediaType = 'VIDEO' THEN 1 END) AS videoCount
        FROM transfer_queue q
        JOIN media_items m ON m.mediaId = q.mediaId
        WHERE q.batchId = :batchId
          AND (m.isMissing = 0 OR EXISTS (SELECT 1 FROM trash t WHERE t.mediaId = m.mediaId))
    """)
    internal abstract suspend fun batchStats(batchId: String): BatchStats
    @Insert protected abstract suspend fun insertReceipt(receipt: ReceiptEntity)
    @Update protected abstract suspend fun updateReceipt(receipt: ReceiptEntity): Int
    @Transaction open suspend fun putReceipt(receipt: ReceiptEntity) {
        if (updateReceipt(receipt) == 0) insertReceipt(receipt)
    }
    @Upsert abstract suspend fun putOpen(open: MediaOpenEntity)
    @Query("""
        INSERT OR REPLACE INTO media_opens (mediaId, openCount, lastOpenedAtMs)
        SELECT m.mediaId, COALESCE(o.openCount, 0) + 1, MAX(COALESCE(o.lastOpenedAtMs, :openedAtMs), :openedAtMs)
        FROM media_items m LEFT JOIN media_opens o ON o.mediaId = m.mediaId
        WHERE m.mediaId = :mediaId AND NOT EXISTS (SELECT 1 FROM trash t WHERE t.mediaId = m.mediaId)
    """)
    abstract suspend fun recordOpen(mediaId: String, openedAtMs: Long)
    @Upsert abstract suspend fun putIgnore(ignore: CleanerIgnoreEntity)
    @Upsert abstract suspend fun putIgnores(ignores: List<CleanerIgnoreEntity>)
    @Query("DELETE FROM cleaner_ignores") abstract suspend fun clearCleanerIgnores()
    @Upsert abstract suspend fun putPreset(preset: WatermarkPresetEntity)
    @Query("SELECT * FROM watermark_presets ORDER BY lastUsedAtMs DESC, presetId")
    internal abstract suspend fun presetsByUse(): List<WatermarkPresetEntity>
    @Query("SELECT presetId FROM watermark_presets WHERE name = :name ORDER BY lastUsedAtMs DESC, presetId LIMIT 1")
    protected abstract suspend fun presetId(name: String): String?
    @Query("UPDATE watermark_presets SET lastUsedAtMs = :usedAt WHERE presetId = :id")
    internal abstract suspend fun markPresetUsed(id: String, usedAt: Long)
    @Transaction internal open suspend fun saveNamedPreset(preset: WatermarkPresetEntity) {
        putPreset(preset.copy(presetId = presetId(preset.name) ?: preset.presetId))
    }
    @Upsert abstract suspend fun putSourceApp(sourceApp: SourceAppEntity)
    @Upsert abstract suspend fun putEvent(event: EventLogEntity)

    @Query("""
        INSERT OR REPLACE INTO video_positions (mediaId, generationModified, modifiedAtMs, sizeBytes, positionMs)
        SELECT mediaId, generationModified, modifiedAtMs, sizeBytes, :positionMs FROM media_items
        WHERE mediaId = :mediaId AND generationModified = :generation AND modifiedAtMs = :modifiedAtMs
          AND sizeBytes = :sizeBytes AND mediaType = 'VIDEO' AND isMissing = 0
    """)
    abstract suspend fun saveVideoPosition(mediaId: String, generation: Long, modifiedAtMs: Long, sizeBytes: Long,
        positionMs: Long)

    @Query("""
        SELECT p.positionMs FROM video_positions p
        JOIN media_items m USING (mediaId, generationModified, modifiedAtMs, sizeBytes)
        WHERE p.mediaId = :mediaId AND p.generationModified = :generation AND p.modifiedAtMs = :modifiedAtMs
          AND p.sizeBytes = :sizeBytes AND m.mediaType = 'VIDEO' AND m.isMissing = 0
    """)
    abstract suspend fun videoPosition(mediaId: String, generation: Long, modifiedAtMs: Long, sizeBytes: Long): Long?

    @Query("SELECT * FROM favorites WHERE mediaId = :mediaId") abstract suspend fun favorite(mediaId: String): FavoriteEntity?
    @Query("SELECT * FROM hide_rules ORDER BY ruleId") abstract suspend fun hideRules(): List<HideRuleEntity>
    @Query("DELETE FROM hide_rules WHERE type = 'BY_APP' AND ruleId = :ruleId")
    abstract suspend fun removeAppHideRule(ruleId: String): Int
    @Query("SELECT * FROM trash WHERE mediaId = :mediaId") abstract suspend fun trash(mediaId: String): TrashEntity?
    @Query("DELETE FROM trash WHERE mediaId = :mediaId") abstract suspend fun removeTrash(mediaId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM receipts WHERE mediaId = :mediaId)")
    abstract suspend fun hasReceipt(mediaId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM transfer_queue WHERE mediaId = :mediaId)")
    abstract suspend fun wasDirectedToCiemnia(mediaId: String): Boolean

    @Query("""
        SELECT q.* FROM transfer_queue q JOIN batches b ON b.batchId = q.batchId
        WHERE q.mediaId = :mediaId AND q.removedFromQueue = 0 AND q.state IN ('QUEUED', 'SENDING', 'VERIFYING', 'FAILED')
        ORDER BY q.state = 'FAILED', b.createdAtMs DESC, q.fileId
    """)
    internal abstract suspend fun deletionTransfers(mediaId: String): List<TransferQueueEntity>

    @Query("""
        SELECT DISTINCT m.mediaId, m.volumeName, COALESCE(t.trashedPath, m.path) AS path
        FROM transfer_queue q JOIN media_items m ON m.mediaId = q.mediaId
        JOIN batches b ON b.batchId = q.batchId LEFT JOIN trash t ON t.mediaId = m.mediaId
        WHERE m.volumeName IN (:volumes) AND (m.isMissing = 1 OR m.isPrivate = 1 OR t.mediaId IS NOT NULL)
            AND b.finishedAtMs IS NULL AND q.removedFromQueue = 0 AND q.state IN ('QUEUED', 'SENDING', 'VERIFYING')
    """)
    internal abstract suspend fun missingTransferCandidates(volumes: Set<String>): List<MissingTransferCandidate>

    @Query("""
        SELECT q.* FROM transfer_queue q JOIN batches b ON b.batchId = q.batchId
        WHERE q.mediaId IN (:ids) AND b.finishedAtMs IS NULL AND q.removedFromQueue = 0
            AND q.state IN ('QUEUED', 'SENDING', 'VERIFYING')
    """)
    internal abstract suspend fun pendingTransfersFor(ids: List<String>): List<TransferQueueEntity>

    @Query("""
        SELECT t.mediaId, t.trashedPath, t.trashedAtMs, t.isExpiryHeld, m.isPrivate, m.sizeBytes, t.retentionStartedAtMs
        FROM trash t JOIN media_items m ON m.mediaId = t.mediaId ORDER BY t.mediaId
    """)
    abstract fun observeTrashExpiry(): Flow<List<TrashExpiryItem>>

    @Query("SELECT t.* FROM trash t JOIN media_items m ON m.mediaId = t.mediaId WHERE m.volumeName = :volume")
    abstract suspend fun trashOnVolume(volume: String): List<TrashEntity>

    @Query("""
        SELECT t.mediaId, m.volumeName, t.originalDisplayName, t.trashedPath, t.trashedAtMs, t.expiresAtMs,
            t.isExpiryHeld, m.isPrivate, m.mediaType, m.sizeBytes, m.modifiedAtMs, t.retentionStartedAtMs,
            CASE WHEN m.isPrivate = 0 THEN m.thumbHash END AS thumbHash,
            EXISTS(SELECT 1 FROM transfer_queue q WHERE q.mediaId = m.mediaId) AS wasDirectedToCiemnia,
            CASE
                WHEN EXISTS (SELECT 1 FROM receipts r WHERE r.mediaId = m.mediaId) THEN 'RECEIVED'
                WHEN EXISTS (SELECT 1 FROM transfer_queue q WHERE q.mediaId = m.mediaId
                    AND q.state IN ('QUEUED', 'SENDING', 'VERIFYING')) THEN 'QUEUED'
                WHEN EXISTS (SELECT 1 FROM transfer_queue q WHERE q.mediaId = m.mediaId
                    AND q.state = 'FAILED') THEN 'FAILED'
            END AS transferState
        FROM trash t JOIN media_items m ON m.mediaId = t.mediaId
        ORDER BY t.isExpiryHeld, t.expiresAtMs IS NULL, t.expiresAtMs, t.trashedAtMs, t.mediaId
    """)
    abstract fun observeTrash(): Flow<List<TrashTile>>

    @Query("""
        SELECT m.sizeBytes, t.trashedPath, t.trashedAtMs, t.isExpiryHeld, t.retentionStartedAtMs
        FROM trash t JOIN media_items m ON m.mediaId = t.mediaId WHERE m.isPrivate = 0
    """)
    abstract fun observeStatsTrash(): Flow<List<StatsTrashEntry>>
    @Query("SELECT * FROM batches WHERE batchId = :batchId") abstract suspend fun batch(batchId: String): BatchEntity?
    @Query("SELECT MAX(createdAtMs) FROM batches WHERE automaticArchive = 1")
    internal abstract suspend fun lastAutomaticArchiveBatch(): Long?
    @Query("""
        SELECT b.*, COUNT(q.fileId) AS itemCount,
            COUNT(CASE WHEN q.state = 'RECEIVED' THEN 1 END) AS receivedCount,
            COUNT(CASE WHEN q.state = 'FAILED' THEN 1 END) AS failedCount,
            COALESCE(SUM(CASE WHEN q.state != 'CANCELLED' THEN MAX(0, m.sizeBytes) ELSE 0 END), 0) AS queuedBytes,
            COALESCE(SUM(CASE WHEN q.state = 'RECEIVED' THEN q.offsetBytes ELSE 0 END), 0) AS receivedBytes,
            COALESCE(SUM(CASE WHEN q.state IN ('QUEUED', 'SENDING', 'VERIFYING')
                THEN MAX(0, m.sizeBytes - q.offsetBytes) ELSE 0 END), 0) AS remainingBytes,
            COALESCE(SUM(CASE WHEN q.sendNow = 1 AND q.state IN ('QUEUED', 'SENDING', 'VERIFYING')
                THEN MAX(0, m.sizeBytes - q.offsetBytes) ELSE 0 END), 0) AS priorityRemainingBytes
        FROM batches b
        LEFT JOIN transfer_queue q ON b.batchId = q.batchId AND q.removedFromQueue = 0
        LEFT JOIN media_items m ON m.mediaId = q.mediaId
        GROUP BY b.batchId
        ORDER BY b.finishedAtMs IS NOT NULL, b.finishedAtMs DESC, b.createdAtMs, b.rowid
    """)
    internal abstract fun observeHubBatches(): Flow<List<HubBatch>>
    @Query("""
        SELECT b.batchId, """ + HUB_FILE_ERROR + """ AS errorCode, COUNT(*) AS itemCount,
            MAX(CASE WHEN b.state != 'PAUSED' THEN q.retryAtMs END) AS retryAtMs
        FROM batches b JOIN transfer_queue q ON b.batchId = q.batchId
        WHERE q.removedFromQueue = 0 AND (b.state != 'PAUSED' OR q.state = 'FAILED')
        AND (""" + HUB_FILE_ERROR + """) IS NOT NULL
        GROUP BY b.batchId, 2 ORDER BY b.createdAtMs DESC, b.batchId, 2
    """)
    internal abstract fun observeHubErrors(): Flow<List<HubTransferError>>
    @Query("""
        SELECT * FROM batches WHERE finishedAtMs IS NULL AND state != 'PAUSED'
        AND (:immediate OR sendRequested = 1 OR state = 'SENDING' OR
        """ + PRIORITY_TRANSFER + ") ORDER BY " + PRIORITY_TRANSFER + " DESC, createdAtMs, rowid LIMIT 1")
    internal abstract suspend fun nextBatch(immediate: Boolean): BatchEntity?
    @Query("SELECT EXISTS(SELECT 1 FROM batches WHERE finishedAtMs IS NULL)")
    internal abstract fun observePendingBatches(): Flow<Boolean>
    @Query("SELECT EXISTS(SELECT 1 FROM batches WHERE finishedAtMs IS NULL AND state != 'PAUSED')")
    internal abstract fun observeUnpausedBatches(): Flow<Boolean>
    @Query("SELECT EXISTS(SELECT 1 FROM batches WHERE finishedAtMs IS NULL AND state != 'PAUSED')")
    internal abstract suspend fun hasUnpausedBatch(): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM batches WHERE finishedAtMs IS NULL AND state != 'PAUSED'" +
        " AND (sendRequested = 1 OR state = 'SENDING' OR " +
        PRIORITY_TRANSFER + "))")
    internal abstract fun observeRequestedBatches(): Flow<Boolean>
    @Query("""
        UPDATE batches SET state = CASE WHEN state = 'PAUSED' THEN 'QUEUED' ELSE state END, sendRequested = 1
        WHERE finishedAtMs IS NULL AND ((state = 'PAUSED' AND :includePaused) OR (state != 'PAUSED' AND sendRequested = 0))
    """)
    internal abstract suspend fun requestPendingBatches(includePaused: Boolean)
    @Query("UPDATE batches SET state = 'QUEUED', sendRequested = 1 WHERE batchId = :batchId AND state = 'PAUSED' AND finishedAtMs IS NULL")
    internal abstract suspend fun resumeBatch(batchId: String): Int
    @Query("""
        UPDATE transfer_queue SET sendNow = 1 WHERE fileId = :fileId AND batchId = :batchId AND state = 'QUEUED'
        AND EXISTS (SELECT 1 FROM batches b WHERE b.batchId = :batchId AND b.finishedAtMs IS NULL AND b.state != 'PAUSED')
    """)
    internal abstract suspend fun prioritizeTransfer(batchId: String, fileId: String)
    @Query("""
        SELECT COUNT(*) FROM transfer_queue q JOIN batches b ON q.batchId = b.batchId
        WHERE b.finishedAtMs IS NULL AND b.state != 'PAUSED' AND q.state IN ('QUEUED', 'SENDING', 'VERIFYING')
    """)
    internal abstract suspend fun waitingTransferCount(): Int
    @Query("UPDATE batches SET state = 'PAUSED' WHERE batchId = :batchId AND finishedAtMs IS NULL AND state != 'PAUSED'")
    internal abstract suspend fun pauseBatch(batchId: String): Int
    @Query("UPDATE transfer_queue SET state = 'QUEUED' WHERE batchId = :batchId AND state IN ('SENDING', 'VERIFYING')")
    internal abstract suspend fun resetInterruptedTransfers(batchId: String)
    @Query("""
        SELECT errorCode FROM batches WHERE errorCode IS NOT NULL
        ORDER BY finishedAtMs IS NULL DESC, COALESCE(finishedAtMs, createdAtMs) DESC, rowid DESC LIMIT 1
    """)
    internal abstract fun observeTransferError(): Flow<String?>
    @Query("""
        UPDATE transfer_queue SET state = 'QUEUED', errorCode = NULL, attemptCount = 0, retryAtMs = NULL
        WHERE state = 'FAILED' AND batchId IN (SELECT batchId FROM batches WHERE state = 'FAILED'
            AND (ciemniaId IS NULL OR ciemniaId = :ciemniaId) AND (:batchId IS NULL OR batchId = :batchId))
    """)
    internal abstract suspend fun retryFailedTransfers(ciemniaId: String, batchId: String?)
    @Query("""
        UPDATE batches SET state = 'QUEUED', finishedAtMs = NULL, errorCode = NULL, attemptCount = 0,
            retryAtMs = NULL, sendRequested = 1
        WHERE state = 'FAILED' AND (ciemniaId IS NULL OR ciemniaId = :ciemniaId) AND (:batchId IS NULL OR batchId = :batchId)
    """)
    internal abstract suspend fun retryFailedBatches(ciemniaId: String, batchId: String?)
    @Query("""
        UPDATE transfer_queue SET state = 'QUEUED', errorCode = NULL, attemptCount = 0, retryAtMs = NULL, sendNow = 1
        WHERE state = 'FAILED' AND batchId = :batchId AND EXISTS (SELECT 1 FROM batches b
            WHERE b.batchId = :batchId AND b.finishedAtMs IS NULL AND b.state != 'PAUSED'
            AND (b.ciemniaId IS NULL OR b.ciemniaId = :ciemniaId))
    """)
    internal abstract suspend fun retryFailedItemsInPendingBatch(ciemniaId: String, batchId: String)
    @Query("SELECT EXISTS(SELECT 1 FROM batches WHERE state = 'FAILED' UNION ALL SELECT 1 FROM transfer_queue WHERE state = 'FAILED')")
    internal abstract fun observeFailedTransfers(): Flow<Boolean>
    @Query("SELECT EXISTS(SELECT 1 FROM batches WHERE state = 'FAILED' AND (ciemniaId IS NULL OR ciemniaId = :ciemniaId))")
    internal abstract fun observeRetryableBatches(ciemniaId: String): Flow<Boolean>
    @Query("""
        SELECT COUNT(*) AS total, COUNT(CASE WHEN q.state IN ('RECEIVED', 'FAILED', 'CANCELLED') THEN 1 END) AS completed
        FROM transfer_queue q JOIN batches b ON q.batchId = b.batchId WHERE b.finishedAtMs IS NULL AND q.removedFromQueue = 0
    """)
    internal abstract suspend fun queueProgress(): QueueProgress
    @Query("""
        UPDATE transfer_queue SET state = 'FAILED', errorCode = :code, retryAtMs = NULL
        WHERE batchId = :batchId AND state IN ('QUEUED', 'SENDING', 'VERIFYING') AND (NOT :onlyPriority OR sendNow = 1)
    """)
    internal abstract suspend fun failPendingTransfers(batchId: String, code: String, onlyPriority: Boolean)
    @Query("SELECT * FROM transfer_queue WHERE batchId = :batchId ORDER BY position")
    abstract suspend fun transfers(batchId: String): List<TransferQueueEntity>
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM transfer_queue WHERE batchId = :batchId")
    internal abstract suspend fun nextTransferPosition(batchId: String): Int
    @Query("SELECT * FROM receipts WHERE mediaId = :mediaId ORDER BY receiptId")
    abstract suspend fun receipts(mediaId: String): List<ReceiptEntity>
    @Query("SELECT * FROM receipts WHERE ciemniaId = :ciemniaId AND fileId = :fileId")
    internal abstract suspend fun receipt(ciemniaId: String, fileId: String): ReceiptEntity?
    @Query("SELECT * FROM media_opens WHERE mediaId = :mediaId") abstract suspend fun opens(mediaId: String): MediaOpenEntity?
    @Query("SELECT * FROM cleaner_ignores WHERE mediaId = :mediaId ORDER BY category")
    abstract suspend fun ignores(mediaId: String): List<CleanerIgnoreEntity>
    @Query("SELECT * FROM watermark_presets ORDER BY presetId") abstract suspend fun presets(): List<WatermarkPresetEntity>
    @Query("SELECT * FROM source_apps WHERE sourceApp = :sourceApp") abstract suspend fun sourceApp(sourceApp: String): SourceAppEntity?
    @Query("SELECT * FROM event_log ORDER BY occurredAtMs DESC, eventId DESC LIMIT 500")
    abstract suspend fun events(): List<EventLogEntity>
    @Query("""
        SELECT * FROM event_log WHERE type GLOB 'CIEMNIA_*' ORDER BY occurredAtMs DESC, eventId DESC LIMIT 500
    """)
    internal abstract fun observeTransferEvents(): Flow<List<EventLogEntity>>
    @Query("""
        DELETE FROM event_log WHERE eventId IN (
            SELECT eventId FROM event_log WHERE type GLOB 'CIEMNIA_*'
            ORDER BY occurredAtMs DESC, eventId DESC LIMIT -1 OFFSET 500
        )
    """)
    internal abstract suspend fun trimTransferEvents()
    @Query("SELECT * FROM transfer_queue WHERE batchId = :batchId ORDER BY position")
    abstract fun observeTransfers(batchId: String): Flow<List<TransferQueueEntity>>
}
