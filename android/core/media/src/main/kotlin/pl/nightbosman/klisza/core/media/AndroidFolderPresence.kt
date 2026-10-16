package pl.nightbosman.klisza.core.media

import android.content.Context
import android.os.Environment
import android.os.storage.StorageManager
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.FolderPolicy
import pl.nightbosman.klisza.core.model.FolderPresence

class AndroidFolderPresence(context: Context) : FolderPresence {
    private val storage = context.applicationContext.getSystemService(StorageManager::class.java)

    override suspend fun exists(volume: String, path: String): Boolean? = withContext(Dispatchers.IO) {
        // Scoped storage cannot distinguish an absent folder from a forbidden one.
        if (!Environment.isExternalStorageManager()) return@withContext null
        val root = storage.storageVolumes.find { it.mediaStoreVolumeName == volume }?.directory
            ?: return@withContext null
        try {
            Files.readAttributes(root.toPath().resolve(FolderPolicy.normalize(path)), BasicFileAttributes::class.java).isDirectory
        } catch (_: NoSuchFileException) {
            false
        } catch (_: java.io.IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}
