package pl.nightbosman.klisza.core.files

import android.content.Context
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.attribute.BasicFileAttributes
import pl.nightbosman.klisza.core.data.TransferSource

data class TransferFileStamp(val size: Long, val modifiedAtMs: Long)

class TransferMediaReader(context: Context) {
    private val media = AlbumMediaStore(context.applicationContext)

    fun definitelyMissing(volume: String, path: String): Boolean = storageResult {
        volume in media.volumes() && Files.notExists(media.resolvePath(volume, path), NOFOLLOW_LINKS)
    } == true

    fun stamp(source: TransferSource): TransferFileStamp {
        val path = media.resolvePath(source.item.volumeName, source.trash?.trashedPath ?: source.item.path)
        val info = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (!info.isRegularFile) throw IOException("Original media is not a regular file")
        return TransferFileStamp(info.size(), info.lastModifiedTime().toMillis())
    }

    fun open(source: TransferSource): FileInputStream {
        val item = source.item
        if (source.trash != null || item.isPrivate) {
            val path = media.resolvePath(item.volumeName, source.trash?.trashedPath ?: item.path)
            return FileInputStream(path.toFile())
        }
        if (item.mediaStoreId == null) throw IOException("MediaStore item unavailable")
        val row = media.row(media.sourceUri(item))
        if (row == null || row.pending || row.path != item.path) throw IOException("Original media changed")
        return ParcelFileDescriptor.AutoCloseInputStream(media.openOriginalFile(item))
    }
}
