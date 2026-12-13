package pl.nightbosman.klisza.core.files

import android.util.AtomicFile
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.FavoriteEntity
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.data.TrashEntity
import pl.nightbosman.klisza.core.data.TrashSnapshot
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.core.model.FolderPolicy
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.PRIVATE_ALBUM_PATH
import pl.nightbosman.klisza.core.model.SortDirection
import pl.nightbosman.klisza.core.model.SortField
import pl.nightbosman.klisza.core.model.isTrashPath

internal class TrashManifest(private val store: AlbumMediaStore, private val volume: String, private val trashPath: String) {
    private val path = store.resolvePath(volume, "${trashPath}trash-manifest.json")
    private val file = AtomicFile(path.toFile())

    fun stamp(): Pair<Long, Long>? {
        val base = file.baseFile
        return if (base.isFile) base.lastModified() to base.length() else null
    }

    fun read(): JSONObject = try {
        val document = file.readRecord()
        if (document == null) JSONObject() else {
            if (document.getInt("version") != 1) throw IOException("Unsupported trash manifest version")
            document.getJSONObject("entries")
        }
    } catch (error: JSONException) {
        throw IOException("Invalid trash manifest", error)
    }

    fun write(entries: JSONObject) {
        file.writeRecord(JSONObject().put("version", 1).put("entries", entries))
    }

    fun put(snapshot: TrashSnapshot, replace: Boolean = false) {
        val entries = read()
        val entry = snapshot.entry
        if (replace || !entries.has(entry.trashedPath)) write(entries.put(entry.trashedPath, encode(snapshot)))
    }

    fun remove(trashedPath: String) {
        val entries = read()
        if (entries.remove(trashedPath) != null) write(entries)
    }

    fun hasFile(trashedPath: String, sizeBytes: Long? = null): Boolean = storageResult {
        if (!isTrashMediaPath(trashedPath, trashPath)) return@storageResult false
        val source = store.resolvePath(volume, trashedPath)
        Files.isRegularFile(source, NOFOLLOW_LINKS) && (sizeBytes == null || Files.size(source) == sizeBytes)
    } == true

    fun decode(entries: JSONObject, trashedPath: String): TrashSnapshot? = storageResult {
        try {
            val data = entries.getJSONObject(trashedPath)
            val id = storageSegment(data.getString("mediaId"))
            val original = data.getString("originalPath")
            store.resolvePath(volume, original)
            val private = data.getBoolean("private")
            val privatePath = original.startsWith(PRIVATE_ALBUM_PATH, ignoreCase = true)
            if (private != privatePath || (private && !original.startsWith("$PRIVATE_ALBUM_PATH$id/")) ||
                isTrashPath(original)) return@storageResult null
            val name = original.substringAfterLast('/')
            val size = data.getLong("sizeBytes")
            if (size < 0 || !hasFile(trashedPath, size)) return@storageResult null
            val trashedAt = data.getLong("trashedAtMs")
            val album = if (private) null else data.optJSONObject("album")?.let { record ->
                val folder = FolderPolicy.normalize(original.substringBeforeLast('/', ""))
                AlbumEntity(storageSegment(record.getString("id")), volume, folder,
                    folder.trimEnd('/').substringAfterLast('/'), FolderClass.valueOf(record.getString("class")),
                    record.stringOrNull("cover"), record.stringOrNull("sortField")?.let(SortField::valueOf),
                    record.stringOrNull("sortDirection")?.let(SortDirection::valueOf), missingSinceMs = trashedAt)
            }
            val item = MediaItemEntity(id, volume, null, original, name, MediaType.valueOf(data.getString("mediaType")),
                data.getString("mimeType"), album?.albumId, size, width = data.optInt("width"), height = data.optInt("height"),
                durationMs = data.longOrNull("durationMs"), exifTakenAtMs = data.longOrNull("exifTakenAtMs"),
                mediaStoreTakenAtMs = data.longOrNull("mediaStoreTakenAtMs"), fileNameTakenAtMs = data.longOrNull("fileNameTakenAtMs"),
                modifiedAtMs = data.getLong("modifiedAtMs"), takenAt = data.longOrNull("takenAt"),
                isSuspiciousDate = data.optBoolean("isSuspiciousDate"), isPrivate = private,
                takenAtHasTime = data.optBoolean("takenAtHasTime", true))
            val entry = TrashEntity(id, album?.albumId, original, name, trashedPath, trashedAt,
                data.longOrNull("expiresAtMs"), data.optBoolean("isExpiryHeld"), data.longOrNull("retentionStartedAtMs"))
            TrashSnapshot(entry, item, album, data.longOrNull("favoriteAtMs")?.let { FavoriteEntity(id, it) })
        } catch (_: JSONException) {
            null
        }
    }

    companion object {
        private val trashName = Regex("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}(?:\\.[\\p{L}\\p{N}]{1,12})?")

        fun isTrashMediaPath(path: String, directory: String) = path.startsWith(directory) &&
            path.removePrefix(directory).matches(trashName)

        fun encode(snapshot: TrashSnapshot): JSONObject {
            val (entry, item, album, favorite) = snapshot
            return JSONObject().put("mediaId", item.mediaId).put("originalPath", entry.originalPath)
                .put("private", item.isPrivate).put("mediaType", item.mediaType.name).put("mimeType", item.mimeType)
                .put("sizeBytes", item.sizeBytes).put("width", item.width).put("height", item.height)
                .put("durationMs", item.durationMs).put("exifTakenAtMs", item.exifTakenAtMs)
                .put("mediaStoreTakenAtMs", item.mediaStoreTakenAtMs).put("fileNameTakenAtMs", item.fileNameTakenAtMs)
                .put("modifiedAtMs", item.modifiedAtMs).put("takenAt", item.takenAt)
                .put("isSuspiciousDate", item.isSuspiciousDate).put("takenAtHasTime", item.takenAtHasTime)
                .put("trashedAtMs", entry.trashedAtMs).put("expiresAtMs", entry.expiresAtMs)
                .put("isExpiryHeld", entry.isExpiryHeld).put("retentionStartedAtMs", entry.retentionStartedAtMs)
                .put("favoriteAtMs", favorite?.addedAtMs)
                .put("album", album?.let { JSONObject().put("id", it.albumId).put("class", it.folderClass.name)
                    .put("cover", it.coverMediaId).put("sortField", it.sortField?.name).put("sortDirection", it.sortDirection?.name) })
        }
    }
}

private fun JSONObject.longOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)
private fun JSONObject.stringOrNull(key: String): String? = if (isNull(key)) null else getString(key)
