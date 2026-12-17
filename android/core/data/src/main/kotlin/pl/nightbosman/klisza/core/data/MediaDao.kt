package pl.nightbosman.klisza.core.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import pl.nightbosman.klisza.core.model.CleanerCategory
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.HideScope
import pl.nightbosman.klisza.core.model.NewItemsPolicy
import pl.nightbosman.klisza.core.model.SortDirection
import pl.nightbosman.klisza.core.model.SortField

private const val PENDING_ENRICHMENT = "FROM media_items WHERE enrichmentVersion < :version AND mediaStoreId IS NOT NULL AND isMissing = 0 AND isPrivate = 0 AND mediaId NOT IN (SELECT mediaId FROM trash)"
private const val IS_FAVORITE = "EXISTS(SELECT 1 FROM favorites f WHERE f.mediaId = m.mediaId)"
private const val IS_ON_PC = "EXISTS(SELECT 1 FROM receipts r WHERE r.mediaId = m.mediaId)"
private const val GRID_MEDIA_COLUMNS = "m.mediaId, m.volumeName, m.mediaStoreId, m.path, m.displayName, m.mediaType, m.sizeBytes, m.generationModified, m.modifiedAtMs, m.takenAt, m.durationMs, m.width, m.height, m.thumbHash, m.mimeType, m.detectedFormat, m.isAnimated, m.isMotionPhoto, m.isHdr"
private const val GRID_COLUMNS = GRID_MEDIA_COLUMNS + ", " + IS_FAVORITE + " AS isFavorite, " + IS_ON_PC + " AS isOnPc"
private const val NOW_MS = "CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER)"
private const val AVAILABLE_MEDIA = "m.isMissing = 0 AND m.isPrivate = 0 AND m.mediaStoreId IS NOT NULL AND m.mediaId NOT IN (SELECT mediaId FROM trash)"
private const val APP_HIDDEN = "(m.ownerPackageName IS NOT NULL AND m.ownerPackageName IN (SELECT h.sourceApp FROM hide_rules h WHERE h.type = 'BY_APP' AND h.sourceApp IS NOT NULL))"
private const val DIRECT_HIDE_SCOPE = "COALESCE(a.hideScope, (SELECT h.scope FROM hide_rules h WHERE h.albumId = a.albumId))"
private const val SYSTEM_HIDE_PARENT = "EXISTS (" +
    "SELECT 1 FROM albums parent WHERE parent.volumeName = a.volumeName AND parent.hideScope = 'SYSTEM' " +
    "AND parent.path != '' AND substr(a.path, 1, length(parent.path)) = parent.path)"
private const val FOLDER_HIDE_SCOPE = "COALESCE(" + DIRECT_HIDE_SCOPE +
    ", CASE WHEN " + SYSTEM_HIDE_PARENT + " THEN 'SYSTEM' END)"
private const val HIDDEN_ALBUMS = "SELECT a.albumId FROM albums a WHERE a.hideScope IS NOT NULL" +
    " OR EXISTS (SELECT 1 FROM hide_rules h WHERE h.albumId = a.albumId) OR " + SYSTEM_HIDE_PARENT
private const val FOLDER_VISIBLE = "(m.albumId IS NULL OR m.albumId NOT IN (" + HIDDEN_ALBUMS + "))"
private const val GRID_HIDE_FILTER = "NOT " + APP_HIDDEN + " AND " + FOLDER_VISIBLE
private const val GRID_VISIBILITY = AVAILABLE_MEDIA + " AND " + GRID_HIDE_FILTER
private const val GRID_FROM = " FROM media_items m WHERE " + GRID_VISIBILITY
private const val CLEANER_SCOPE = GRID_VISIBILITY + " AND (:albumId IS NULL OR m.albumId = :albumId)"
private const val CLEANER_NOT_IGNORED =
    "NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = :category)"
private const val DUPLICATE_SCOPE = CLEANER_SCOPE +
    " AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'EXACT_DUPLICATES')"
private const val SYSTEM_HIDDEN_ALBUMS = "SELECT a.albumId FROM albums a WHERE a.hideScope = 'SYSTEM'" +
    " OR (a.hideScope IS NULL AND EXISTS (SELECT 1 FROM hide_rules h WHERE h.albumId = a.albumId AND h.scope = 'SYSTEM'))" +
    " OR " + SYSTEM_HIDE_PARENT
private const val SYSTEM_HIDDEN = "(m.albumId IS NOT NULL AND m.albumId IN (" + SYSTEM_HIDDEN_ALBUMS + "))"
private const val STATS_COLUMNS = GRID_COLUMNS + ", m.albumId, m.rotationDegrees, m.isSuspiciousDate, " +
    SYSTEM_HIDDEN + " AS systemHidden, NOT (" + GRID_VISIBILITY + ") AS hidden"
private const val STATS_VISIBILITY = "(" + GRID_VISIBILITY + " OR (:includeHidden AND (" + AVAILABLE_MEDIA +
    " OR (m.isPrivate = 0 AND m.mediaId NOT IN (SELECT mediaId FROM trash) AND " + SYSTEM_HIDDEN + "))))"
private const val GRID_ITEMS = "SELECT " + GRID_COLUMNS + GRID_FROM
private const val ARCHIVE_UNSENT = "NOT " + IS_ON_PC + " AND NOT EXISTS (" +
    "SELECT 1 FROM transfer_queue q JOIN batches b ON b.batchId = q.batchId " +
    "WHERE q.mediaId = m.mediaId AND q.removedFromQueue = 0 AND b.finishedAtMs IS NULL " +
    "AND q.state IN ('QUEUED', 'SENDING', 'VERIFYING'))"
private const val ARCHIVE_MISSING = " FROM media_items m WHERE " + GRID_VISIBILITY +
    " AND m.albumId = :albumId AND " + ARCHIVE_UNSENT
private const val AUTO_ARCHIVE_VISIBLE = GRID_VISIBILITY + " AND EXISTS (SELECT 1 FROM albums a " +
    "WHERE a.albumId = m.albumId AND a.archiveToCiemnia = 1 AND a.newItemsPolicy = 'AUTO' AND a.missingSinceMs IS NULL)"
private const val GRID_ORDER = " ORDER BY m.takenAt DESC, m.mediaId"
// The dated bound lets SQLite walk the takenAt index from the previous page; undated rows follow in id order.
private const val DATED_PAGE = " AND m.takenAt <= :afterTime AND (m.takenAt < :afterTime OR m.mediaId > :afterId)" +
    GRID_ORDER + " LIMIT :limit"
private const val UNDATED_PAGE = " AND m.takenAt IS NULL AND m.mediaId > :afterId" + GRID_ORDER + " LIMIT :limit"
private const val PHOTOS_GRID = GRID_ITEMS +
    " AND (:minImagePx = 0 OR m.mediaType != 'IMAGE' OR m.width <= 0 OR m.height <= 0 OR MAX(m.width, m.height) >= :minImagePx)"
private const val ALBUM_GRID = "SELECT " + GRID_COLUMNS + " FROM media_items m WHERE m.albumId = :albumId AND " +
    AVAILABLE_MEDIA + " AND (" + GRID_HIDE_FILTER + " OR (:showHidden AND NOT EXISTS (" +
    "SELECT 1 FROM media_items m WHERE m.albumId = :albumId AND " + GRID_VISIBILITY + ")))"
private const val SCREENSHOTS = "m.albumId IN (SELECT albumId FROM albums WHERE path IN ('DCIM/Screenshots/', 'DCIM/ScreenRecorder/', 'Pictures/Screenshots/'))"
private const val STATS_BREAKDOWN_COLUMNS = ", m.takenAtHasTime, m.cameraModel, m.videoFrameRate, m.enrichmentVersion, m.isMissing, " +
    "album.name AS folderName, album.path AS folderPath, m.sourceApp, s.label AS sourceLabel, " +
    "COALESCE(" + SCREENSHOTS + ", 0) AS screenshot, COALESCE(album.archiveToCiemnia, 0) AS archived, " +
    "CASE WHEN album.archiveToCiemnia THEN (SELECT MAX(NULLIF(r.receivedAtMs, 0)) FROM receipts r " +
    "WHERE r.mediaId = m.mediaId) END AS lastArchiveAt"
private const val SOURCE_FILTER = " AND (:filterSource = 0 OR m.sourceApp = :sourceApp)"
private const val FAVORITES_GRID = "SELECT " + GRID_MEDIA_COLUMNS + ", 1 AS isFavorite, " + IS_ON_PC + " AS isOnPc" +
    " FROM favorites f JOIN media_items m ON m.mediaId = f.mediaId WHERE " + GRID_VISIBILITY + SOURCE_FILTER
private const val VIDEOS_GRID = GRID_ITEMS + " AND m.mediaType = 'VIDEO'" + SOURCE_FILTER
private const val SCREENSHOTS_GRID = GRID_ITEMS + " AND " + SCREENSHOTS + SOURCE_FILTER
private val GRID_TABLES = arrayOf("favorites", "receipts", "media_items", "trash", "hide_rules", "albums")
private val STATS_TABLES = arrayOf("media_items", "albums", "source_apps", "receipts", "trash", "hide_rules")
private val CLEANER_BASE_TABLES = arrayOf("media_items", "albums", "favorites", "receipts", "trash", "hide_rules", "cleaner_ignores")
private val CLEANER_TIMED_TABLES = arrayOf("media_items", "albums", "favorites", "receipts", "trash", "hide_rules", "cleaner_ignores", "media_opens", "source_apps")
private const val STATS_PAGE_SIZE = 4000
private const val SCREENSHOT_PATH_LIST = "('DCIM/Screenshots/', 'DCIM/ScreenRecorder/', 'Pictures/Screenshots/')"
private const val STATS_COMPACT_BASE = "m.rowid AS rowId, m.mediaId, m.sizeBytes, m.takenAt, m.durationMs, m.width, m.height, " +
    "m.detectedFormat, m.cameraModel, m.videoFrameRate, m.albumId, " +
    "CASE WHEN album.path IN " + SCREENSHOT_PATH_LIST + " THEN m.sourceApp END AS sourceApp, " +
    "CASE WHEN album.archiveToCiemnia THEN (SELECT MAX(NULLIF(r.receivedAtMs, 0)) FROM receipts r WHERE r.mediaId = m.mediaId) END AS lastArchiveAt"
private const val STATS_COMPACT_FLAGS =
    "(CASE WHEN m.mediaType = 'VIDEO' THEN 1 ELSE 0 END) " +
    "| (CASE WHEN m.isSuspiciousDate THEN 2 ELSE 0 END) " +
    "| (CASE WHEN m.takenAtHasTime THEN 4 ELSE 0 END) " +
    "| (CASE WHEN m.mediaStoreId IS NOT NULL AND m.isMissing = 0 THEN 8 ELSE 0 END) " +
    "| (CASE WHEN m.mediaStoreId IS NOT NULL AND m.isMissing = 0 AND m.enrichmentVersion < :statsVersion THEN 16 ELSE 0 END) " +
    "| (CASE WHEN album.path IN " + SCREENSHOT_PATH_LIST + " THEN 32 ELSE 0 END) " +
    "| (CASE WHEN album.archiveToCiemnia THEN 64 ELSE 0 END) " +
    "| (CASE WHEN album.archiveToCiemnia AND " + IS_ON_PC + " THEN 128 ELSE 0 END) " +
    "| (CASE WHEN (m.rotationDegrees % 180) != 0 THEN 512 ELSE 0 END)"
private const val EXACT_DUPLICATES_SQL = """
        WITH scoped AS (
            SELECT m.mediaId, m.contentHash, m.sizeBytes FROM media_items m
            WHERE m.contentHash IS NOT NULL AND
    """ + DUPLICATE_SCOPE + """
        ), exact_groups AS (
            SELECT contentHash, sizeBytes FROM scoped GROUP BY contentHash, sizeBytes HAVING COUNT(*) > 1
        )
        SELECT
    """ + GRID_COLUMNS + """, m.contentHash
        FROM scoped s JOIN exact_groups g ON g.contentHash = s.contentHash AND g.sizeBytes = s.sizeBytes
        JOIN media_items m ON m.mediaId = s.mediaId
        ORDER BY m.sizeBytes DESC, m.contentHash,
            (m.path LIKE 'DCIM/Camera/%') DESC,
            (m.addedAtMs IS NULL), m.addedAtMs, m.mediaId
    """

@Dao
abstract class MediaDao(private val db: RoomDatabase) {
    @Insert protected abstract suspend fun insertAlbum(album: AlbumEntity)
    @Update protected abstract suspend fun updateAlbum(album: AlbumEntity): Int
    @Insert protected abstract suspend fun insertItem(item: MediaItemEntity)
    @Update protected abstract suspend fun updateItem(item: MediaItemEntity): Int
    @Insert internal abstract suspend fun insertItems(items: List<MediaItemEntity>)
    @Update internal abstract suspend fun updateItems(items: List<MediaItemEntity>)

    // Room's generic upsert can swallow a conflict on a different unique key.
    @Transaction
    open suspend fun putAlbum(album: AlbumEntity) {
        if (updateAlbum(album) == 0) insertAlbum(album)
    }

    @Transaction
    open suspend fun putItems(items: List<MediaItemEntity>) {
        items.forEach { if (updateItem(it) == 0) insertItem(it) }
    }

    @Upsert abstract suspend fun putSync(sync: IndexSyncEntity)
    @Query("SELECT * FROM albums WHERE albumId = :albumId")
    abstract suspend fun album(albumId: String): AlbumEntity?
    @Query("UPDATE albums SET archiveToCiemnia = :enabled, newItemsPolicy = :policy WHERE albumId = :albumId AND missingSinceMs IS NULL")
    protected abstract suspend fun updateAlbumArchive(albumId: String, enabled: Boolean, policy: NewItemsPolicy): Int
    @Query("DELETE FROM archive_arrivals WHERE albumId = :albumId")
    protected abstract suspend fun clearArchiveArrivals(albumId: String)
    @Query("UPDATE archive_arrivals SET automatic = 0 WHERE albumId = :albumId AND automatic = 1")
    protected abstract suspend fun disarmAlbumArchive(albumId: String)
    @Transaction
    open suspend fun setAlbumArchive(albumId: String, enabled: Boolean, policy: NewItemsPolicy): Int {
        val changed = updateAlbumArchive(albumId, enabled, policy)
        if (changed != 0) when {
            !enabled || policy == NewItemsPolicy.NONE -> clearArchiveArrivals(albumId)
            policy != NewItemsPolicy.AUTO -> disarmAlbumArchive(albumId)
        }
        return changed
    }

    @Query("""INSERT OR REPLACE INTO archive_arrivals (mediaId, albumId, automatic)
        SELECT m.mediaId, a.albumId, (a.newItemsPolicy = 'AUTO')
        FROM media_items m JOIN albums a ON a.albumId = m.albumId
        WHERE m.mediaId = :mediaId AND a.archiveToCiemnia = 1 AND a.newItemsPolicy != 'NONE'
        AND """ + GRID_VISIBILITY + " AND NOT " + IS_ON_PC)
    internal abstract suspend fun markArchiveArrival(mediaId: String)
    @Query("DELETE FROM archive_arrivals WHERE mediaId = :mediaId")
    internal abstract suspend fun clearArchiveArrival(mediaId: String)
    @Query("SELECT EXISTS(SELECT 1 FROM archive_arrivals WHERE automatic = 1)")
    internal abstract fun observeAutomaticArchivePending(): Flow<Boolean>
    @Query("""SELECT m.mediaId, m.sizeBytes, m.isPrivate
        FROM archive_arrivals p JOIN media_items m ON p.mediaId = m.mediaId AND p.albumId = m.albumId
        WHERE p.automatic = 1 AND """ + AUTO_ARCHIVE_VISIBLE + " AND " + ARCHIVE_UNSENT + " ORDER BY m.mediaId")
    internal abstract suspend fun automaticArchiveCandidates(): List<TransferCandidate>
    @Query("UPDATE archive_arrivals SET automatic = 0 WHERE automatic = 1")
    internal abstract suspend fun disarmArchiveArrivals()
    @Query("SELECT EXISTS(SELECT 1 FROM media_items m WHERE m.mediaId = :mediaId AND " +
        AUTO_ARCHIVE_VISIBLE + " AND NOT " + IS_ON_PC + ")")
    internal abstract suspend fun canArchiveAutomatically(mediaId: String): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM index_sync WHERE generation >= 0)")
    abstract suspend fun hasScannedVolume(): Boolean
    @Query("SELECT m.* FROM media_items m WHERE m.mediaId > :after AND " + GRID_VISIBILITY +
        " AND EXISTS (SELECT 1 FROM index_sync s WHERE s.volumeName = m.volumeName AND s.generation >= 0)" +
        " AND (:archivedOnly = EXISTS (SELECT 1 FROM albums a WHERE a.albumId = m.albumId AND a.archiveToCiemnia = 1))" +
        " AND NOT EXISTS (SELECT 1 FROM receipts r WHERE r.mediaId = m.mediaId AND r.ciemniaId = :receiver)" +
        " ORDER BY m.mediaId LIMIT :limit")
    abstract suspend fun receiptRecoveryCandidates(receiver: String, archivedOnly: Boolean, after: String,
        limit: Int): List<MediaItemEntity>
    @Query("SELECT EXISTS(SELECT 1 FROM media_items m WHERE m.mediaId = :mediaId AND " + GRID_VISIBILITY + ")")
    internal abstract suspend fun visibleForReceiptRecovery(mediaId: String): Boolean
    @Query("SELECT m.mediaId, m.sizeBytes, m.isPrivate" + ARCHIVE_MISSING + " ORDER BY m.mediaId")
    internal abstract suspend fun missingArchiveItems(albumId: String): List<TransferCandidate>
    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(MAX(0, m.sizeBytes)), 0) AS bytes" + ARCHIVE_MISSING)
    abstract fun observeMissingArchive(albumId: String): Flow<ArchiveMissing>
    @Query("SELECT * FROM media_items WHERE mediaId = :mediaId")
    abstract suspend fun item(mediaId: String): MediaItemEntity?

    @Query("SELECT " + GRID_COLUMNS + """,
        m.isPrivate, COALESCE(a.archiveToCiemnia, 0) AS archived, q.state AS transferState,
        COALESCE(q.errorCode, b.errorCode) AS errorCode
        FROM media_items m LEFT JOIN albums a ON a.albumId = m.albumId
        LEFT JOIN transfer_queue q ON q.fileId = (
            SELECT candidate.fileId FROM transfer_queue candidate JOIN batches b ON b.batchId = candidate.batchId
            WHERE candidate.mediaId = m.mediaId AND candidate.removedFromQueue = 0
                AND candidate.state IN ('QUEUED', 'SENDING', 'VERIFYING', 'FAILED')
            ORDER BY CASE candidate.state WHEN 'VERIFYING' THEN 0 WHEN 'SENDING' THEN 1 WHEN 'QUEUED' THEN 2 ELSE 3 END,
                b.createdAtMs DESC, candidate.fileId LIMIT 1
        )
        LEFT JOIN batches b ON b.batchId = q.batchId
        WHERE m.mediaId IN (:ids) AND m.isMissing = 0 AND m.mediaId NOT IN (SELECT mediaId FROM trash)
    """)
    abstract suspend fun deletionItems(ids: List<String>): List<DeletionItem>

    @Query("SELECT mediaId, sizeBytes, isPrivate FROM media_items WHERE mediaId IN (:ids) AND isMissing = 0")
    internal abstract suspend fun transferCandidates(ids: List<String>): List<TransferCandidate>
    @Query("UPDATE media_items SET albumAddedAtMs = CASE WHEN albumId IS :albumId THEN albumAddedAtMs ELSE " + NOW_MS + " END, albumId = :albumId, volumeName = :volume, mediaStoreId = :storeId, path = :path, displayName = :name, generationModified = :generation, isMissing = 0 WHERE mediaId = :mediaId AND isPrivate = 0")
    protected abstract suspend fun updateItemLocation(mediaId: String, albumId: String, volume: String, storeId: Long,
        path: String, name: String, generation: Long): Int
    @Transaction
    open suspend fun relocateItem(mediaId: String, albumId: String, volume: String, storeId: Long,
        path: String, name: String, generation: Long): Int {
        val albumChanged = item(mediaId)?.albumId != albumId
        val changed = updateItemLocation(mediaId, albumId, volume, storeId, path, name, generation)
        if (changed != 0 && albumChanged) markArchiveArrival(mediaId)
        return changed
    }
    @Query("""
        UPDATE media_items SET albumId = NULL, volumeName = :volume, mediaStoreId = NULL, path = :path,
            isPrivate = 1, isMissing = 0
        WHERE mediaId = :mediaId AND mediaId NOT IN (SELECT mediaId FROM trash)
    """)
    abstract suspend fun moveToPrivate(mediaId: String, volume: String, path: String): Int
    @Query("""
        UPDATE media_items SET albumId = :albumId, volumeName = :volume, mediaStoreId = :storeId, path = :path,
            displayName = :name, generationModified = :generation, isPrivate = 0, isMissing = 0,
            albumAddedAtMs = CASE WHEN isPrivate = 1 THEN """ + NOW_MS + """ ELSE albumAddedAtMs END
        WHERE mediaId = :mediaId AND (isPrivate = 1 OR (volumeName = :volume AND mediaStoreId = :storeId AND path = :path))
          AND mediaId NOT IN (SELECT mediaId FROM trash)
    """)
    abstract suspend fun moveFromPrivate(mediaId: String, albumId: String, volume: String, storeId: Long,
        path: String, name: String, generation: Long): Int
    @Query("""
        UPDATE media_items SET path = :target || substr(path, length(:source) + 1)
        WHERE volumeName = :volume AND isPrivate = 0 AND substr(path, 1, length(:source)) = :source COLLATE NOCASE
    """)
    abstract suspend fun relocateFolderItems(volume: String, source: String, target: String)
    @Query("""
        UPDATE media_items SET path = :target || substr(path, length(:source) + 1)
        WHERE albumId IN (:albumIds) AND isPrivate = 0 AND substr(path, 1, length(:source)) = :source COLLATE NOCASE
    """)
    internal abstract suspend fun relocateAlbumItems(albumIds: List<String>, source: String, target: String)
    @Query("SELECT mediaId, COALESCE(takenAt, modifiedAtMs) AS sortTime " + PENDING_ENRICHMENT + " AND (:afterTime IS NULL OR COALESCE(takenAt, modifiedAtMs) < :afterTime OR (COALESCE(takenAt, modifiedAtMs) = :afterTime AND mediaId > :afterId)) ORDER BY COALESCE(takenAt, modifiedAtMs) DESC, mediaId LIMIT 64")
    abstract suspend fun pendingEnrichmentPage(version: Int, afterTime: Long?, afterId: String): List<PendingEnrichment>
    @Query("SELECT mediaId " + PENDING_ENRICHMENT + " AND mediaId IN (:ids)")
    abstract suspend fun pendingVisibleEnrichment(version: Int, ids: List<String>): List<String>
    @Query("SELECT COUNT(*) " + PENDING_ENRICHMENT)
    abstract suspend fun pendingEnrichmentCount(version: Int): Int

    @Query("""
        SELECT EXISTS(
            SELECT 1 FROM media_items m WHERE m.sizeBytes > 0 AND m.contentHash IS NULL AND
    """ + AVAILABLE_MEDIA + """
            AND EXISTS (
                SELECT 1 FROM media_items other WHERE other.sizeBytes = m.sizeBytes AND other.mediaId != m.mediaId
                AND other.isMissing = 0 AND other.isPrivate = 0 AND other.mediaStoreId IS NOT NULL
                AND other.mediaId NOT IN (SELECT mediaId FROM trash)
            )
        )
    """)
    abstract suspend fun hasPendingContentHashes(): Boolean

    @Query("""
        WITH repeated_sizes AS (
            SELECT m.sizeBytes FROM media_items m WHERE m.sizeBytes > 0 AND
    """ + AVAILABLE_MEDIA + """ GROUP BY m.sizeBytes HAVING COUNT(*) > 1)
        SELECT m.mediaId, m.sizeBytes FROM media_items m JOIN repeated_sizes USING (sizeBytes)
        WHERE m.contentHash IS NULL AND
    """ + AVAILABLE_MEDIA + " ORDER BY COALESCE(m.takenAt, m.modifiedAtMs) DESC, m.mediaId")
    abstract suspend fun pendingContentHashes(): List<ContentHashCandidate>

    @Query("SELECT m.* FROM media_items m WHERE m.mediaId = :mediaId AND m.sizeBytes = :sizeBytes " +
        "AND m.contentHash IS NULL AND " + AVAILABLE_MEDIA)
    abstract suspend fun contentHashCandidate(mediaId: String, sizeBytes: Long): MediaItemEntity?

    @Query(EXACT_DUPLICATES_SQL)
    abstract fun observeExactDuplicates(albumId: String? = null): Flow<List<ExactDuplicate>>

    @Query(EXACT_DUPLICATES_SQL)
    abstract suspend fun exactDuplicates(albumId: String? = null): List<ExactDuplicate>

    @Query("SELECT " + GRID_COLUMNS + """, m.perceptualHash
        FROM media_items m WHERE m.mediaType = 'IMAGE' AND m.perceptualHash IS NOT NULL AND
    """ + CLEANER_SCOPE + """
        AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'SIMILAR')
        ORDER BY m.width * m.height DESC, m.hasExif DESC, (m.path LIKE 'DCIM/Camera/%') DESC,
            COALESCE(m.takenAt, m.addedAtMs, m.modifiedAtMs), m.mediaId
    """)
    abstract fun observeSimilarCandidates(albumId: String? = null): Flow<List<SimilarCandidate>>

    @Query("""
        SELECT m.mediaId, m.perceptualHash
        FROM media_items m WHERE m.mediaType = 'IMAGE' AND m.perceptualHash IS NOT NULL AND
    """ + CLEANER_SCOPE + """
        AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'SIMILAR')
        ORDER BY m.width * m.height DESC, m.hasExif DESC, (m.path LIKE 'DCIM/Camera/%') DESC,
            COALESCE(m.takenAt, m.addedAtMs, m.modifiedAtMs), m.mediaId
    """)
    abstract suspend fun similarHashCandidates(albumId: String? = null): List<SimilarHashCandidate>

    @Query("SELECT " + GRID_COLUMNS + " FROM media_items m WHERE m.mediaId IN (:ids)")
    internal abstract suspend fun gridItemsByIds(ids: List<String>): List<GridMediaItem>

    suspend fun loadGridItemsByIds(ids: kotlin.collections.Collection<String>): Map<String, GridMediaItem> {
        if (ids.isEmpty()) return emptyMap()
        val items = HashMap<String, GridMediaItem>(ids.size * 2)
        for (chunk in ids.chunked(500)) {
            for (item in gridItemsByIds(chunk)) items[item.mediaId] = item
        }
        return items
    }

    @Query("""
        SELECT m.mediaId,
            ((CASE WHEN m.meanBrightness < :darkThreshold
                AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'DARK')
                THEN 1 ELSE 0 END)
            | (CASE WHEN m.laplacianVariance < :blurryThreshold
                AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'BLURRY')
                THEN 2 ELSE 0 END)
            | (CASE WHEN m.width > 0 AND m.height > 0 AND MAX(m.width, m.height) < :tinyPx
                AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'TINY')
                THEN 4 ELSE 0 END)) AS mask
        FROM media_items m WHERE m.mediaType = 'IMAGE' AND
    """ + CLEANER_SCOPE + """
        AND (m.meanBrightness < :darkThreshold
            OR m.laplacianVariance < :blurryThreshold
            OR (m.width > 0 AND m.height > 0 AND MAX(m.width, m.height) < :tinyPx))
        ORDER BY m.sizeBytes DESC, m.mediaId
    """)
    abstract suspend fun cleanerImageQualityMatches(darkThreshold: Double, blurryThreshold: Double,
        tinyPx: Int, albumId: String?): List<QualityMatch>

    @Query("""
        SELECT m.mediaId FROM media_items m WHERE m.mediaType = 'IMAGE' AND m.meanBrightness < :threshold AND
    """ + CLEANER_SCOPE + """
        AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'DARK')
        ORDER BY m.sizeBytes DESC, m.mediaId
    """)
    abstract suspend fun darkCandidateIds(threshold: Double, albumId: String?): List<String>

    @Query("""
        SELECT m.mediaId FROM media_items m WHERE m.mediaType = 'IMAGE' AND m.laplacianVariance < :threshold AND
    """ + CLEANER_SCOPE + """
        AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'BLURRY')
        ORDER BY m.sizeBytes DESC, m.mediaId
    """)
    abstract suspend fun blurryCandidateIds(threshold: Double, albumId: String?): List<String>

    @Query("""
        SELECT m.mediaId FROM media_items m WHERE m.mediaType = 'IMAGE'
        AND m.width > 0 AND m.height > 0 AND MAX(m.width, m.height) < :tinyPx AND
    """ + CLEANER_SCOPE + """
        AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'TINY')
        ORDER BY m.sizeBytes DESC, m.mediaId
    """)
    abstract suspend fun tinyCandidateIds(tinyPx: Int, albumId: String?): List<String>

    @Query("SELECT " + GRID_COLUMNS + """
        FROM media_items m WHERE m.mediaType = 'VIDEO' AND m.sizeBytes > 0 AND
    """ + CLEANER_SCOPE + """
        AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'LARGE_VIDEOS')
        ORDER BY m.sizeBytes DESC, m.mediaId LIMIT :limit
    """)
    abstract suspend fun largeVideoCandidates(albumId: String?, limit: Int): List<GridMediaItem>

    @Query("""
        SELECT m.mediaId
        FROM media_items m LEFT JOIN media_opens o ON o.mediaId = m.mediaId
        WHERE m.sizeBytes > :largeBytes AND
    """ + CLEANER_SCOPE + """
        AND (o.lastOpenedAtMs IS NULL OR o.lastOpenedAtMs <= :cutoffMs)
        AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'UNOPENED_LARGE')
        ORDER BY m.sizeBytes DESC, m.mediaId
    """)
    abstract suspend fun unopenedLargeIds(albumId: String?, cutoffMs: Long, largeBytes: Long): List<String>

    @Query("""
        SELECT m.mediaId, m.sourceApp
        FROM media_items m WHERE
    """ + SCREENSHOTS + " AND " + CLEANER_SCOPE + """
        AND COALESCE(CASE WHEN NOT m.isSuspiciousDate THEN m.takenAt END,
            m.addedAtMs, NULLIF(m.modifiedAtMs, 0)) < :cutoffMs
        AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = 'OLD_SCREENSHOTS')
        ORDER BY m.sizeBytes DESC, m.mediaId
    """)
    abstract suspend fun oldScreenshotCandidates(albumId: String?, cutoffMs: Long): List<OldScreenshotCandidate>

    fun observeCleanerBaseInvalidations(): Flow<Unit> =
        db.invalidationTracker.createFlow(*CLEANER_BASE_TABLES).conflate().map { }

    fun observeCleanerTimedInvalidations(): Flow<Unit> =
        db.invalidationTracker.createFlow(*CLEANER_TIMED_TABLES).conflate().map { }

    @Query("SELECT " + GRID_COLUMNS + """
        FROM media_items m WHERE m.mediaType = 'IMAGE' AND
    """ + CLEANER_SCOPE + """
        AND NOT EXISTS (SELECT 1 FROM cleaner_ignores i WHERE i.mediaId = m.mediaId AND i.category = :category)
        AND CASE :category
            WHEN 'DARK' THEN m.meanBrightness < :threshold
            WHEN 'BLURRY' THEN m.laplacianVariance < :threshold
            WHEN 'TINY' THEN m.width > 0 AND m.height > 0 AND MAX(m.width, m.height) < :threshold
            ELSE 0
        END
        ORDER BY m.sizeBytes DESC, m.mediaId
    """)
    abstract fun observeImageQualityCandidates(category: CleanerCategory, threshold: Double,
        albumId: String?): Flow<List<GridMediaItem>>

    @Query("SELECT " + GRID_COLUMNS + """, m.sourceApp, s.label AS sourceLabel
        FROM media_items m LEFT JOIN source_apps s ON s.sourceApp = m.sourceApp
        LEFT JOIN media_opens o ON o.mediaId = m.mediaId
        WHERE
    """ + CLEANER_SCOPE + " AND " + CLEANER_NOT_IGNORED + """
        AND CASE :category
            WHEN 'UNOPENED_LARGE' THEN m.sizeBytes > :largeBytes AND (o.lastOpenedAtMs IS NULL OR o.lastOpenedAtMs <= :cutoffMs)
            WHEN 'OLD_SCREENSHOTS' THEN
    """ + SCREENSHOTS + """ AND COALESCE(CASE WHEN NOT m.isSuspiciousDate THEN m.takenAt END,
                m.addedAtMs, NULLIF(m.modifiedAtMs, 0)) < :cutoffMs
            WHEN 'LARGE_VIDEOS' THEN m.mediaType = 'VIDEO' AND m.sizeBytes > 0
            ELSE 0
        END
        ORDER BY m.sizeBytes DESC, m.mediaId LIMIT :limit
    """)
    abstract fun observeCleanerCandidates(category: CleanerCategory, albumId: String?, cutoffMs: Long = 0,
        largeBytes: Long = 0, limit: Int = -1): Flow<List<CleanerCandidate>>

    @Query("SELECT * FROM index_sync WHERE volumeName = :volumeName")
    abstract suspend fun sync(volumeName: String): IndexSyncEntity?
    @Query("SELECT * FROM albums ORDER BY albumId")
    abstract fun observeAlbums(): Flow<List<AlbumEntity>>
    @Query("SELECT * FROM media_items WHERE albumId = :albumId ORDER BY mediaId")
    abstract fun observeAlbumItems(albumId: String): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE volumeName = :volume AND mediaStoreId = :id")
    abstract suspend fun storeItem(volume: String, id: Long): MediaItemEntity?
    @Query("SELECT * FROM albums WHERE volumeName = :volume AND path = :path")
    abstract suspend fun folder(volume: String, path: String): AlbumEntity?
    @Query("SELECT mediaStoreId FROM media_items WHERE volumeName = :volume AND mediaStoreId IS NOT NULL AND isPrivate = 0")
    abstract suspend fun storeIds(volume: String): List<Long>
    @Query("SELECT mediaStoreId FROM media_items WHERE volumeName = :volume AND mediaStoreId IS NOT NULL AND isPrivate = 0 AND isMissing = 1")
    abstract suspend fun missingStoreIds(volume: String): List<Long>
    @Query("SELECT mediaStoreId FROM media_items WHERE volumeName = :volume AND mediaStoreId IS NOT NULL AND isPrivate = 0 AND isMissing = 0")
    abstract suspend fun presentStoreIds(volume: String): List<Long>
    @Query("SELECT volumeName FROM index_sync")
    abstract suspend fun syncedVolumes(): List<String>
    @Query("UPDATE media_items SET isMissing = 0 WHERE volumeName = :volume AND mediaStoreId IN (:ids) AND isPrivate = 0 AND isMissing = 1 AND mediaId NOT IN (SELECT mediaId FROM trash)")
    abstract suspend fun markPresent(volume: String, ids: List<Long>)
    @Query("UPDATE media_items SET isMissing = 1 WHERE volumeName = :volume AND mediaStoreId IN (:ids) AND isPrivate = 0 AND isMissing = 0")
    abstract suspend fun markMissing(volume: String, ids: List<Long>)
    @Query("UPDATE media_items SET mediaStoreId = NULL, isMissing = 1 WHERE volumeName = :volume AND mediaStoreId IS NOT NULL AND isPrivate = 0")
    abstract suspend fun detachVolume(volume: String)
    @Query("DELETE FROM index_sync WHERE volumeName = :volume")
    abstract suspend fun clearSync(volume: String)
    @Query("SELECT COUNT(*) FROM media_items WHERE isMissing = 0 AND isPrivate = 0 AND mediaId NOT IN (SELECT mediaId FROM trash)")
    abstract suspend fun visibleCount(): Int
    @Query("SELECT * FROM media_items WHERE isMissing = 0 AND isPrivate = 0 AND mediaId NOT IN (SELECT mediaId FROM trash) ORDER BY takenAt DESC, mediaId")
    abstract fun observeVisibleItems(): Flow<List<MediaItemEntity>>
    suspend fun photosInitialPage(minImagePx: Int = 0, limit: Int = 120): List<GridMediaItem> = traceGridRead("PhotosInitial") {
        val dated = photosDatedPage(minImagePx, Long.MAX_VALUE, "", limit)
        if (dated.size >= limit) dated else dated + photosUndatedPage(minImagePx, "", limit - dated.size)
    }
    fun observePhotos(minImagePx: Int = 0): Flow<List<GridMediaItem>> = observeGridPages("Photos") {
        readGridPages({ time, id, limit -> photosDatedPage(minImagePx, time, id, limit) },
            { id, limit -> photosUndatedPage(minImagePx, id, limit) })
    }
    @Query(PHOTOS_GRID + DATED_PAGE)
    internal abstract suspend fun photosDatedPage(minImagePx: Int, afterTime: Long, afterId: String, limit: Int): List<GridMediaItem>
    @Query(PHOTOS_GRID + UNDATED_PAGE)
    internal abstract suspend fun photosUndatedPage(minImagePx: Int, afterId: String, limit: Int): List<GridMediaItem>

    @Query("SELECT " + STATS_COLUMNS + STATS_BREAKDOWN_COLUMNS + " FROM media_items m " +
        "LEFT JOIN albums album ON album.albumId = m.albumId LEFT JOIN source_apps s ON s.sourceApp = m.sourceApp WHERE " + STATS_VISIBILITY)
    abstract fun observeStatsMedia(includeHidden: Boolean): Flow<List<StatsGalleryMedia>>

    fun observeStatsInvalidations(): Flow<Unit> =
        db.invalidationTracker.createFlow(*STATS_TABLES).conflate().map { }

    @Query("SELECT albumId, name, path FROM albums")
    abstract suspend fun statsFolderMeta(): List<StatsFolderMeta>

    @Query("SELECT sourceApp, label FROM source_apps")
    abstract suspend fun statsSourceLabels(): List<StatsSourceMeta>

    @Query("SELECT " + STATS_COMPACT_BASE + ", (" + STATS_COMPACT_FLAGS + ") AS flags, " +
        "NULL AS systemVolume, NULL AS systemPath FROM media_items m LEFT JOIN albums album ON album.albumId = m.albumId " +
        "WHERE m.rowid > :afterRowId AND " + GRID_VISIBILITY + " ORDER BY m.rowid LIMIT :limit")
    internal abstract suspend fun statsVisiblePage(statsVersion: Int, afterRowId: Long, limit: Int): List<StatsCompactRow>

    @Query("SELECT " + STATS_COMPACT_BASE + ", (" + STATS_COMPACT_FLAGS + ") AS flags, " +
        "NULL AS systemVolume, NULL AS systemPath FROM media_items m LEFT JOIN albums album ON album.albumId = m.albumId " +
        "WHERE m.rowid > :afterRowId AND " + AVAILABLE_MEDIA + " AND NOT " + SYSTEM_HIDDEN +
        " ORDER BY m.rowid LIMIT :limit")
    internal abstract suspend fun statsIncludingHiddenPage(statsVersion: Int, afterRowId: Long, limit: Int): List<StatsCompactRow>

    @Query("SELECT " + STATS_COMPACT_BASE + ", (" + STATS_COMPACT_FLAGS +
        " | (CASE WHEN " + SYSTEM_HIDDEN + " THEN 256 ELSE 0 END)) AS flags, " +
        "CASE WHEN " + SYSTEM_HIDDEN + " THEN m.volumeName END AS systemVolume, " +
        "CASE WHEN " + SYSTEM_HIDDEN + " THEN m.path END AS systemPath " +
        "FROM media_items m LEFT JOIN albums album ON album.albumId = m.albumId " +
        "WHERE m.rowid > :afterRowId AND m.isPrivate = 0 AND m.mediaId NOT IN (SELECT mediaId FROM trash) " +
        "AND ((m.isMissing = 0 AND m.mediaStoreId IS NOT NULL) OR " + SYSTEM_HIDDEN + ") " +
        "ORDER BY m.rowid LIMIT :limit")
    internal abstract suspend fun statsIncludingSystemHiddenPage(statsVersion: Int, afterRowId: Long, limit: Int): List<StatsCompactRow>

    suspend fun forEachStatsCompactPage(includeHidden: Boolean, allFiles: Boolean, statsVersion: Int,
        consume: (List<StatsCompactRow>) -> Unit) {
        var afterRowId = Long.MIN_VALUE
        while (true) {
            val page = when {
                !includeHidden -> statsVisiblePage(statsVersion, afterRowId, STATS_PAGE_SIZE)
                !allFiles -> statsIncludingHiddenPage(statsVersion, afterRowId, STATS_PAGE_SIZE)
                else -> statsIncludingSystemHiddenPage(statsVersion, afterRowId, STATS_PAGE_SIZE)
            }
            if (page.isEmpty()) break
            consume(page)
            if (page.size < STATS_PAGE_SIZE) break
            afterRowId = page.last().rowId
        }
    }

    @Query("SELECT " + STATS_COLUMNS + " FROM media_items m WHERE m.mediaId IN (:ids) AND " + STATS_VISIBILITY)
    abstract suspend fun statsMediaByIds(ids: List<String>, includeHidden: Boolean): List<StatsMedia>

    @Query("SELECT " + STATS_COLUMNS + " FROM media_items m WHERE m.albumId = :albumId AND " + STATS_VISIBILITY)
    abstract fun observeStatsAlbum(albumId: String, includeHidden: Boolean = true): Flow<List<StatsMedia>>

    @Query("SELECT " + STATS_COLUMNS + " FROM media_items m WHERE m.mediaId = :mediaId AND " + STATS_VISIBILITY)
    abstract fun observeStatsItem(mediaId: String, includeHidden: Boolean): Flow<StatsMedia?>
    @Query("SELECT " + GRID_COLUMNS + """,
        q.fileId, q.state, (q.privateApproved OR m.isPrivate) AS isPrivate, m.isMissing,
        t.mediaId IS NOT NULL AS inTrash, r.via, r.contentHash AS receiptHash, r.ciemniaId AS receiptCiemniaId
        FROM transfer_queue q JOIN batches b ON b.batchId = q.batchId
        JOIN media_items m ON m.mediaId = q.mediaId
        LEFT JOIN trash t ON t.mediaId = m.mediaId
        LEFT JOIN receipts r ON r.ciemniaId = b.ciemniaId AND r.fileId = q.fileId
        WHERE q.batchId = :batchId AND q.removedFromQueue = 0 AND
            (:errorCode IS NULL OR ((b.state != 'PAUSED' OR q.state = 'FAILED') AND (""" + HUB_FILE_ERROR + """) = :errorCode))
        ORDER BY q.position LIMIT :limit
    """)
    internal abstract fun observeHubEntries(batchId: String, limit: Int, errorCode: String?): Flow<List<HubTransferEntry>>
    suspend fun albumInitialPage(albumId: String, showHidden: Boolean = false, limit: Int = 120): List<GridMediaItem> =
        traceGridRead("AlbumInitial") {
            val dated = albumDatedPage(albumId, showHidden, Long.MAX_VALUE, "", limit)
            if (dated.size >= limit) dated else dated + albumUndatedPage(albumId, showHidden, "", limit - dated.size)
        }
    fun observeAlbumGrid(albumId: String, showHidden: Boolean = false): Flow<List<GridMediaItem>> = observeGridPages("Album") {
        readGridPages({ time, id, limit -> albumDatedPage(albumId, showHidden, time, id, limit) },
            { id, limit -> albumUndatedPage(albumId, showHidden, id, limit) })
    }
    @Query(ALBUM_GRID + DATED_PAGE)
    internal abstract suspend fun albumDatedPage(albumId: String, showHidden: Boolean, afterTime: Long, afterId: String,
        limit: Int): List<GridMediaItem>
    @Query(ALBUM_GRID + UNDATED_PAGE)
    internal abstract suspend fun albumUndatedPage(albumId: String, showHidden: Boolean, afterId: String,
        limit: Int): List<GridMediaItem>
    @Query("SELECT a.* FROM albums a WHERE a.albumId = :albumId AND (:includeMissing OR a.missingSinceMs IS NULL) AND " +
        "(:showHidden OR " + FOLDER_HIDE_SCOPE + " IS NULL)")
    abstract fun observeAlbum(albumId: String, showHidden: Boolean = false, includeMissing: Boolean = false): Flow<AlbumEntity?>
    @Query("UPDATE albums SET sortField = :field, sortDirection = :direction WHERE albumId = :albumId")
    abstract suspend fun setAlbumSort(albumId: String, field: SortField, direction: SortDirection): Int
    @Query("UPDATE albums SET coverMediaId = :mediaId WHERE missingSinceMs IS NULL AND " +
        "(:expectedAlbumId IS NULL OR albumId = :expectedAlbumId) AND albumId = " +
        "(SELECT m.albumId FROM media_items m WHERE m.mediaId = :mediaId AND " + GRID_VISIBILITY + ")")
    abstract suspend fun setAlbumCover(mediaId: String, expectedAlbumId: String? = null): Int
    suspend fun collectionInitialPage(collection: Collection, sourceApp: String?, filterSource: Boolean,
        limit: Int = 120): List<GridMediaItem> = traceGridRead("CollectionInitial") {
        val dated = collectionDatedPage(collection, sourceApp, filterSource, Long.MAX_VALUE, "", limit)
        if (dated.size >= limit) dated
        else dated + collectionUndatedPage(collection, sourceApp, filterSource, "", limit - dated.size)
    }
    fun observeCollectionGrid(collection: Collection, sourceApp: String?, filterSource: Boolean): Flow<List<GridMediaItem>> =
        observeGridPages("Collection") {
            readGridPages({ time, id, limit -> collectionDatedPage(collection, sourceApp, filterSource, time, id, limit) },
                { id, limit -> collectionUndatedPage(collection, sourceApp, filterSource, id, limit) })
        }
    internal suspend fun collectionDatedPage(collection: Collection, sourceApp: String?, filterSource: Boolean,
        afterTime: Long, afterId: String, limit: Int): List<GridMediaItem> = when (collection) {
        Collection.FAVORITES -> favoritesDatedPage(sourceApp, filterSource, afterTime, afterId, limit)
        Collection.VIDEOS -> videosDatedPage(sourceApp, filterSource, afterTime, afterId, limit)
        Collection.SCREENSHOTS -> screenshotsDatedPage(sourceApp, filterSource, afterTime, afterId, limit)
        else -> emptyList()
    }
    internal suspend fun collectionUndatedPage(collection: Collection, sourceApp: String?, filterSource: Boolean,
        afterId: String, limit: Int): List<GridMediaItem> = when (collection) {
        Collection.FAVORITES -> favoritesUndatedPage(sourceApp, filterSource, afterId, limit)
        Collection.VIDEOS -> videosUndatedPage(sourceApp, filterSource, afterId, limit)
        Collection.SCREENSHOTS -> screenshotsUndatedPage(sourceApp, filterSource, afterId, limit)
        else -> emptyList()
    }
    @Query(FAVORITES_GRID + DATED_PAGE)
    internal abstract suspend fun favoritesDatedPage(sourceApp: String?, filterSource: Boolean, afterTime: Long,
        afterId: String, limit: Int): List<GridMediaItem>
    @Query(FAVORITES_GRID + UNDATED_PAGE)
    internal abstract suspend fun favoritesUndatedPage(sourceApp: String?, filterSource: Boolean, afterId: String,
        limit: Int): List<GridMediaItem>
    @Query(VIDEOS_GRID + DATED_PAGE)
    internal abstract suspend fun videosDatedPage(sourceApp: String?, filterSource: Boolean, afterTime: Long,
        afterId: String, limit: Int): List<GridMediaItem>
    @Query(VIDEOS_GRID + UNDATED_PAGE)
    internal abstract suspend fun videosUndatedPage(sourceApp: String?, filterSource: Boolean, afterId: String,
        limit: Int): List<GridMediaItem>
    @Query(SCREENSHOTS_GRID + DATED_PAGE)
    internal abstract suspend fun screenshotsDatedPage(sourceApp: String?, filterSource: Boolean, afterTime: Long,
        afterId: String, limit: Int): List<GridMediaItem>
    @Query(SCREENSHOTS_GRID + UNDATED_PAGE)
    internal abstract suspend fun screenshotsUndatedPage(sourceApp: String?, filterSource: Boolean, afterId: String,
        limit: Int): List<GridMediaItem>
    @Query("SELECT " + GRID_COLUMNS + " FROM media_items m WHERE m.isPrivate = 1 AND m.isMissing = 0 " +
        "AND m.mediaId NOT IN (SELECT mediaId FROM trash)" + GRID_ORDER)
    abstract fun observePrivateGrid(): Flow<List<GridMediaItem>>
    fun observeCollectionCover(collection: Collection, dayStart: Long = Long.MAX_VALUE): Flow<CollectionCover?> = when (collection) {
        Collection.FAVORITES -> observeFavoritesCover(dayStart)
        Collection.VIDEOS -> observeVideosCover(dayStart)
        Collection.SCREENSHOTS -> observeScreenshotsCover(dayStart)
        else -> flowOf(null)
    }
    @Query("""
        WITH matched AS (
          SELECT m.mediaId, m.takenAt, m.addedAtMs
          FROM favorites f JOIN media_items m ON m.mediaId = f.mediaId WHERE """ + GRID_VISIBILITY + """
        )
        SELECT """ + GRID_MEDIA_COLUMNS + ", 1 AS isFavorite, " + IS_ON_PC + """ AS isOnPc,
          agg.itemCount, agg.addedToday
        FROM (SELECT COUNT(*) AS itemCount,
          SUM(CASE WHEN addedAtMs >= :dayStart THEN 1 ELSE 0 END) AS addedToday FROM matched) agg
        JOIN media_items m ON m.mediaId = (SELECT mediaId FROM matched ORDER BY takenAt DESC, mediaId LIMIT 1)
    """)
    internal abstract fun observeFavoritesCover(dayStart: Long): Flow<CollectionCover?>
    @Query("""
        WITH matched AS (
          SELECT m.mediaId, m.takenAt, m.addedAtMs
          FROM media_items m WHERE m.mediaType = 'VIDEO' AND """ + GRID_VISIBILITY + """
        )
        SELECT """ + GRID_COLUMNS + """, agg.itemCount, agg.addedToday
        FROM (SELECT COUNT(*) AS itemCount,
          SUM(CASE WHEN addedAtMs >= :dayStart THEN 1 ELSE 0 END) AS addedToday FROM matched) agg
        JOIN media_items m ON m.mediaId = (SELECT mediaId FROM matched ORDER BY takenAt DESC, mediaId LIMIT 1)
    """)
    internal abstract fun observeVideosCover(dayStart: Long): Flow<CollectionCover?>
    @Query("""
        WITH matched AS (
          SELECT m.mediaId, m.takenAt, m.addedAtMs
          FROM media_items m WHERE """ + SCREENSHOTS + " AND " + GRID_VISIBILITY + """
        )
        SELECT """ + GRID_COLUMNS + """, agg.itemCount, agg.addedToday
        FROM (SELECT COUNT(*) AS itemCount,
          SUM(CASE WHEN addedAtMs >= :dayStart THEN 1 ELSE 0 END) AS addedToday FROM matched) agg
        JOIN media_items m ON m.mediaId = (SELECT mediaId FROM matched ORDER BY takenAt DESC, mediaId LIMIT 1)
    """)
    internal abstract fun observeScreenshotsCover(dayStart: Long): Flow<CollectionCover?>
    @Query("SELECT DISTINCT m.sourceApp AS packageName, COALESCE(s.label, m.sourceApp) AS label, s.icon" +
        " FROM media_items m LEFT JOIN source_apps s ON s.sourceApp = m.sourceApp WHERE " +
        GRID_VISIBILITY + " AND " + SCREENSHOTS + " AND m.sourceApp IS NOT NULL")
    abstract fun observeScreenshotSources(): Flow<List<ScreenshotSource>>
    @Query("""
        WITH album_visibility AS (
          SELECT a.*, """ + FOLDER_HIDE_SCOPE + """ AS folderScope,
            """ + DIRECT_HIDE_SCOPE + """ AS directScope FROM albums a
        ), hidden_owners AS (
          SELECT h.sourceApp FROM hide_rules h WHERE h.type = 'BY_APP' AND h.sourceApp IS NOT NULL
        ), item_stats AS (
          SELECT m.albumId,
            CASE WHEN m.ownerPackageName IS NOT NULL
              AND m.ownerPackageName IN (SELECT sourceApp FROM hidden_owners) THEN 1 ELSE 0 END AS ownerHidden,
            COUNT(*) AS itemCount,
            SUM(""" + IS_ON_PC + """) AS onPcCount,
            SUM(CASE WHEN a.archiveToCiemnia AND EXISTS (SELECT 1 FROM archive_arrivals p
              WHERE p.mediaId = m.mediaId AND p.albumId = m.albumId) AND NOT """ + IS_ON_PC + """
              THEN 1 ELSE 0 END) AS reminderCount,
            MAX(m.takenAt) AS latest,
            SUM(CASE WHEN COALESCE(m.albumAddedAtMs, m.addedAtMs) >= :dayStart THEN 1 ELSE 0 END) AS addedToday,
            MAX(CASE WHEN m.mediaId = a.coverMediaId THEN m.mediaId END) AS explicitCoverId
          FROM media_items m JOIN album_visibility a ON a.albumId = m.albumId
          WHERE (a.missingSinceMs IS NULL AND """ + AVAILABLE_MEDIA + """)
            OR (:showHidden AND a.folderScope = 'SYSTEM' AND m.isPrivate = 0
              AND m.mediaId NOT IN (SELECT mediaId FROM trash))
          GROUP BY m.albumId, ownerHidden
        ), chosen AS (
          SELECT s.* FROM item_stats s
          WHERE s.ownerHidden = (SELECT MIN(s2.ownerHidden) FROM item_stats s2 WHERE s2.albumId = s.albumId)
        ), resolved AS (
          SELECT a.*, c.ownerHidden, c.itemCount, c.onPcCount, c.reminderCount, c.addedToday, c.latest,
            COALESCE(c.explicitCoverId, CASE WHEN c.itemCount IS NOT NULL THEN (
              SELECT m.mediaId FROM media_items m
              WHERE m.albumId = a.albumId
                AND ((a.missingSinceMs IS NULL AND """ + AVAILABLE_MEDIA + """)
                  OR (:showHidden AND a.folderScope = 'SYSTEM' AND m.isPrivate = 0
                    AND m.mediaId NOT IN (SELECT mediaId FROM trash)))
                AND (CASE WHEN m.ownerPackageName IS NOT NULL
                  AND m.ownerPackageName IN (SELECT sourceApp FROM hidden_owners) THEN 1 ELSE 0 END) = c.ownerHidden
              ORDER BY m.takenAt DESC, m.mediaId LIMIT 1
            ) END) AS resolvedCoverId
          FROM album_visibility a LEFT JOIN chosen c ON c.albumId = a.albumId
          WHERE (:showHidden OR (a.folderScope IS NULL AND COALESCE(c.ownerHidden, 0) = 0))
            AND (c.itemCount IS NOT NULL OR (a.isDraft = 1 AND a.missingSinceMs IS NULL)
              OR (:showHidden AND a.directScope IS NOT NULL))
        )
        SELECT r.albumId, r.name AS albumName, r.path AS albumPath, r.folderClass, r.archiveToCiemnia,
          r.newItemsPolicy, COALESCE(r.itemCount, 0) AS itemCount, COALESCE(r.onPcCount, 0) AS onPcCount,
          COALESCE(r.reminderCount, 0) AS reminderCount, COALESCE(r.addedToday, 0) AS addedToday,
          r.latest, COALESCE(r.folderScope, CASE WHEN r.ownerHidden THEN 'APP' END) AS hiddenScope,
          r.directScope AS restorableScope, """ + GRID_MEDIA_COLUMNS + """,
          CASE WHEN m.mediaId IS NOT NULL THEN """ + IS_FAVORITE + """ END AS isFavorite,
          CASE WHEN m.mediaId IS NOT NULL THEN """ + IS_ON_PC + """ END AS isOnPc
        FROM resolved r LEFT JOIN media_items m ON m.mediaId = r.resolvedCoverId
        """)
    abstract fun observeAlbumCards(showHidden: Boolean = false, dayStart: Long = Long.MAX_VALUE): Flow<List<AlbumCard>>
    @Query("""
        SELECT a.albumId, a.name AS albumName, a.path AS albumPath, a.volumeName AS albumVolume,
          a.folderClass, """ + GRID_MEDIA_COLUMNS + """,
          CASE WHEN m.mediaId IS NOT NULL THEN """ + IS_FAVORITE + """ END AS isFavorite,
          CASE WHEN m.mediaId IS NOT NULL THEN """ + IS_ON_PC + """ END AS isOnPc
        FROM albums a LEFT JOIN media_items m ON m.mediaId = COALESCE(
          (SELECT m.mediaId FROM media_items m
           WHERE m.mediaId = a.coverMediaId AND m.albumId = a.albumId AND """ + AVAILABLE_MEDIA + " AND NOT " + APP_HIDDEN + """),
          (SELECT m.mediaId FROM media_items m
           WHERE m.albumId = a.albumId AND """ + AVAILABLE_MEDIA + " AND NOT " + APP_HIDDEN + """
           ORDER BY m.takenAt DESC, m.mediaId LIMIT 1)
        )
        WHERE a.missingSinceMs IS NULL AND (:showHidden OR (
          """ + FOLDER_HIDE_SCOPE + """ IS NULL AND (m.mediaId IS NOT NULL OR NOT EXISTS (
            SELECT 1 FROM media_items m WHERE m.albumId = a.albumId AND """ + AVAILABLE_MEDIA + """
          ))
        ))
        """)
    abstract fun observeAlbumTargets(showHidden: Boolean): Flow<List<AlbumTargetCard>>
    @Query("""
        SELECT h.ruleId, h.sourceApp AS ownerPackage, COALESCE(s.label, h.sourceApp) AS ownerLabel, s.icon AS ownerIcon,
          """ + GRID_MEDIA_COLUMNS + """,
          CASE WHEN m.mediaId IS NOT NULL THEN """ + IS_FAVORITE + """ END AS isFavorite,
          CASE WHEN m.mediaId IS NOT NULL THEN """ + IS_ON_PC + """ END AS isOnPc
        FROM hide_rules h LEFT JOIN source_apps s ON s.sourceApp = h.sourceApp
        LEFT JOIN media_items m ON m.mediaId = (
          SELECT m.mediaId FROM media_items m WHERE m.ownerPackageName = h.sourceApp AND """ + AVAILABLE_MEDIA + """
          ORDER BY m.takenAt DESC, m.mediaId LIMIT 1
        ) WHERE h.type = 'BY_APP' AND h.sourceApp IS NOT NULL ORDER BY ownerLabel, h.ruleId
        """)
    abstract fun observeHiddenOwners(): Flow<List<HiddenOwnerCard>>
    @Query("""
        SELECT a.albumId, a.volumeName, a.path, COUNT(*) AS fileCount, MAX(m.generationModified) AS latestGeneration,
          CASE WHEN COUNT(m.ownerPackageName) = COUNT(*) AND MIN(m.ownerPackageName) = MAX(m.ownerPackageName)
            THEN MIN(m.ownerPackageName) END AS ownerPackage
        FROM albums a JOIN media_items m ON m.albumId = a.albumId
        WHERE a.missingSinceMs IS NULL AND """ + GRID_VISIBILITY + """
        GROUP BY a.albumId ORDER BY a.albumId
        """)
    abstract suspend fun cacheFolderCandidates(): List<CacheFolderCandidate>
    @Query("""
        SELECT m.displayName, m.width, m.height, m.sizeBytes, m.mimeType, m.mediaStoreId
        FROM media_items m WHERE m.albumId = :albumId AND """ + GRID_VISIBILITY + """
        ORDER BY m.mediaStoreId LIMIT :limit
        """)
    abstract suspend fun cacheFolderSamples(albumId: String, limit: Int): List<CacheFolderMedia>
    @Query(GRID_ITEMS + " AND ((m.volumeName = :volume AND m.mediaStoreId = :id) OR m.albumId = (SELECT albumId FROM media_items WHERE volumeName = :volume AND mediaStoreId = :id))" + GRID_ORDER)
    abstract fun observeExternalAlbum(volume: String, id: Long): Flow<List<GridMediaItem>>
    @Query("SELECT a.sortField, a.sortDirection FROM albums a JOIN media_items m ON m.albumId = a.albumId WHERE m.volumeName = :volume AND m.mediaStoreId = :id LIMIT 1")
    abstract fun observeExternalAlbumSort(volume: String, id: Long): Flow<ExternalAlbumSort?>
    @Query("SELECT m.takenAt, m.takenAtHasTime, m.sourceApp, s.label AS sourceLabel, s.icon AS sourceIcon FROM media_items m LEFT JOIN source_apps s ON m.sourceApp = s.sourceApp WHERE m.mediaId = :mediaId AND m.isMissing = 0 AND (:includePrivate OR m.isPrivate = 0)")
    abstract fun observeViewerMetadata(mediaId: String, includePrivate: Boolean = false): Flow<ViewerMetadata?>
    @Query("SELECT m.*, s.label AS sourceLabel FROM media_items m LEFT JOIN source_apps s ON m.sourceApp = s.sourceApp WHERE m.mediaId = :mediaId AND m.isMissing = 0 AND (:includePrivate OR m.isPrivate = 0) AND m.mediaId NOT IN (SELECT mediaId FROM trash)")
    abstract fun observeViewerDetails(mediaId: String, includePrivate: Boolean = false): Flow<IndexedViewerDetails?>
    @Query("SELECT COUNT(*) FROM media_items WHERE isMissing = 0 AND isPrivate = 0 AND mediaId NOT IN (SELECT mediaId FROM trash)")
    abstract fun observeVisibleCount(): Flow<Int>
    @Query("SELECT a.albumId, COUNT(m.mediaId) AS itemCount, COALESCE(MAX(CASE WHEN m.mediaId = a.coverMediaId THEN m.mediaId END), (SELECT c.mediaId FROM media_items c WHERE c.albumId = a.albumId AND c.isMissing = 0 AND c.isPrivate = 0 AND c.mediaId NOT IN (SELECT mediaId FROM trash) ORDER BY c.takenAt DESC, c.mediaId LIMIT 1)) AS coverMediaId FROM albums a LEFT JOIN media_items m ON m.albumId = a.albumId AND m.isMissing = 0 AND m.isPrivate = 0 AND m.mediaId NOT IN (SELECT mediaId FROM trash) GROUP BY a.albumId")
    abstract fun observeAlbumSummaries(): Flow<List<AlbumSummary>>

    @Query("SELECT * FROM albums WHERE volumeName = :volume")
    abstract suspend fun albumsOnVolume(volume: String): List<AlbumEntity>
    @Query("SELECT ownerPackageName, COUNT(*) AS itemCount FROM media_items WHERE albumId = :albumId AND isMissing = 0 AND isPrivate = 0 AND mediaId NOT IN (SELECT mediaId FROM trash) GROUP BY ownerPackageName")
    abstract suspend fun folderOwners(albumId: String): List<FolderOwnerCount>
    @Query("SELECT m.albumId, m.ownerPackageName, COUNT(*) AS itemCount FROM media_items m JOIN albums a ON a.albumId = m.albumId WHERE a.volumeName = :volume AND m.isMissing = 0 AND m.isPrivate = 0 AND m.mediaId NOT IN (SELECT mediaId FROM trash) GROUP BY m.albumId, m.ownerPackageName")
    internal abstract suspend fun volumeFolderOwners(volume: String): List<VolumeFolderOwnerCount>
    @Query("SELECT albumId FROM hide_rules WHERE albumId IS NOT NULL")
    internal abstract suspend fun folderHideRuleAlbumIds(): List<String>
    @Query("UPDATE albums SET folderClass = :folderClass WHERE albumId = :albumId")
    abstract suspend fun setFolderClass(albumId: String, folderClass: pl.nightbosman.klisza.core.model.FolderClass)
    @Query("UPDATE albums SET hideScope = :scope WHERE albumId = :albumId")
    abstract suspend fun setFolderHideScope(albumId: String, scope: HideScope?)
    @Query("DELETE FROM hide_rules WHERE albumId = :albumId")
    abstract suspend fun clearFolderHideRules(albumId: String)
    @Query("SELECT a.*, (SELECT COUNT(*) FROM media_items m WHERE m.albumId = a.albumId AND m.isMissing = 0 AND m.isPrivate = 0 AND m.mediaId NOT IN (SELECT mediaId FROM trash)) AS itemCount, COALESCE((SELECT c.mediaId FROM media_items c WHERE c.albumId = a.albumId AND c.mediaId = a.coverMediaId AND c.isMissing = 0 AND c.isPrivate = 0 AND c.mediaId NOT IN (SELECT mediaId FROM trash) LIMIT 1), (SELECT c.mediaId FROM media_items c WHERE c.albumId = a.albumId AND c.isMissing = 0 AND c.isPrivate = 0 AND c.mediaId NOT IN (SELECT mediaId FROM trash) ORDER BY c.takenAt DESC, c.mediaId LIMIT 1)) AS visibleCoverId FROM albums a WHERE a.missingSinceMs IS NULL AND a.hideScope IS NULL AND a.albumId NOT IN (SELECT albumId FROM hide_rules WHERE albumId IS NOT NULL) ORDER BY a.name COLLATE NOCASE, a.albumId")
    @Transaction abstract fun observeClaimFolders(): Flow<List<ClaimFolder>>

    // Read transactions wait for the one primary connection; one-window pages go to the reader connections.
    private fun observeGridPages(label: String, read: suspend () -> List<GridMediaItem>): Flow<List<GridMediaItem>> =
        db.invalidationTracker.createFlow(*GRID_TABLES).conflate().map { traceGridRead(label, read) }
}

data class ContentHashCandidate(val mediaId: String, val sizeBytes: Long)

data class ExactDuplicate(@Embedded val item: GridMediaItem, val contentHash: String)
data class SimilarCandidate(@Embedded val item: GridMediaItem, val perceptualHash: Long)
data class SimilarHashCandidate(val mediaId: String, val perceptualHash: Long)
data class QualityMatch(val mediaId: String, val mask: Int)
data class OldScreenshotCandidate(val mediaId: String, val sourceApp: String?)
data class CleanerCandidate(@Embedded val item: GridMediaItem, val sourceApp: String?, val sourceLabel: String?)
data class StatsFolderMeta(val albumId: String, val name: String, val path: String)
data class StatsSourceMeta(val sourceApp: String, val label: String?)
data class StatsCompactRow(
    val rowId: Long,
    val mediaId: String,
    val flags: Int,
    val sizeBytes: Long,
    val takenAt: Long?,
    val durationMs: Long?,
    val width: Int,
    val height: Int,
    val detectedFormat: String?,
    val cameraModel: String?,
    val videoFrameRate: Int?,
    val albumId: String?,
    val sourceApp: String?,
    val lastArchiveAt: Long?,
    val systemVolume: String?,
    val systemPath: String?,
) {
    val isVideo get() = (flags and 1) != 0
    val isSuspiciousDate get() = (flags and 2) != 0
    val takenAtHasTime get() = (flags and 4) != 0
    val canAnalyze get() = (flags and 8) != 0
    val analysisPending get() = (flags and 16) != 0
    val screenshot get() = (flags and 32) != 0
    val archived get() = (flags and 64) != 0
    val archivedOnPc get() = (flags and 128) != 0
    val systemHidden get() = (flags and 256) != 0
    val rotationSwapped get() = (flags and 512) != 0
}

data class AlbumSummary(val albumId: String, val itemCount: Int, val coverMediaId: String?)

data class StatsMedia(@Embedded val item: GridMediaItem, val albumId: String?,
    val rotationDegrees: Int, val isSuspiciousDate: Boolean, val systemHidden: Boolean = false, val hidden: Boolean = false)

data class StatsGalleryMedia(
    @Embedded val record: StatsMedia,
    val takenAtHasTime: Boolean,
    val cameraModel: String?,
    val videoFrameRate: Int?,
    val enrichmentVersion: Int,
    val isMissing: Boolean,
    val folderName: String?,
    val folderPath: String?,
    val sourceApp: String?,
    val sourceLabel: String?,
    val screenshot: Boolean,
    val archived: Boolean = false,
    val lastArchiveAt: Long? = null,
)

data class AlbumCard(val albumId: String, val albumName: String, val albumPath: String,
    val folderClass: pl.nightbosman.klisza.core.model.FolderClass, val archiveToCiemnia: Boolean,
    val newItemsPolicy: pl.nightbosman.klisza.core.model.NewItemsPolicy, val itemCount: Int,
    val onPcCount: Int, val latest: Long?, @Embedded val cover: GridMediaItem?,
    val hiddenScope: HideScope? = null, val restorableScope: HideScope? = null, val reminderCount: Int = 0,
    val addedToday: Int = 0)

data class ArchiveMissing(val count: Int, val bytes: Long)

data class HiddenOwnerCard(val ruleId: String, val ownerPackage: String, val ownerLabel: String,
    val ownerIcon: ByteArray?, @Embedded val cover: GridMediaItem?) {
    override fun equals(other: Any?): Boolean = other is HiddenOwnerCard && ruleId == other.ruleId &&
        ownerPackage == other.ownerPackage && ownerLabel == other.ownerLabel &&
        ownerIcon.contentEquals(other.ownerIcon) && cover == other.cover
    override fun hashCode(): Int {
        var hash = ruleId.hashCode()
        hash = 31 * hash + ownerPackage.hashCode()
        hash = 31 * hash + ownerLabel.hashCode()
        hash = 31 * hash + ownerIcon.contentHashCode()
        hash = 31 * hash + (cover?.hashCode() ?: 0)
        return hash
    }
}

data class CacheFolderCandidate(val albumId: String, val volumeName: String, val path: String,
    val fileCount: Int, val latestGeneration: Long, val ownerPackage: String?) {
    val dismissalKey get() = "$volumeName/$path"
}

data class CacheFolderMedia(val displayName: String, val width: Int, val height: Int, val sizeBytes: Long,
    val mimeType: String, val mediaStoreId: Long?)

data class CollectionCover(@Embedded val cover: GridMediaItem, val itemCount: Int, val addedToday: Int = 0)

data class AlbumTargetCard(val albumId: String, val albumName: String, val albumPath: String, val albumVolume: String,
    val folderClass: FolderClass, @Embedded val cover: GridMediaItem?)

data class ScreenshotSource(val packageName: String, val label: String, val icon: ByteArray?) {
    override fun equals(other: Any?): Boolean = other is ScreenshotSource && packageName == other.packageName &&
        label == other.label && icon.contentEquals(other.icon)
    override fun hashCode(): Int {
        var hash = packageName.hashCode()
        hash = 31 * hash + label.hashCode()
        hash = 31 * hash + icon.contentHashCode()
        return hash
    }
}

data class ViewerMetadata(val takenAt: Long?, val takenAtHasTime: Boolean, val sourceApp: String?,
    val sourceLabel: String?, val sourceIcon: ByteArray?) {
    override fun equals(other: Any?): Boolean = other is ViewerMetadata && takenAt == other.takenAt &&
        takenAtHasTime == other.takenAtHasTime && sourceApp == other.sourceApp &&
        sourceLabel == other.sourceLabel && sourceIcon.contentEquals(other.sourceIcon)
    override fun hashCode(): Int {
        var hash = takenAt?.hashCode() ?: 0
        hash = 31 * hash + takenAtHasTime.hashCode()
        hash = 31 * hash + (sourceApp?.hashCode() ?: 0)
        hash = 31 * hash + (sourceLabel?.hashCode() ?: 0)
        hash = 31 * hash + sourceIcon.contentHashCode()
        return hash
    }
}

data class ExternalAlbumSort(val sortField: SortField?, val sortDirection: SortDirection?)
data class IndexedViewerDetails(@androidx.room.Embedded val item: MediaItemEntity, val sourceLabel: String?)

data class PendingEnrichment(val mediaId: String, val sortTime: Long)
data class FolderOwnerCount(val ownerPackageName: String?, val itemCount: Int)
internal data class VolumeFolderOwnerCount(val albumId: String, val ownerPackageName: String?, val itemCount: Int)
data class ClaimFolder(@androidx.room.Embedded val album: AlbumEntity, val itemCount: Int,
    val visibleCoverId: String?,
    @androidx.room.Relation(parentColumn = "visibleCoverId", entityColumn = "mediaId")
    val cover: MediaItemEntity? = null)
