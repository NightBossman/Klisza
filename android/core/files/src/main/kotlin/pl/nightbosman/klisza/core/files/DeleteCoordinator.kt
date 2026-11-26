package pl.nightbosman.klisza.core.files

import android.content.ContentResolver
import android.net.Uri
import android.provider.MediaStore.MediaColumns.GENERATION_MODIFIED
import android.provider.MediaStore.MediaColumns.IS_PENDING
import android.provider.MediaStore.MediaColumns.IS_TRASHED
import java.nio.file.DirectoryNotEmptyException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

internal class DeleteCoordinator(private val resolver: ContentResolver) {
    fun removeUnchangedMedia(uri: Uri, generation: Long): Boolean = resolver.delete(uri,
        "$GENERATION_MODIFIED = ? AND $IS_PENDING = 0 AND $IS_TRASHED = 0", arrayOf(generation.toString())) == 1

    fun removePrivateFile(path: Path): Boolean =
        Files.isRegularFile(path, NOFOLLOW_LINKS) && Files.deleteIfExists(path)

    fun discardPendingCopy(uri: Uri) {
        try {
            resolver.delete(uri, "$IS_PENDING = 1", null)
        } catch (_: SecurityException) {
            // MediaStore expires abandoned pending rows even if write access was lost.
        }
    }

    fun removeMediaScanMarker(folder: Path): Boolean {
        val marker = folder.resolve(".nomedia")
        if (Files.notExists(marker, NOFOLLOW_LINKS)) return true
        if (!Files.isRegularFile(marker, NOFOLLOW_LINKS)) return false
        val scannedPath = folder.toString().encodeToByteArray()
        val size = Files.size(marker)
        // MediaProvider records the folder path in the marker after a completed scan.
        if (size != 0L && (size != scannedPath.size.toLong() ||
                !Files.readAllBytes(marker).contentEquals(scannedPath))) return false
        Files.deleteIfExists(marker)
        return true
    }

    fun removeEmptyFolder(folder: Path): Boolean {
        if (!Files.isDirectory(folder, NOFOLLOW_LINKS)) return false
        val marker = folder.resolve(".nomedia")
        val hasMarker = Files.newDirectoryStream(folder).use { entries ->
            val iterator = entries.iterator()
            if (!iterator.hasNext()) false else {
                if (iterator.next() != marker || iterator.hasNext() || !Files.isRegularFile(marker, NOFOLLOW_LINKS)) return false
                true
            }
        }
        if (hasMarker) Files.delete(marker)
        var removed = false
        try {
            if (!Files.isDirectory(folder, NOFOLLOW_LINKS)) return false
            Files.delete(folder)
            removed = true
            return true
        } catch (_: DirectoryNotEmptyException) {
            return false
        } finally {
            if (hasMarker && !removed && Files.isDirectory(folder, NOFOLLOW_LINKS)) {
                try {
                    Files.createFile(marker)
                } catch (_: FileAlreadyExistsException) {
                    // A concurrent writer may have restored the marker.
                }
            }
        }
    }
}
