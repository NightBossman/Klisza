package pl.nightbosman.klisza.core.media

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.MediaStore
import android.os.Build
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.*

class AndroidMediaStoreSource(context: Context) : MediaStoreSource {
    private val context = context.applicationContext
    private val resolver = this.context.contentResolver

    override suspend fun volumes(): Set<String> = withContext(Dispatchers.IO) {
        requireAccess()
        MediaStore.getExternalVolumeNames(context)
    }

    override suspend fun version(volume: String): MediaStoreVersion = withContext(Dispatchers.IO) {
        requireAccess()
        MediaStoreVersion(MediaStore.getVersion(context, volume), MediaStore.getGeneration(context, volume))
    }

    override suspend fun readChanges(volume: String, after: Long?, through: Long,
        consume: suspend (List<MediaStoreRecord>) -> Unit) = withContext(Dispatchers.IO) {
        requireAccess()
        val range = if (after == null) "generation_modified <= ?" else "generation_modified > ? AND generation_modified <= ?"
        val args = if (after == null) arrayOf(through.toString()) else arrayOf(after.toString(), through.toString())
        val projection = if (Build.VERSION.SDK_INT >= 34) PROJECTION.filter { it != "owner_package_name" }.toTypedArray() else PROJECTION
        val cursor = resolver.query(MediaStore.Files.getContentUri(volume), projection,
            "$VISIBLE AND $range", args, "_id ASC") ?: throw IOException("MediaStore unavailable")
        cursor.use {
            val cols = RecordColumns(it)
            var page = ArrayList<MediaStoreRecord>(256)
            while (it.moveToNext()) {
                currentCoroutineContext().ensureActive()
                page.add(cols.read(it))
                if (page.size == 256) {
                    requireAccess()
                    consume(withOwners(volume, page))
                    page = ArrayList(256)
                }
            }
            requireAccess()
            if (page.isNotEmpty()) consume(withOwners(volume, page))
        }
    }

    override suspend fun presentIds(volume: String): Set<Long> = withContext(Dispatchers.IO) {
        requireAccess()
        val cursor = resolver.query(MediaStore.Files.getContentUri(volume), arrayOf("_id"),
            VISIBLE, null, null) ?: throw IOException("MediaStore unavailable")
        val ids = cursor.use {
            val set = HashSet<Long>((it.count * 4 / 3 + 16).coerceAtLeast(16))
            while (it.moveToNext()) {
                currentCoroutineContext().ensureActive()
                set.add(it.getLong(0))
            }
            set
        }
        requireAccess()
        ids
    }

    private fun requireAccess() {
        if (context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException("Full media access required")
        }
    }

    private fun withOwners(volume: String, page: List<MediaStoreRecord>): List<MediaStoreRecord> {
        if (Build.VERSION.SDK_INT < 34) return page
        // Package visibility must never filter the main media query on Android 14+.
        val placeholders = page.joinToString(",") { "?" }
        val owners = HashMap<Long, String?>(page.size * 2)
        resolver.query(MediaStore.Files.getContentUri(volume), arrayOf("_id", "owner_package_name"),
            "_id IN ($placeholders)", page.map { it.id.toString() }.toTypedArray(), null)?.use {
            while (it.moveToNext()) owners[it.getLong(0)] = it.getString(1)
        }
        return page.map { it.copy(ownerPackageName = owners[it.id]) }
    }

    private class RecordColumns(cursor: Cursor) {
        private val id = cursor.getColumnIndexOrThrow("_id")
        private val relativePath = cursor.getColumnIndexOrThrow("relative_path")
        private val displayName = cursor.getColumnIndexOrThrow("_display_name")
        private val mediaType = cursor.getColumnIndexOrThrow("media_type")
        private val mimeType = cursor.getColumnIndexOrThrow("mime_type")
        private val size = cursor.getColumnIndexOrThrow("_size")
        private val width = cursor.getColumnIndexOrThrow("width")
        private val height = cursor.getColumnIndexOrThrow("height")
        private val orientation = cursor.getColumnIndexOrThrow("orientation")
        private val duration = cursor.getColumnIndexOrThrow("duration")
        private val dateTaken = cursor.getColumnIndexOrThrow("datetaken")
        private val dateModified = cursor.getColumnIndexOrThrow("date_modified")
        private val dateAdded = cursor.getColumnIndexOrThrow("date_added")
        private val generationModified = cursor.getColumnIndexOrThrow("generation_modified")
        private val ownerPackageName = cursor.getColumnIndex("owner_package_name")

        fun read(cursor: Cursor): MediaStoreRecord {
            val video = cursor.getLong(mediaType) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toLong()
            val name = cursor.getString(displayName).orEmpty()
            return MediaStoreRecord(
                cursor.getLong(id),
                cursor.getString(relativePath).orEmpty() + name,
                name,
                if (video) MediaType.VIDEO else MediaType.IMAGE,
                cursor.getString(mimeType).orEmpty(),
                cursor.getLong(size),
                cursor.getInt(width),
                cursor.getInt(height),
                cursor.getInt(orientation),
                if (video && !cursor.isNull(duration)) cursor.getLong(duration) else null,
                if (cursor.isNull(dateTaken)) null else cursor.getLong(dateTaken),
                cursor.getLong(dateModified) * 1000,
                if (cursor.isNull(dateAdded)) null else cursor.getLong(dateAdded) * 1000,
                cursor.getLong(generationModified),
                if (ownerPackageName >= 0) cursor.getString(ownerPackageName)?.takeIf { it.isNotBlank() } else null,
            )
        }
    }

    companion object {
        private const val VISIBLE = "media_type IN (1, 3) AND is_pending = 0 AND is_trashed = 0 " +
            "AND LOWER(COALESCE(relative_path, '')) NOT LIKE '.klisza/prywatne/%'"
        private val PROJECTION = arrayOf("_id", "relative_path", "_display_name", "media_type", "mime_type",
            "_size", "width", "height", "orientation", "duration", "datetaken", "date_modified", "date_added",
            "generation_modified", "owner_package_name")
    }
}
