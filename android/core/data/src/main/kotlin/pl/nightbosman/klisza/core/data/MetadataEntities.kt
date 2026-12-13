package pl.nightbosman.klisza.core.data

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import pl.nightbosman.klisza.core.model.*

@Entity(tableName = "batches", indices = [Index("createdAtMs"), Index(value = ["finishedAtMs", "state"])])
data class BatchEntity(
    @PrimaryKey val batchId: String,
    val createdAtMs: Long,
    val state: TransferState = TransferState.QUEUED,
    val finishedAtMs: Long? = null,
    val totalBytes: Long? = null,
    val ciemniaId: String? = null,
    @ColumnInfo(defaultValue = "0") val sendRequested: Boolean = false,
    @ColumnInfo(defaultValue = "0") val attemptCount: Int = 0,
    val errorCode: String? = null,
    val retryAtMs: Long? = null,
    @ColumnInfo(defaultValue = "0") val automaticArchive: Boolean = false,
)

@Entity(tableName = "transfer_queue", indices = [Index("mediaId"), Index("state"),
    Index(value = ["batchId", "mediaId"], unique = true), Index(value = ["batchId", "position"], unique = true)],
    foreignKeys = [ForeignKey(entity = BatchEntity::class, parentColumns = ["batchId"],
        childColumns = ["batchId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = MediaItemEntity::class, parentColumns = ["mediaId"],
            childColumns = ["mediaId"], onDelete = ForeignKey.RESTRICT)])
data class TransferQueueEntity(
    @PrimaryKey val fileId: String,
    val batchId: String,
    val mediaId: String,
    val position: Int,
    val state: TransferState = TransferState.QUEUED,
    val offsetBytes: Long = 0,
    val attemptCount: Int = 0,
    val errorCode: String? = null,
    val retryAtMs: Long? = null,
    val deleteAfterReceipt: Boolean = false,
    @ColumnInfo(defaultValue = "0") val privateApproved: Boolean = false,
    val declaration: String? = null,
    @ColumnInfo(defaultValue = "0") val sendNow: Boolean = false,
    @ColumnInfo(defaultValue = "0") val removedFromQueue: Boolean = false,
)

@Entity(tableName = "receipts", indices = [Index("mediaId"), Index("contentHash"),
    Index(value = ["ciemniaId", "fileId"], unique = true)],
    foreignKeys = [ForeignKey(entity = MediaItemEntity::class, parentColumns = ["mediaId"],
        childColumns = ["mediaId"], onDelete = ForeignKey.RESTRICT)])
data class ReceiptEntity(
    @PrimaryKey val receiptId: String,
    val mediaId: String,
    val fileId: String,
    val ciemniaId: String,
    val contentHash: String,
    val savedPath: String,
    val via: ReceiptVia,
    val receivedAtMs: Long,
)

@Entity(tableName = "media_opens", foreignKeys = [ForeignKey(entity = MediaItemEntity::class,
    parentColumns = ["mediaId"], childColumns = ["mediaId"], onDelete = ForeignKey.RESTRICT)])
data class MediaOpenEntity(@PrimaryKey val mediaId: String, val openCount: Long, val lastOpenedAtMs: Long)

@Entity(tableName = "video_positions", foreignKeys = [ForeignKey(entity = MediaItemEntity::class,
    parentColumns = ["mediaId"], childColumns = ["mediaId"], onDelete = ForeignKey.CASCADE)])
data class VideoPositionEntity(@PrimaryKey val mediaId: String, val generationModified: Long,
    val modifiedAtMs: Long, val sizeBytes: Long, val positionMs: Long)

@Entity(tableName = "cleaner_ignores", primaryKeys = ["mediaId", "category"],
    foreignKeys = [ForeignKey(entity = MediaItemEntity::class, parentColumns = ["mediaId"],
        childColumns = ["mediaId"], onDelete = ForeignKey.RESTRICT)])
data class CleanerIgnoreEntity(val mediaId: String, val category: CleanerCategory, val ignoredAtMs: Long)

@Entity(tableName = "watermark_presets")
data class WatermarkPresetEntity(
    @PrimaryKey val presetId: String,
    val name: String,
    val text: String,
    val sizePercent: Float = 4f,
    val positionX: Float = 0.5f,
    val positionY: Float = 0.5f,
    val opacity: Float = 0.6f,
    val color: WatermarkColor = WatermarkColor.AUTO,
    val mode: WatermarkMode = WatermarkMode.SINGLE,
    val lastUsedAtMs: Long? = null,
)

@Entity(tableName = "source_apps")
data class SourceAppEntity(
    @PrimaryKey val sourceApp: String,
    val label: String,
    val icon: ByteArray?,
    val updatedAtMs: Long,
) {
    override fun equals(other: Any?): Boolean = other is SourceAppEntity &&
        sourceApp == other.sourceApp && label == other.label &&
        icon.contentEquals(other.icon) && updatedAtMs == other.updatedAtMs

    override fun hashCode(): Int {
        var hash = sourceApp.hashCode()
        hash = 31 * hash + label.hashCode()
        hash = 31 * hash + icon.contentHashCode()
        hash = 31 * hash + updatedAtMs.hashCode()
        return hash
    }
}

@Entity(tableName = "event_log", indices = [Index("occurredAtMs"), Index(value = ["type", "occurredAtMs"])])
data class EventLogEntity(
    @PrimaryKey(autoGenerate = true) val eventId: Long = 0,
    val occurredAtMs: Long,
    val type: String,
    val errorCode: String? = null,
)
