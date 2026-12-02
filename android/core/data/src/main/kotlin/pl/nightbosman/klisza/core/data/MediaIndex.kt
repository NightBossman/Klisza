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

@Database(
    entities = [AlbumEntity::class, MediaItemEntity::class, IndexSyncEntity::class, FavoriteEntity::class,
        HideRuleEntity::class, TrashEntity::class, BatchEntity::class, TransferQueueEntity::class,
        ReceiptEntity::class, MediaOpenEntity::class, CleanerIgnoreEntity::class, WatermarkPresetEntity::class,
        SourceAppEntity::class, EventLogEntity::class, VideoPositionEntity::class, ArchiveArrival::class],
    version = 14,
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
        fun open(context: Context, name: String = "media-index.db"): MediaIndex =
            Room.databaseBuilder(context.applicationContext, MediaIndex::class.java, name)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                    MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
                    MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14).build()
    }
}
