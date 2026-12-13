package pl.nightbosman.klisza.albums

import android.content.Context
import android.net.Uri
import android.os.storage.StorageManager
import androidx.core.content.FileProvider
import java.io.File
import pl.nightbosman.klisza.BenchmarkMediaSetup
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.PRIVATE_ALBUM_PATH

class PrivateMediaProvider : FileProvider()

internal val GridMediaItem.inPrivateAlbum: Boolean
    get() = mediaStoreId == null && path.startsWith(PRIVATE_ALBUM_PATH)

@Volatile
private var cachedPrimaryRoot: File? = null

private fun primaryStorageRoot(context: Context): File = cachedPrimaryRoot ?: requireNotNull(
    context.applicationContext.getSystemService(StorageManager::class.java).primaryStorageVolume.directory
).also { cachedPrimaryRoot = it }

internal fun GridMediaItem.galleryUri(context: Context): Uri {
    if (!inPrivateAlbum) return BenchmarkMediaSetup.thumbnailUri(context, this)
    return Uri.fromFile(File(primaryStorageRoot(context), path))
}

internal fun GridMediaItem.privateShareUri(context: Context): Uri? = if (inPrivateAlbum) {
    FileProvider.getUriForFile(context, "${context.packageName}.private-media", File(requireNotNull(galleryUri(context).path)))
} else null
