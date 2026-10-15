package pl.nightbosman.klisza.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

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
    @Query("SELECT * FROM index_sync WHERE volumeName = :volumeName")
    abstract suspend fun sync(volumeName: String): IndexSyncEntity?
    @Query("SELECT * FROM albums ORDER BY albumId")
    abstract fun observeAlbums(): Flow<List<AlbumEntity>>
    @Query("SELECT * FROM media_items WHERE albumId = :albumId ORDER BY mediaId")
    abstract fun observeAlbumItems(albumId: String): Flow<List<MediaItemEntity>>
}
