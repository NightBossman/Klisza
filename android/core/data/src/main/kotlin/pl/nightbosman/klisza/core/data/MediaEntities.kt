package pl.nightbosman.klisza.core.data

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Ignore
import androidx.room.PrimaryKey
import pl.nightbosman.klisza.core.model.*

@Entity(tableName = "albums", indices = [Index(value = ["volumeName", "path"], unique = true)])
data class AlbumEntity(
    @PrimaryKey val albumId: String,
    val volumeName: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val path: String,
    val name: String,
    val folderClass: FolderClass = FolderClass.UNKNOWN,
    val coverMediaId: String? = null,
    val sortField: SortField? = null,
    val sortDirection: SortDirection? = null,
    val hideScope: HideScope? = null,
    val archiveToCiemnia: Boolean = false,
    val newItemsPolicy: NewItemsPolicy = NewItemsPolicy.REMIND,
    val missingSinceMs: Long? = null,
    @ColumnInfo(defaultValue = "0") val isDraft: Boolean = false,
)

@Entity(
    tableName = "media_items",
    indices = [Index(value = ["volumeName", "mediaStoreId"], unique = true), Index("albumId"),
        Index("takenAt"), Index("contentHash"), Index("sourceApp")],
    foreignKeys = [ForeignKey(entity = AlbumEntity::class, parentColumns = ["albumId"],
        childColumns = ["albumId"], onDelete = ForeignKey.RESTRICT)],
)
data class MediaItemEntity(
    @PrimaryKey val mediaId: String,
    val volumeName: String,
    val mediaStoreId: Long?,
    val path: String,
    val displayName: String,
    val mediaType: MediaType,
    val mimeType: String,
    val albumId: String?,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val rotationDegrees: Int = 0,
    val durationMs: Long? = null,
    val exifTakenAtMs: Long? = null,
    val mediaStoreTakenAtMs: Long? = null,
    val fileNameTakenAtMs: Long? = null,
    val modifiedAtMs: Long,
    val addedAtMs: Long? = null,
    val takenAt: Long? = null,
    val isSuspiciousDate: Boolean = false,
    val detectedFormat: String? = null,
    val sourceApp: String? = null,
    val thumbHash: ByteArray? = null,
    val contentHash: String? = null,
    val perceptualHash: Long? = null,
    val generationModified: Long = 0,
    val isPrivate: Boolean = false,
    val isMissing: Boolean = false,
    val enrichmentVersion: Int = 0,
    val ownerPackageName: String? = null,
    @ColumnInfo(defaultValue = "1") val takenAtHasTime: Boolean = true,
    @ColumnInfo(defaultValue = "0") val isAnimated: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isMotionPhoto: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isHdr: Boolean = false,
    val cameraModel: String? = null,
    val videoFrameRate: Int? = null,
    @ColumnInfo(defaultValue = "0") val hasExif: Boolean = false,
    val meanBrightness: Double? = null,
    val laplacianVariance: Double? = null,
    /** When the item moved into its current album; null means since MediaStore added it. */
    val albumAddedAtMs: Long? = null,
) {
    @get:Ignore val pixelArea: Long get() = width.toLong() * height
    @get:Ignore val undated: Boolean get() = takenAt == null
}

@Entity(tableName = "index_sync")
data class IndexSyncEntity(
    @PrimaryKey val volumeName: String,
    val mediaStoreVersion: String,
    val generation: Long,
)

@Entity(tableName = "favorites", foreignKeys = [ForeignKey(entity = MediaItemEntity::class,
    parentColumns = ["mediaId"], childColumns = ["mediaId"], onDelete = ForeignKey.RESTRICT)])
data class FavoriteEntity(@PrimaryKey val mediaId: String, val addedAtMs: Long)

@Entity(tableName = "hide_rules", indices = [Index("albumId"),
    Index(value = ["type", "albumId"], unique = true), Index(value = ["type", "sourceApp"], unique = true)],
    foreignKeys = [ForeignKey(entity = AlbumEntity::class, parentColumns = ["albumId"],
        childColumns = ["albumId"], onDelete = ForeignKey.RESTRICT)])
data class HideRuleEntity(
    @PrimaryKey val ruleId: String,
    val type: HideRuleType,
    val albumId: String? = null,
    val sourceApp: String? = null,
    val scope: HideScope = HideScope.APP,
) {
    init {
        require(when (type) {
            HideRuleType.BY_FOLDER -> albumId != null && sourceApp == null
            HideRuleType.BY_APP -> sourceApp != null && albumId == null
        })
    }
}

@Entity(tableName = "trash", indices = [Index("originalAlbumId"), Index("expiresAtMs")],
    foreignKeys = [ForeignKey(entity = MediaItemEntity::class, parentColumns = ["mediaId"],
        childColumns = ["mediaId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = AlbumEntity::class, parentColumns = ["albumId"],
            childColumns = ["originalAlbumId"], onDelete = ForeignKey.RESTRICT)])
data class TrashEntity(
    @PrimaryKey val mediaId: String,
    val originalAlbumId: String?,
    val originalPath: String,
    val originalDisplayName: String,
    val trashedPath: String,
    val trashedAtMs: Long,
    val expiresAtMs: Long?,
    val isExpiryHeld: Boolean = false,
    val retentionStartedAtMs: Long? = null,
)
