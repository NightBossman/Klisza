package pl.nightbosman.klisza.core.media

import android.content.Context
import android.os.Environment
import android.os.SystemClock
import android.os.storage.StorageManager
import java.io.File
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.FolderPolicy
import pl.nightbosman.klisza.core.model.FolderPresence

class AndroidFolderPresence(context: Context) : FolderPresence {
    private val storage = context.applicationContext.getSystemService(StorageManager::class.java)
    @Volatile private var cachedRoots: Pair<Long, Map<String, File>> = 0L to emptyMap()

    override suspend fun exists(volume: String, path: String): Boolean? = withContext(Dispatchers.IO) {
        // Scoped storage cannot distinguish an absent folder from a forbidden one.
        if (!Environment.isExternalStorageManager()) return@withContext null
        val root = volumeRoot(volume) ?: return@withContext null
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

    private fun volumeRoot(volume: String): File? {
        val now = SystemClock.elapsedRealtime()
        val snapshot = cachedRoots
        if (now - snapshot.first < ROOT_CACHE_TTL_MS && snapshot.second.isNotEmpty()) {
            snapshot.second[volume]?.let { return it }
        }
        val fresh = HashMap<String, File>()
        for (item in storage.storageVolumes) {
            val name = item.mediaStoreVolumeName ?: continue
            val dir = item.directory ?: continue
            fresh[name] = dir
        }
        cachedRoots = now to fresh
        return fresh[volume]
    }

    private companion object {
        const val ROOT_CACHE_TTL_MS = 5_000L
    }
}
