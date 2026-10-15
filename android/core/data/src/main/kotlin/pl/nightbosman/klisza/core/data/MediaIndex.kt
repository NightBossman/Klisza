package pl.nightbosman.klisza.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [AlbumEntity::class, MediaItemEntity::class, IndexSyncEntity::class, FavoriteEntity::class,
        HideRuleEntity::class, TrashEntity::class, BatchEntity::class, TransferQueueEntity::class,
        ReceiptEntity::class, MediaOpenEntity::class, CleanerIgnoreEntity::class, WatermarkPresetEntity::class,
        SourceAppEntity::class, EventLogEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class MediaIndex : RoomDatabase() {
    abstract fun media(): MediaDao
    abstract fun metadata(): MetadataDao

    companion object {
        fun open(context: Context, name: String = "media-index.db"): MediaIndex =
            Room.databaseBuilder(context.applicationContext, MediaIndex::class.java, name).build()
    }
}
