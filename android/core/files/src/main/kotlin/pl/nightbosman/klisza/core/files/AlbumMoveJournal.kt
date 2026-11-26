package pl.nightbosman.klisza.core.files

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import org.json.JSONObject

internal data class PendingAlbumMove(val mediaId: String, val albumId: String, val source: Uri,
    val destination: Uri, val destinationPath: String)

internal class AlbumMoveJournal(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "album-move.json"))

    fun read(): PendingAlbumMove? {
        val data = file.readRecord() ?: return null
        return PendingAlbumMove(data.getString("mediaId"), data.getString("albumId"),
            Uri.parse(data.getString("source")), Uri.parse(data.getString("destination")), data.getString("path"))
    }

    fun write(move: PendingAlbumMove) {
        val data = JSONObject().put("mediaId", move.mediaId).put("albumId", move.albumId)
            .put("source", move.source.toString()).put("destination", move.destination.toString())
            .put("path", move.destinationPath)
        file.writeRecord(data)
    }

    fun clear() = file.delete()
}

internal data class PendingFolderRename(val albumId: String, val volume: String, val source: String, val target: String)

internal class AlbumRenameJournal(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "album-rename.json"))

    fun read(): PendingFolderRename? {
        val data = file.readRecord() ?: return null
        return PendingFolderRename(data.getString("albumId"), data.getString("volume"),
            data.getString("source"), data.getString("target"))
    }

    fun write(rename: PendingFolderRename) = file.writeRecord(JSONObject().put("albumId", rename.albumId)
        .put("volume", rename.volume).put("source", rename.source).put("target", rename.target))

    fun clear() = file.delete()
}

internal fun AtomicFile.readRecord(): JSONObject? {
    val bytes = try { readFully() } catch (_: FileNotFoundException) { return null }
    return JSONObject(bytes.decodeToString())
}

internal fun AtomicFile.writeRecord(data: JSONObject) {
    val output = startWrite()
    try {
        output.write(data.toString().encodeToByteArray())
        finishWrite(output)
    } catch (error: Exception) {
        failWrite(output)
        throw error
    }
}
