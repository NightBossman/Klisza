package pl.nightbosman.klisza.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [AlbumEntity::class, MediaItemEntity::class, IndexSyncEntity::class, FavoriteEntity::class,
        HideRuleEntity::class, TrashEntity::class, BatchEntity::class, TransferQueueEntity::class,
        ReceiptEntity::class, MediaOpenEntity::class, CleanerIgnoreEntity::class, WatermarkPresetEntity::class,
        SourceAppEntity::class, EventLogEntity::class],
    version = 2,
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
        fun open(context: Context, name: String = "media-index.db"): MediaIndex =
            Room.databaseBuilder(context.applicationContext, MediaIndex::class.java, name)
                .addMigrations(MIGRATION_1_2).build()
    }
}
