package pl.nightbosman.klisza.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.Instant
import java.time.ZoneId
import pl.nightbosman.klisza.core.model.DatePolicy
import pl.nightbosman.klisza.core.model.FileNameParser
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.core.model.FolderPolicy

@Database(
    entities = [AlbumEntity::class, MediaItemEntity::class, IndexSyncEntity::class, FavoriteEntity::class,
        HideRuleEntity::class, TrashEntity::class, BatchEntity::class, TransferQueueEntity::class,
        ReceiptEntity::class, MediaOpenEntity::class, CleanerIgnoreEntity::class, WatermarkPresetEntity::class,
        SourceAppEntity::class, EventLogEntity::class, VideoPositionEntity::class, ArchiveArrival::class],
    version = 18,
    exportSchema = true,
)
abstract class MediaIndex : RoomDatabase() {
    abstract fun media(): MediaDao
    abstract fun metadata(): MetadataDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN ownerPackageName TEXT")
                // Previously indexed rows need the newly projected owner once.
                db.execSQL("UPDATE index_sync SET generation = -1")
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN takenAtHasTime INTEGER NOT NULL DEFAULT 1")
                val policy = DatePolicy(Instant.now(), ZoneId.systemDefault())
                db.query("SELECT mediaId, displayName, exifTakenAtMs, mediaStoreTakenAtMs, modifiedAtMs FROM media_items").use { rows ->
                    while (rows.moveToNext()) {
                        val name = FileNameParser.parse(rows.getString(1))
                        val date = policy.resolve(if (rows.isNull(2)) null else rows.getLong(2),
                            if (rows.isNull(3)) null else rows.getLong(3), name, rows.getLong(4))
                        db.execSQL("UPDATE media_items SET fileNameTakenAtMs = ?, takenAt = ?, takenAtHasTime = ?, isSuspiciousDate = ? WHERE mediaId = ?",
                            arrayOf(policy.fileNameTakenAtMs(name), date.takenAt, if (date.hasTime) 1 else 0,
                                if (date.isSuspiciousDate) 1 else 0, rows.getString(0)))
                    }
                }
            }
        }
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf("isAnimated", "isMotionPhoto", "isHdr").forEach {
                    db.execSQL("ALTER TABLE media_items ADD COLUMN $it INTEGER NOT NULL DEFAULT 0")
                }
            }
        }
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE video_positions (mediaId TEXT NOT NULL PRIMARY KEY,
                    generationModified INTEGER NOT NULL, modifiedAtMs INTEGER NOT NULL, sizeBytes INTEGER NOT NULL,
                    positionMs INTEGER NOT NULL, FOREIGN KEY(mediaId) REFERENCES media_items(mediaId) ON DELETE CASCADE)""")
            }
        }
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE albums ADD COLUMN isDraft INTEGER NOT NULL DEFAULT 0")
            }
        }
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN cameraModel TEXT")
                db.execSQL("ALTER TABLE media_items ADD COLUMN videoFrameRate INTEGER")
            }
        }
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN hasExif INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE media_items SET enrichmentVersion = 4 WHERE mediaType = 'VIDEO' AND enrichmentVersion = 3")
            }
        }
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN meanBrightness REAL")
                db.execSQL("ALTER TABLE media_items ADD COLUMN laplacianVariance REAL")
                db.execSQL("UPDATE media_items SET enrichmentVersion = 5 WHERE mediaType = 'VIDEO' AND enrichmentVersion = 4")
            }
        }
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE batches ADD COLUMN totalBytes INTEGER")
                db.execSQL("ALTER TABLE batches ADD COLUMN ciemniaId TEXT")
                db.execSQL("ALTER TABLE transfer_queue ADD COLUMN privateApproved INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transfer_queue ADD COLUMN declaration TEXT")
            }
        }
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE batches ADD COLUMN sendRequested INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE batches ADD COLUMN attemptCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE batches ADD COLUMN errorCode TEXT")
                db.execSQL("ALTER TABLE batches ADD COLUMN retryAtMs INTEGER")
                db.execSQL("UPDATE batches SET sendRequested = 1 WHERE state = 'SENDING' AND finishedAtMs IS NULL")
            }
        }
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transfer_queue ADD COLUMN sendNow INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transfer_queue ADD COLUMN removedFromQueue INTEGER NOT NULL DEFAULT 0")
            }
        }
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trash ADD COLUMN retentionStartedAtMs INTEGER")
            }
        }
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE batches ADD COLUMN automaticArchive INTEGER NOT NULL DEFAULT 0")
                db.execSQL("""CREATE TABLE archive_arrivals (mediaId TEXT NOT NULL PRIMARY KEY, albumId TEXT NOT NULL,
                    automatic INTEGER NOT NULL, FOREIGN KEY(mediaId) REFERENCES media_items(mediaId) ON DELETE CASCADE)""")
                db.execSQL("CREATE INDEX index_archive_arrivals_albumId ON archive_arrivals (albumId)")
            }
        }
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Shared storage ignores letter case, so such albums are one folder; the larger one keeps its settings.
                db.execSQL("""CREATE TEMP TABLE album_merge AS SELECT a.albumId AS loser, (
                    SELECT k.albumId FROM albums k WHERE k.volumeName = a.volumeName AND k.path = a.path COLLATE NOCASE
                    ORDER BY (SELECT COUNT(*) FROM media_items m WHERE m.albumId = k.albumId) DESC,
                      k.missingSinceMs IS NOT NULL, k.albumId LIMIT 1) AS keeper FROM albums a""")
                db.execSQL("DELETE FROM album_merge WHERE loser = keeper")
                val merged = "SELECT %s FROM album_merge g JOIN albums l ON l.albumId = g.loser WHERE g.keeper = albums.albumId"
                db.execSQL("""UPDATE albums SET
                    folderClass = CASE WHEN folderClass = 'UNKNOWN' AND EXISTS (${merged.format("1")} AND l.folderClass = 'OWN')
                      THEN 'OWN' ELSE folderClass END,
                    coverMediaId = COALESCE(coverMediaId,
                      (${merged.format("l.coverMediaId")} AND l.coverMediaId IS NOT NULL ORDER BY l.albumId LIMIT 1)),
                    sortField = COALESCE(sortField,
                      (${merged.format("l.sortField")} AND l.sortField IS NOT NULL ORDER BY l.albumId LIMIT 1)),
                    sortDirection = CASE WHEN sortField IS NULL THEN
                      (${merged.format("l.sortDirection")} AND l.sortField IS NOT NULL ORDER BY l.albumId LIMIT 1)
                      ELSE sortDirection END,
                    missingSinceMs = CASE WHEN EXISTS (${merged.format("1")} AND l.missingSinceMs IS NULL)
                      THEN NULL ELSE missingSinceMs END,
                    isDraft = CASE WHEN EXISTS (${merged.format("1")} AND l.isDraft = 0) THEN 0 ELSE isDraft END
                    WHERE albumId IN (SELECT keeper FROM album_merge)""")
                val keeper = "(SELECT keeper FROM album_merge WHERE loser = %s)"
                db.execSQL("UPDATE media_items SET albumId = ${keeper.format("media_items.albumId")} " +
                    "WHERE albumId IN (SELECT loser FROM album_merge)")
                db.execSQL("UPDATE trash SET originalAlbumId = ${keeper.format("trash.originalAlbumId")} " +
                    "WHERE originalAlbumId IN (SELECT loser FROM album_merge)")
                db.execSQL("UPDATE archive_arrivals SET albumId = ${keeper.format("archive_arrivals.albumId")} " +
                    "WHERE albumId IN (SELECT loser FROM album_merge)")
                db.execSQL("DELETE FROM hide_rules WHERE albumId IN (SELECT loser FROM album_merge)")
                db.execSQL("DELETE FROM albums WHERE albumId IN (SELECT loser FROM album_merge)")
                db.execSQL("DROP TABLE album_merge")
                db.execSQL("""CREATE TABLE albums_new (`albumId` TEXT NOT NULL, `volumeName` TEXT NOT NULL,
                    `path` TEXT NOT NULL COLLATE NOCASE, `name` TEXT NOT NULL, `folderClass` TEXT NOT NULL, `coverMediaId` TEXT,
                    `sortField` TEXT, `sortDirection` TEXT, `hideScope` TEXT, `archiveToCiemnia` INTEGER NOT NULL,
                    `newItemsPolicy` TEXT NOT NULL, `missingSinceMs` INTEGER, `isDraft` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`albumId`))""")
                val columns = "albumId, volumeName, path, name, folderClass, coverMediaId, sortField, sortDirection, " +
                    "hideScope, archiveToCiemnia, newItemsPolicy, missingSinceMs, isDraft"
                db.execSQL("INSERT INTO albums_new ($columns) SELECT $columns FROM albums")
                db.execSQL("DROP TABLE albums")
                db.execSQL("ALTER TABLE albums_new RENAME TO albums")
                db.execSQL("CREATE UNIQUE INDEX `index_albums_volumeName_path` ON `albums` (`volumeName`, `path`)")
                val reclassified = mutableListOf<Pair<String, FolderClass>>()
                db.query("SELECT albumId, path, folderClass FROM albums WHERE folderClass IN ('UNKNOWN', 'OWN')").use { rows ->
                    while (rows.moveToNext()) {
                        val current = FolderClass.valueOf(rows.getString(2))
                        val updated = FolderPolicy.classify(rows.getString(1), current)
                        if (updated != current) reclassified += rows.getString(0) to updated
                    }
                }
                reclassified.forEach { (id, folderClass) ->
                    db.execSQL("UPDATE albums SET folderClass = ? WHERE albumId = ?", arrayOf(folderClass.name, id))
                }
            }
        }
        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN albumAddedAtMs INTEGER")
            }
        }
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_albums_volumeName_hideScope` ON `albums` (`volumeName`, `hideScope`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_albums_path` ON `albums` (`path`)")
                db.execSQL("DROP INDEX IF EXISTS `index_media_items_albumId`")
                db.execSQL("DROP INDEX IF EXISTS `index_media_items_takenAt`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_items_albumId_takenAt_mediaId` ON `media_items` (`albumId` ASC, `takenAt` DESC, `mediaId` ASC)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_items_takenAt_mediaId` ON `media_items` (`takenAt` DESC, `mediaId` ASC)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_items_enrichmentVersion` ON `media_items` (`enrichmentVersion`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_items_sizeBytes` ON `media_items` (`sizeBytes`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_items_mediaType_takenAt_mediaId` ON `media_items` (`mediaType` ASC, `takenAt` DESC, `mediaId` ASC)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_items_isPrivate` ON `media_items` (`isPrivate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_items_ownerPackageName` ON `media_items` (`ownerPackageName`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_batches_finishedAtMs_state` ON `batches` (`finishedAtMs`, `state`)")
                db.execSQL("DROP INDEX IF EXISTS `index_transfer_queue_batchId`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfer_queue_state` ON `transfer_queue` (`state`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_event_log_type_occurredAtMs` ON `event_log` (`type`, `occurredAtMs`)")
            }
        }
        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // A full resync dates app-saved files by their arrival on the phone (D-433).
                db.execSQL("UPDATE index_sync SET generation = -1")
            }
        }
        fun open(context: Context, name: String = "media-index.db"): MediaIndex =
            Room.databaseBuilder(context.applicationContext, MediaIndex::class.java, name)
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        // Keep temporary sort B-trees off flash and hold hot index pages in memory.
                        db.query("PRAGMA temp_store = MEMORY").use { it.moveToFirst() }
                        db.query("PRAGMA cache_size = -8000").use { it.moveToFirst() }
                    }
                })
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                    MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
                    MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16,
                    MIGRATION_16_17, MIGRATION_17_18).build()
    }
}
