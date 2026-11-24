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
        val bytes = try { file.readFully() } catch (_: FileNotFoundException) { return null }
        val data = JSONObject(bytes.decodeToString())
        return PendingAlbumMove(data.getString("mediaId"), data.getString("albumId"),
            Uri.parse(data.getString("source")), Uri.parse(data.getString("destination")), data.getString("path"))
    }

    fun write(move: PendingAlbumMove) {
        val data = JSONObject().put("mediaId", move.mediaId).put("albumId", move.albumId)
            .put("source", move.source.toString()).put("destination", move.destination.toString())
            .put("path", move.destinationPath)
        val output = file.startWrite()
        try {
            output.write(data.toString().encodeToByteArray())
            file.finishWrite(output)
        } catch (error: Exception) {
            file.failWrite(output)
            throw error
        }
    }

    fun clear() = file.delete()
}
