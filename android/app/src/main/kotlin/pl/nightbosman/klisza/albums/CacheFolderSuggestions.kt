package pl.nightbosman.klisza.albums

import android.content.ContentResolver
import android.content.ContentUris
import android.database.sqlite.SQLiteException
import android.provider.MediaStore
import android.util.Log
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.media.TextureMetadata
import pl.nightbosman.klisza.core.model.CacheFolderSample
import pl.nightbosman.klisza.core.model.CacheFolderSuggestion

class CacheFolderSuggestions(private val dao: MediaDao, private val albums: AlbumRepository,
    private val settings: SettingsRepository, private val resolver: ContentResolver, private val isGame: (String) -> Boolean) {
    private val lock = Mutex()
    private val matches = MutableStateFlow<List<CacheFolderCandidate>>(emptyList())
    private var evaluated = emptyMap<CacheFolderCandidate, Boolean>()

    val suggestions = combine(matches, settings.cacheSuggestionDismissals) { folders, dismissed ->
        folders.filterNot { it.dismissalKey in dismissed }
    }.distinctUntilChanged()

    suspend fun refresh() = lock.withLock {
        try {
            val dismissed = settings.cacheSuggestionDismissals.first()
            val owners = mutableMapOf<String, Boolean>()
            evaluated = dao.cacheFolderCandidates().filterNot { it.dismissalKey in dismissed }.associateWith { folder ->
                val game = folder.ownerPackage?.let { owners.getOrPut(it) { isGame(it) } } == true
                evaluated[folder] ?: evaluate(folder, game)
            }
            matches.value = evaluated.filterValues { it }.keys.toList()
        } catch (_: IOException) {
            Log.w("CacheFolderSuggestions", "Could not read suggestion preferences")
        } catch (_: SQLiteException) {
            Log.w("CacheFolderSuggestions", "Could not read folders for suggestions")
        }
    }

    suspend fun hide(folders: List<CacheFolderCandidate>): Boolean = lock.withLock {
        val ids = folders.mapTo(mutableSetOf()) { it.albumId }
        try {
            albums.hideFolders(ids).also { success ->
                if (success) matches.value = matches.value.filterNot { it.albumId in ids }
            }
        } catch (_: SQLiteException) {
            false
        }
    }

    suspend fun dismiss(folders: List<CacheFolderCandidate>): Boolean = try {
        settings.dismissCacheSuggestions(folders.mapTo(mutableSetOf()) { it.dismissalKey })
        true
    } catch (_: IOException) {
        false
    }

    private suspend fun evaluate(folder: CacheFolderCandidate, game: Boolean): Boolean {
        if (!game && !CacheFolderSuggestion.outsideMediaRoots(folder.path)) return false
        val records = dao.cacheFolderSamples(folder.albumId, CacheFolderSuggestion.SAMPLE_LIMIT)
        val sample = records.map { CacheFolderSample(it.displayName, it.width, it.height, it.sizeBytes, false) }
        fun matches(rows: List<CacheFolderSample>) = CacheFolderSuggestion.matches(folder.path, game, folder.fileCount, rows)
        if (matches(sample)) return true
        val possible = records.zip(sample) { row, media -> media.copy(pngOrWebpWithoutExif = couldHaveTexture(row)) }
        if (!matches(possible)) return false
        return matches(records.zip(possible) { row, media ->
            media.copy(pngOrWebpWithoutExif = media.pngOrWebpWithoutExif && withoutExif(folder, row))
        })
    }

    private fun couldHaveTexture(row: CacheFolderMedia) = row.sizeBytes in 1..TextureMetadata.MAX_BYTES.toLong() &&
        (row.mimeType == "image/png" || row.mimeType == "image/webp")

    private fun withoutExif(folder: CacheFolderCandidate, row: CacheFolderMedia): Boolean {
        val id = row.mediaStoreId ?: return false
        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.getContentUri(folder.volumeName), id)
        return try {
            resolver.openInputStream(uri)?.use(TextureMetadata::isPngOrWebpWithoutExif) == true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
