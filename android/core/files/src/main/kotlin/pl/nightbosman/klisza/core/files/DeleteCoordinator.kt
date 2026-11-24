package pl.nightbosman.klisza.core.files

import android.content.ContentResolver
import android.net.Uri
import android.provider.MediaStore.MediaColumns.GENERATION_MODIFIED
import android.provider.MediaStore.MediaColumns.IS_PENDING
import android.provider.MediaStore.MediaColumns.IS_TRASHED

internal class DeleteCoordinator(private val resolver: ContentResolver) {
    fun removeRelocatedOriginal(uri: Uri, generation: Long): Boolean = resolver.delete(uri,
        "$GENERATION_MODIFIED = ? AND $IS_PENDING = 0 AND $IS_TRASHED = 0", arrayOf(generation.toString())) == 1

    fun discardPendingCopy(uri: Uri) {
        try {
            resolver.delete(uri, "$IS_PENDING = 1", null)
        } catch (_: SecurityException) {
            // MediaStore expires abandoned pending rows even if write access was lost.
        }
    }
}
