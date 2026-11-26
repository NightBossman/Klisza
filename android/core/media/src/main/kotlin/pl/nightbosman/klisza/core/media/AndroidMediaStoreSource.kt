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
            var page = ArrayList<MediaStoreRecord>(256)
            while (it.moveToNext()) {
                currentCoroutineContext().ensureActive()
                page.add(it.record())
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
        val ids = HashSet<Long>()
        cursor.use {
            while (it.moveToNext()) {
                currentCoroutineContext().ensureActive()
                ids.add(it.getLong(0))
            }
        }
        requireAccess()
        ids
    }

    private fun requireAccess() {
        for (permission in listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)) {
            if (context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                throw SecurityException("Full media access required")
            }
        }
    }

    private fun withOwners(volume: String, page: List<MediaStoreRecord>): List<MediaStoreRecord> {
        if (Build.VERSION.SDK_INT < 34) return page
        // Package visibility must never filter the main media query on Android 14+.
        val placeholders = page.joinToString(",") { "?" }
        val owners = HashMap<Long, String?>()
        resolver.query(MediaStore.Files.getContentUri(volume), arrayOf("_id", "owner_package_name"),
            "_id IN ($placeholders)", page.map { it.id.toString() }.toTypedArray(), null)?.use {
            while (it.moveToNext()) owners[it.getLong(0)] = it.getString(1)
        }
        return page.map { it.copy(ownerPackageName = owners[it.id]) }
    }

    private fun Cursor.record(): MediaStoreRecord {
        fun number(name: String) = getLong(getColumnIndexOrThrow(name))
        fun optional(name: String): Long? = getColumnIndexOrThrow(name).let { if (isNull(it)) null else getLong(it) }
        fun value(name: String) = getString(getColumnIndexOrThrow(name)).orEmpty()
        val video = number("media_type") == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toLong()
        return MediaStoreRecord(number("_id"), value("relative_path") + value("_display_name"),
            value("_display_name"), if (video) MediaType.VIDEO else MediaType.IMAGE, value("mime_type"),
            number("_size"), number("width").toInt(), number("height").toInt(), number("orientation").toInt(),
            if (video) optional("duration") else null, optional("datetaken"), number("date_modified") * 1000,
            optional("date_added")?.times(1000), number("generation_modified"),
            getColumnIndex("owner_package_name").takeIf { it >= 0 }?.let { getString(it) }?.takeIf { it.isNotBlank() })
    }

    companion object {
        private const val VISIBLE = "media_type IN (1, 3) AND is_pending = 0 AND is_trashed = 0 " +
            "AND LOWER(COALESCE(relative_path, '')) NOT LIKE '.klisza/prywatne/%'"
        private val PROJECTION = arrayOf("_id", "relative_path", "_display_name", "media_type", "mime_type",
            "_size", "width", "height", "orientation", "duration", "datetaken", "date_modified", "date_added",
            "generation_modified", "owner_package_name")
    }
}
