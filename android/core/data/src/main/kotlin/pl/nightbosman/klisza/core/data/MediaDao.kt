package pl.nightbosman.klisza.core.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.SortDirection
import pl.nightbosman.klisza.core.model.SortField

private const val PENDING_ENRICHMENT = "FROM media_items WHERE enrichmentVersion < :version AND mediaStoreId IS NOT NULL AND isMissing = 0 AND isPrivate = 0 AND mediaId NOT IN (SELECT mediaId FROM trash)"
private const val IS_FAVORITE = "EXISTS(SELECT 1 FROM favorites f WHERE f.mediaId = m.mediaId)"
private const val IS_ON_PC = "EXISTS(SELECT 1 FROM receipts r WHERE r.mediaId = m.mediaId)"
private const val GRID_MEDIA_COLUMNS = "m.mediaId, m.volumeName, m.mediaStoreId, m.path, m.displayName, m.mediaType, m.sizeBytes, m.generationModified, m.modifiedAtMs, m.takenAt, m.durationMs, m.width, m.height, m.thumbHash, m.mimeType, m.detectedFormat, m.isAnimated, m.isMotionPhoto, m.isHdr"
private const val GRID_COLUMNS = GRID_MEDIA_COLUMNS + ", " + IS_FAVORITE + " AS isFavorite, " + IS_ON_PC + " AS isOnPc"
private const val AVAILABLE_MEDIA = "m.isMissing = 0 AND m.isPrivate = 0 AND m.mediaStoreId IS NOT NULL AND m.mediaId NOT IN (SELECT mediaId FROM trash)"
private const val GRID_VISIBILITY = AVAILABLE_MEDIA + " AND NOT EXISTS (SELECT 1 FROM albums hidden WHERE hidden.albumId = m.albumId AND hidden.hideScope IS NOT NULL) AND NOT EXISTS (SELECT 1 FROM hide_rules h WHERE h.albumId = m.albumId OR h.sourceApp = m.sourceApp)"
private const val GRID_FROM = " FROM media_items m WHERE " + GRID_VISIBILITY
private const val GRID_ITEMS = "SELECT " + GRID_COLUMNS + GRID_FROM
private const val GRID_ORDER = " ORDER BY m.takenAt DESC, m.mediaId"
private const val SCREENSHOTS = "m.albumId IN (SELECT albumId FROM albums WHERE path IN ('DCIM/Screenshots/', 'DCIM/ScreenRecorder/', 'Pictures/Screenshots/'))"
private const val COLLECTION_FILTER = " AND CASE :collection WHEN 'FAVORITES' THEN " + IS_FAVORITE +
    " WHEN 'VIDEOS' THEN m.mediaType = 'VIDEO' WHEN 'SCREENSHOTS' THEN " + SCREENSHOTS + " ELSE 0 END"

@Dao
abstract class MediaDao {
    @Insert protected abstract suspend fun insertAlbum(album: AlbumEntity)
    @Update protected abstract suspend fun updateAlbum(album: AlbumEntity): Int
    @Insert protected abstract suspend fun insertItem(item: MediaItemEntity)
    @Update protected abstract suspend fun updateItem(item: MediaItemEntity): Int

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
    @Query("SELECT * FROM media_items WHERE mediaId = :mediaId")
    abstract suspend fun item(mediaId: String): MediaItemEntity?
    @Query("UPDATE media_items SET albumId = :albumId, volumeName = :volume, mediaStoreId = :storeId, path = :path, displayName = :name, generationModified = :generation, isMissing = 0 WHERE mediaId = :mediaId AND isPrivate = 0")
    abstract suspend fun relocateItem(mediaId: String, albumId: String, volume: String, storeId: Long,
        path: String, name: String, generation: Long): Int
    @Query("""
        UPDATE media_items SET path = :target || substr(path, length(:source) + 1)
        WHERE volumeName = :volume AND isPrivate = 0 AND substr(path, 1, length(:source)) = :source
    """)
    abstract suspend fun relocateFolderItems(volume: String, source: String, target: String)
    @Query("SELECT mediaId, COALESCE(takenAt, modifiedAtMs) AS sortTime " + PENDING_ENRICHMENT + " AND (:afterTime IS NULL OR COALESCE(takenAt, modifiedAtMs) < :afterTime OR (COALESCE(takenAt, modifiedAtMs) = :afterTime AND mediaId > :afterId)) ORDER BY COALESCE(takenAt, modifiedAtMs) DESC, mediaId LIMIT 64")
    abstract suspend fun pendingEnrichmentPage(version: Int, afterTime: Long?, afterId: String): List<PendingEnrichment>
    @Query("SELECT mediaId " + PENDING_ENRICHMENT + " AND mediaId IN (:ids)")
    abstract suspend fun pendingVisibleEnrichment(version: Int, ids: List<String>): List<String>
    @Query("SELECT COUNT(*) " + PENDING_ENRICHMENT)
    abstract suspend fun pendingEnrichmentCount(version: Int): Int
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
    @Query("SELECT volumeName FROM index_sync")
    abstract suspend fun syncedVolumes(): List<String>
    @Query("UPDATE media_items SET isMissing = 0 WHERE volumeName = :volume AND mediaStoreId IN (:ids) AND isPrivate = 0 AND mediaId NOT IN (SELECT mediaId FROM trash)")
    abstract suspend fun markPresent(volume: String, ids: List<Long>)
    @Query("UPDATE media_items SET isMissing = 1 WHERE volumeName = :volume AND mediaStoreId IN (:ids) AND isPrivate = 0")
    abstract suspend fun markMissing(volume: String, ids: List<Long>)
    @Query("UPDATE media_items SET mediaStoreId = NULL, isMissing = 1 WHERE volumeName = :volume AND mediaStoreId IS NOT NULL AND isPrivate = 0")
    abstract suspend fun detachVolume(volume: String)
    @Query("DELETE FROM index_sync WHERE volumeName = :volume")
    abstract suspend fun clearSync(volume: String)
    @Query("SELECT COUNT(*) FROM media_items WHERE isMissing = 0 AND isPrivate = 0 AND mediaId NOT IN (SELECT mediaId FROM trash)")
    abstract suspend fun visibleCount(): Int
    @Query("SELECT * FROM media_items WHERE isMissing = 0 AND isPrivate = 0 AND mediaId NOT IN (SELECT mediaId FROM trash) ORDER BY takenAt DESC, mediaId")
    abstract fun observeVisibleItems(): Flow<List<MediaItemEntity>>
    // A cursor refill must see the same rows even when index sync changes visibility.
    @Transaction
    @Query(GRID_ITEMS + " AND (:minImagePx = 0 OR m.mediaType != 'IMAGE' OR m.width <= 0 OR m.height <= 0 OR MAX(m.width, m.height) >= :minImagePx)" + GRID_ORDER)
    abstract fun observePhotos(minImagePx: Int = 0): Flow<List<GridMediaItem>>
    @Transaction
    @Query(GRID_ITEMS + " AND m.albumId = :albumId" + GRID_ORDER)
    abstract fun observeAlbumGrid(albumId: String): Flow<List<GridMediaItem>>
    @Query("SELECT * FROM albums WHERE albumId = :albumId AND missingSinceMs IS NULL AND hideScope IS NULL AND NOT EXISTS (SELECT 1 FROM hide_rules h WHERE h.albumId = :albumId)")
    abstract fun observeAlbum(albumId: String): Flow<AlbumEntity?>
    @Query("UPDATE albums SET sortField = :field, sortDirection = :direction WHERE albumId = :albumId")
    abstract suspend fun setAlbumSort(albumId: String, field: SortField, direction: SortDirection): Int
    @Query("UPDATE albums SET coverMediaId = :mediaId WHERE missingSinceMs IS NULL AND " +
        "(:expectedAlbumId IS NULL OR albumId = :expectedAlbumId) AND albumId = " +
        "(SELECT m.albumId FROM media_items m WHERE m.mediaId = :mediaId AND " + GRID_VISIBILITY + ")")
    abstract suspend fun setAlbumCover(mediaId: String, expectedAlbumId: String? = null): Int
    @Transaction
    @Query(GRID_ITEMS + COLLECTION_FILTER + " AND (:filterSource = 0 OR m.sourceApp = :sourceApp)" + GRID_ORDER)
    abstract fun observeCollectionGrid(collection: Collection, sourceApp: String?, filterSource: Boolean): Flow<List<GridMediaItem>>
    @Transaction
    @Query("SELECT " + GRID_COLUMNS + ", COUNT(*) OVER () AS itemCount" + GRID_FROM + COLLECTION_FILTER + GRID_ORDER + " LIMIT 1")
    abstract fun observeCollectionCover(collection: Collection): Flow<CollectionCover?>
    @Query("SELECT DISTINCT m.sourceApp AS packageName, COALESCE(s.label, m.sourceApp) AS label, s.icon" +
        " FROM media_items m LEFT JOIN source_apps s ON s.sourceApp = m.sourceApp WHERE " +
        GRID_VISIBILITY + " AND " + SCREENSHOTS + " AND m.sourceApp IS NOT NULL")
    abstract fun observeScreenshotSources(): Flow<List<ScreenshotSource>>
    @Transaction
    @Query("""
        WITH ranked AS (
          SELECT m.mediaId, m.albumId,
            COUNT(*) OVER (PARTITION BY m.albumId) AS itemCount,
            SUM(""" + IS_ON_PC + """) OVER (PARTITION BY m.albumId) AS onPcCount,
            MAX(m.takenAt) OVER (PARTITION BY m.albumId) AS latest,
            ROW_NUMBER() OVER (PARTITION BY m.albumId ORDER BY
              CASE WHEN m.mediaId = a.coverMediaId THEN 0 ELSE 1 END, m.takenAt DESC, m.mediaId) AS coverPosition
          FROM media_items m JOIN albums a ON a.albumId = m.albumId
          WHERE a.missingSinceMs IS NULL AND """ + GRID_VISIBILITY + """
        )
        SELECT a.albumId, a.name AS albumName, a.path AS albumPath, a.folderClass, a.archiveToCiemnia,
          a.newItemsPolicy, COALESCE(ranked.itemCount, 0) AS itemCount, COALESCE(ranked.onPcCount, 0) AS onPcCount,
          ranked.latest, """ + GRID_MEDIA_COLUMNS + """,
          CASE WHEN m.mediaId IS NOT NULL THEN """ + IS_FAVORITE + """ END AS isFavorite,
          CASE WHEN m.mediaId IS NOT NULL THEN """ + IS_ON_PC + """ END AS isOnPc
        FROM albums a LEFT JOIN ranked ON ranked.albumId = a.albumId AND ranked.coverPosition = 1
        LEFT JOIN media_items m ON m.mediaId = ranked.mediaId
        WHERE m.mediaId IS NOT NULL OR (a.isDraft = 1 AND a.missingSinceMs IS NULL AND a.hideScope IS NULL
          AND NOT EXISTS (SELECT 1 FROM hide_rules h WHERE h.albumId = a.albumId))
        """)
    abstract fun observeAlbumCards(): Flow<List<AlbumCard>>
    @Transaction
    @Query("""
        SELECT a.albumId, a.name AS albumName, a.path AS albumPath, a.volumeName AS albumVolume,
          a.folderClass, """ + GRID_MEDIA_COLUMNS + """,
          CASE WHEN m.mediaId IS NOT NULL THEN """ + IS_FAVORITE + """ END AS isFavorite,
          CASE WHEN m.mediaId IS NOT NULL THEN """ + IS_ON_PC + """ END AS isOnPc
        FROM albums a LEFT JOIN media_items m ON m.mediaId = (
          SELECT m.mediaId FROM media_items m JOIN albums target ON target.albumId = m.albumId
          WHERE m.albumId = a.albumId AND """ + AVAILABLE_MEDIA + """
            AND NOT EXISTS (SELECT 1 FROM hide_rules h WHERE h.sourceApp = m.sourceApp)
          ORDER BY CASE WHEN m.mediaId = target.coverMediaId THEN 0 ELSE 1 END, m.takenAt DESC, m.mediaId
          LIMIT 1
        )
        WHERE a.missingSinceMs IS NULL AND (:showHidden OR (
          a.hideScope IS NULL AND NOT EXISTS (SELECT 1 FROM hide_rules h WHERE h.albumId = a.albumId)
        ))
        """)
    abstract fun observeAlbumTargets(showHidden: Boolean): Flow<List<AlbumTargetCard>>
    @Transaction
    @Query(GRID_ITEMS + " AND ((m.volumeName = :volume AND m.mediaStoreId = :id) OR m.albumId = (SELECT albumId FROM media_items WHERE volumeName = :volume AND mediaStoreId = :id))" + GRID_ORDER)
    abstract fun observeExternalAlbum(volume: String, id: Long): Flow<List<GridMediaItem>>
    @Query("SELECT m.takenAt, m.takenAtHasTime, m.sourceApp, s.label AS sourceLabel, s.icon AS sourceIcon FROM media_items m LEFT JOIN source_apps s ON m.sourceApp = s.sourceApp WHERE m.mediaId = :mediaId AND m.isMissing = 0 AND m.isPrivate = 0")
    abstract fun observeViewerMetadata(mediaId: String): Flow<ViewerMetadata?>
    @Query("SELECT m.*, s.label AS sourceLabel FROM media_items m LEFT JOIN source_apps s ON m.sourceApp = s.sourceApp WHERE m.mediaId = :mediaId AND m.isMissing = 0 AND m.isPrivate = 0 AND m.mediaId NOT IN (SELECT mediaId FROM trash)")
    abstract fun observeViewerDetails(mediaId: String): Flow<IndexedViewerDetails?>
    @Query("SELECT COUNT(*) FROM media_items WHERE isMissing = 0 AND isPrivate = 0 AND mediaId NOT IN (SELECT mediaId FROM trash)")
    abstract fun observeVisibleCount(): Flow<Int>
    @Query("SELECT a.albumId, COUNT(m.mediaId) AS itemCount, COALESCE(MAX(CASE WHEN m.mediaId = a.coverMediaId THEN m.mediaId END), (SELECT c.mediaId FROM media_items c WHERE c.albumId = a.albumId AND c.isMissing = 0 AND c.isPrivate = 0 AND c.mediaId NOT IN (SELECT mediaId FROM trash) ORDER BY c.takenAt DESC, c.mediaId LIMIT 1)) AS coverMediaId FROM albums a LEFT JOIN media_items m ON m.albumId = a.albumId AND m.isMissing = 0 AND m.isPrivate = 0 AND m.mediaId NOT IN (SELECT mediaId FROM trash) GROUP BY a.albumId")
    abstract fun observeAlbumSummaries(): Flow<List<AlbumSummary>>

    @Query("SELECT * FROM albums WHERE volumeName = :volume")
    abstract suspend fun albumsOnVolume(volume: String): List<AlbumEntity>
    @Query("SELECT ownerPackageName, COUNT(*) AS itemCount FROM media_items WHERE albumId = :albumId AND isMissing = 0 AND isPrivate = 0 AND mediaId NOT IN (SELECT mediaId FROM trash) GROUP BY ownerPackageName")
    abstract suspend fun folderOwners(albumId: String): List<FolderOwnerCount>
    @Query("UPDATE albums SET folderClass = :folderClass WHERE albumId = :albumId")
    abstract suspend fun setFolderClass(albumId: String, folderClass: pl.nightbosman.klisza.core.model.FolderClass)
    @Query("DELETE FROM hide_rules WHERE albumId = :albumId")
    abstract suspend fun clearFolderHideRules(albumId: String)
    @Query("SELECT a.*, (SELECT COUNT(*) FROM media_items m WHERE m.albumId = a.albumId AND m.isMissing = 0 AND m.isPrivate = 0 AND m.mediaId NOT IN (SELECT mediaId FROM trash)) AS itemCount, COALESCE((SELECT c.mediaId FROM media_items c WHERE c.albumId = a.albumId AND c.mediaId = a.coverMediaId AND c.isMissing = 0 AND c.isPrivate = 0 AND c.mediaId NOT IN (SELECT mediaId FROM trash) LIMIT 1), (SELECT c.mediaId FROM media_items c WHERE c.albumId = a.albumId AND c.isMissing = 0 AND c.isPrivate = 0 AND c.mediaId NOT IN (SELECT mediaId FROM trash) ORDER BY c.takenAt DESC, c.mediaId LIMIT 1)) AS visibleCoverId FROM albums a WHERE a.missingSinceMs IS NULL AND a.hideScope IS NULL AND a.albumId NOT IN (SELECT albumId FROM hide_rules WHERE albumId IS NOT NULL) ORDER BY a.name COLLATE NOCASE, a.albumId")
    @Transaction abstract fun observeClaimFolders(): Flow<List<ClaimFolder>>
}

data class AlbumSummary(val albumId: String, val itemCount: Int, val coverMediaId: String?)

data class AlbumCard(val albumId: String, val albumName: String, val albumPath: String,
    val folderClass: pl.nightbosman.klisza.core.model.FolderClass, val archiveToCiemnia: Boolean,
    val newItemsPolicy: pl.nightbosman.klisza.core.model.NewItemsPolicy, val itemCount: Int,
    val onPcCount: Int, val latest: Long?, @Embedded val cover: GridMediaItem?)

data class CollectionCover(@Embedded val cover: GridMediaItem, val itemCount: Int)

data class AlbumTargetCard(val albumId: String, val albumName: String, val albumPath: String, val albumVolume: String,
    val folderClass: FolderClass, @Embedded val cover: GridMediaItem?)

data class ScreenshotSource(val packageName: String, val label: String, val icon: ByteArray?)

data class ViewerMetadata(val takenAt: Long?, val takenAtHasTime: Boolean, val sourceApp: String?,
    val sourceLabel: String?, val sourceIcon: ByteArray?)

data class IndexedViewerDetails(@androidx.room.Embedded val item: MediaItemEntity, val sourceLabel: String?)

data class PendingEnrichment(val mediaId: String, val sortTime: Long)
data class FolderOwnerCount(val ownerPackageName: String?, val itemCount: Int)
data class ClaimFolder(@androidx.room.Embedded val album: AlbumEntity, val itemCount: Int,
    val visibleCoverId: String?,
    @androidx.room.Relation(parentColumn = "visibleCoverId", entityColumn = "mediaId")
    val cover: MediaItemEntity? = null)
