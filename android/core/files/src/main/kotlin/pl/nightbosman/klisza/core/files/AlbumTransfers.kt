package pl.nightbosman.klisza.core.files

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.AlbumRepository
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.model.AlbumTransferFile
import pl.nightbosman.klisza.core.model.AlbumTransferPlan
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.core.model.FolderPolicy
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.folderNameError
import pl.nightbosman.klisza.core.model.visibleFolderName
import pl.nightbosman.klisza.core.model.planAlbumTransfer

data class AlbumTransferPreview internal constructor(internal val mediaIds: Set<String>, internal val albumId: String,
    internal val moveIds: List<String>,
    val alreadyInAlbum: Int, val repeatedInSelection: Int, val unavailable: Int, val transferable: Int,
    val copyBytes: Long, val moveBytes: Long, val availableBytes: Long) {
    val duplicates get() = alreadyInAlbum + repeatedInSelection
}

data class AlbumTransferResult(val completed: Int, val duplicates: Int, val failed: Int,
    val noSpace: Boolean = false, val undo: AlbumTransferUndo? = null)

class AlbumTransferUndo internal constructor(internal val entries: List<AlbumUndoEntry>)

internal data class AlbumUndoEntry(val uri: Uri, val row: MediaRow, val origin: AlbumMoveOrigin?)
internal data class AlbumMoveOrigin(val mediaId: String, val album: AlbumEntity, val name: String)

data class AlbumUndoResult(val completed: Int, val failed: Int)

sealed interface CreateAlbumResult {
    data class Created(val album: AlbumEntity) : CreateAlbumResult
    data object NameTaken : CreateAlbumResult
    data object Failed : CreateAlbumResult
}

class AlbumTransfers(context: Context, private val database: MediaIndex, private val storageMutex: Mutex) {
    private val store = AlbumMediaStore(context.applicationContext)
    private val journal = AlbumMoveJournal(context.applicationContext)
    private val dao = database.media()
    private val albums = AlbumRepository(database)
    private val hashCache = LinkedHashMap<HashCacheKey, String>(128, 0.75f, true)
    val names = AlbumNames(context.applicationContext, store, database, storageMutex)
    val hiding = SystemFolderHiding(context.applicationContext, store, database, storageMutex)
    val privateAlbum = PrivateAlbum(context.applicationContext, database, storageMutex, store)
    val deleteCoordinator = DeleteCoordinator(context.applicationContext, database, storageMutex, store)

    suspend fun createAlbum(name: String): CreateAlbumResult = storageMutex.withLock {
        withContext(Dispatchers.IO) {
            val folderName = visibleFolderName(name)
            if (folderNameError(folderName) != null) return@withContext CreateAlbumResult.Failed
            storageResult {
                val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
                val directory = Environment.DIRECTORY_PICTURES
                val path = "$directory/$folderName/"
                if (dao.albumsOnVolume(volume).any { it.path.equals(path, ignoreCase = true) } ||
                    store.pathExists(volume, directory, folderName)) return@storageResult CreateAlbumResult.NameTaken
                val album = AlbumEntity(UUID.randomUUID().toString(), volume, path, folderName, FolderClass.OWN, isDraft = true)
                dao.putAlbum(album)
                CreateAlbumResult.Created(album)
            } ?: CreateAlbumResult.Failed
        }
    }

    suspend fun preview(ids: Set<String>, albumId: String): AlbumTransferPreview? = storageMutex.withLock {
        withContext(Dispatchers.IO) { storageResult { prepare(ids, albumId).preview(ids) } }
    }

    suspend fun writeRequests(preview: AlbumTransferPreview): List<PendingIntent>? = withContext(Dispatchers.IO) {
        storageResult { store.writeRequests(preview.moveIds.mapNotNull { dao.item(it)?.takeIf(::isAvailable) }) }
    }

    suspend fun execute(preview: AlbumTransferPreview, move: Boolean): AlbumTransferResult = storageMutex.withLock {
        withContext(Dispatchers.IO) {
            storageResult {
                recoverInterruptedMove()
                val pendingRename = names.recoverInterruptedRename()
                if (move && journal.read() != null) throw IOException("Previous relocation is waiting for a volume")
                val work = prepare(preview.mediaIds, preview.albumId)
                if (work.target.volumeName == pendingRename || work.sources.values.any { it.item.volumeName == pendingRename }) {
                    throw IOException("Previous rename is waiting for a volume")
                }
                val needed = if (move) work.plan.moveBytes else work.plan.copyBytes
                if (needed > work.availableBytes) return@storageResult AlbumTransferResult(0, work.plan.duplicates,
                    preview.mediaIds.size - work.plan.duplicates, noSpace = true)
                val completed = mutableListOf<AlbumUndoEntry>()
                for (entry in work.plan.entries) {
                    currentCoroutineContext().ensureActive()
                    val uri = entry.source.key
                    val source = work.sources.getValue(uri)
                    val result = storageResult {
                        val current = store.row(uri)?.takeIf { it.generation == source.row.generation &&
                            it.path == source.row.path } ?: throw IOException("Source changed")
                        val origin = if (move) {
                            val album = dao.folder(source.item.volumeName, current.folder)
                                ?: throw IOException("Source album unavailable")
                            AlbumMoveOrigin(source.item.mediaId, album, current.name)
                        } else null
                        transfer(source.item, uri, current, work.target, work.folders, entry.name, origin)
                    }
                    if (result != null) completed += result
                    if (move && journal.read() != null) break
                }
                AlbumTransferResult(completed.size, work.plan.duplicates,
                    preview.mediaIds.size - completed.size - work.plan.duplicates,
                    undo = completed.takeIf { it.isNotEmpty() }?.let(::AlbumTransferUndo))
            } ?: AlbumTransferResult(0, 0, preview.mediaIds.size)
        }
    }

    suspend fun undo(undo: AlbumTransferUndo): AlbumUndoResult = storageMutex.withLock {
        withContext(Dispatchers.IO) {
            val blocked = storageResult { listOfNotNull(names.recoverInterruptedRename()) }
                ?: return@withContext AlbumUndoResult(0, undo.entries.size)
            val folderCache = HashMap<String, MutableList<AlbumTransferFile<Uri>>>()
            val completed = undo.entries.count { entry ->
                currentCoroutineContext().ensureActive()
                if (MediaStore.getVolumeName(entry.uri) in blocked || entry.origin?.album?.volumeName in blocked) return@count false
                storageResult {
                    val current = store.row(entry.uri)?.takeIf { !it.pending && it.path == entry.row.path &&
                        it.generation == entry.row.generation } ?: return@storageResult false
                    val origin = entry.origin
                    if (origin != null) restoreMove(entry.uri, current, origin, folderCache)
                    else withContext(NonCancellable) {
                        val removed = store.deletes.removeUnchangedMedia(entry.uri, current.generation)
                        if (removed) removeEmptyFolder(MediaStore.getVolumeName(entry.uri), current.folder)
                        removed
                    }
                } == true
            }
            AlbumUndoResult(completed, undo.entries.size - completed)
        }
    }

    private suspend fun restoreMove(uri: Uri, current: MediaRow, origin: AlbumMoveOrigin,
        folderCache: MutableMap<String, MutableList<AlbumTransferFile<Uri>>>): Boolean {
        recoverInterruptedMove()
        if (journal.read() != null || origin.album.volumeName !in store.volumes()) return false
        val item = dao.item(origin.mediaId)?.takeIf { isAvailable(it) && store.sourceUri(it) == uri &&
            it.path == current.path } ?: return false
        if (database.metadata().trash(item.mediaId) != null) return false
        val album = dao.folder(origin.album.volumeName, origin.album.path)
            ?.takeIf { it.albumId == origin.album.albumId } ?: return false
        val files = folderCache.getOrPut(album.albumId) { store.targetFiles(album).toMutableList() }
        val sameVolume = item.volumeName == album.volumeName
        val original = AlbumTransferFile(uri, origin.name, current.size, sameVolume)
        // Restoring an original must preserve its identity even if a same-content file arrived meanwhile.
        val plan = planAlbumTransfer(listOf(original), files) { null }
        val destination = plan.entries.singleOrNull() ?: return false
        if (!sameVolume && plan.moveBytes > store.availableBytes(album.volumeName)) return false
        val moved = transfer(item, uri, current, album, files, destination.name, origin)
        files.add(AlbumTransferFile(moved.uri, moved.row.name, moved.row.size))
        albums.restoreAfterWrite(album.albumId)
        return true
    }

    suspend fun recoverInterruptedMove(): String? {
        val move = journal.read() ?: return null
        val volume = MediaStore.getVolumeName(move.destination)
        val volumes = store.volumes()
        if (volume !in volumes) return volume
        val destination = store.row(move.destination)?.takeIf { it.path == move.destinationPath }
        if (destination == null) {
            journal.clear()
            return null
        }
        if (destination.pending) {
            store.deletes.discardPendingCopy(move.destination)
        } else {
            if (MediaStore.getVolumeName(move.source) !in volumes) return volume
            if (store.row(move.source) == null) {
                val original = dao.item(move.mediaId)
                recordMove(move.mediaId, move.albumId, move.destination, destination)
                original?.takeIf { it.albumId != move.albumId }?.let {
                    val folder = it.path.removeSuffix(it.displayName)
                    removeEmptyFolder(it.volumeName, folder)
                }
            }
        }
        journal.clear()
        return null
    }

    suspend fun recoverInterruptedChanges(): Set<String> {
        val albumChanges = privateAlbum.recover() + listOfNotNull(recoverInterruptedMove(), names.recoverInterruptedRename())
        val blocked = deleteCoordinator.recover()
        val albumDeletion = if (blocked == null) deleteCoordinator.recoverAlbumDeletion() else null
        deleteCoordinator.recoverManifests(blocked ?: albumDeletion)
        return albumChanges + listOfNotNull(blocked, albumDeletion)
    }

    private suspend fun prepare(ids: Set<String>, albumId: String): TransferWork {
        val target = dao.album(albumId)?.takeIf { it.missingSinceMs == null && it.volumeName in store.volumes() }
            ?: throw IOException("Target album unavailable")
        val coroutine = currentCoroutineContext()
        val sources = buildMap {
            for (id in ids) {
                coroutine.ensureActive()
                val item = dao.item(id)?.takeIf(::isAvailable) ?: continue
                if (database.metadata().trash(id) != null) continue
                val uri = store.sourceUri(item)
                val row = storageResult { store.row(uri) }?.takeIf { it.path == item.path && !it.pending } ?: continue
                put(uri, TransferSource(item, row))
            }
        }
        val (folders, targetGenerations) = store.targetFilesWithVersions(target)
        val generations = HashMap<Uri, Long>(sources.size + targetGenerations.size).apply {
            putAll(targetGenerations)
            for ((uri, source) in sources) put(uri, source.row.generation)
        }
        val plan = planAlbumTransfer(sources.map { (uri, source) ->
            AlbumTransferFile(uri, source.row.name, source.row.size, source.item.volumeName == target.volumeName)
        }, folders) { file ->
            val key = generations[file.key]?.let { HashCacheKey(file.key, file.size, it) }
            key?.let(hashCache::get) ?: store.hash(file.key, coroutine::ensureActive)?.also { digest ->
                if (key != null) {
                    hashCache[key] = digest
                    if (hashCache.size > 512) hashCache.remove(hashCache.keys.first())
                }
            }
        }
        return TransferWork(target, sources, plan, folders, store.availableBytes(target.volumeName))
    }

    private suspend fun transfer(item: MediaItemEntity, uri: Uri, source: MediaRow, target: AlbumEntity,
        files: List<AlbumTransferFile<Uri>>, name: String, origin: AlbumMoveOrigin?): AlbumUndoEntry {
        val move = origin != null
        val collection = if (item.mediaType == MediaType.IMAGE) "images" else "video"
        val related = files.firstOrNull { collection in it.key.pathSegments }?.key
            ?: uri.takeIf { source.folder == target.path }
        if (move && target.volumeName == item.volumeName) {
            return withContext(NonCancellable) {
                val moved = store.move(uri, source, target, name, related)
                recordMove(item.mediaId, target.albumId, uri, moved)
                if (item.albumId != target.albumId) removeEmptyFolder(item.volumeName, source.folder)
                AlbumUndoEntry(uri, moved, origin)
            }
        }
        val coroutine = currentCoroutineContext()
        val pending = store.stageCopy(item, uri, source, target, name, related, coroutine::ensureActive)
        var published = false
        return try {
            coroutine.ensureActive()
            withContext(NonCancellable) {
                if (move) {
                    journal.write(PendingAlbumMove(item.mediaId, target.albumId, uri, pending, target.path + name))
                }
                val ready = store.publish(pending, source)
                published = true
                if (move) {
                    try {
                        if (!store.deletes.removeUnchangedMedia(uri, source.generation)) {
                            throw IOException("Source changed before relocation")
                        }
                    } catch (error: Exception) {
                        if (store.row(uri)?.generation == source.generation) {
                            store.deletes.removeUnchangedMedia(pending, ready.generation)
                            journal.clear()
                        }
                        throw error
                    }
                    recordMove(item.mediaId, target.albumId, pending, ready)
                    if (item.albumId != target.albumId) removeEmptyFolder(item.volumeName, source.folder)
                    journal.clear()
                }
                AlbumUndoEntry(pending, ready, origin)
            }
        } finally {
            if (!published) store.deletes.discardPendingCopy(pending)
        }
    }

    private suspend fun recordMove(mediaId: String, albumId: String, uri: Uri, row: MediaRow) {
        if (dao.relocateItem(mediaId, albumId, MediaStore.getVolumeName(uri), ContentUris.parseId(uri),
                row.path, row.name, row.generation) != 1) throw IOException("Move could not be recorded")
    }

    private suspend fun removeEmptyFolder(volume: String, path: String) {
        if (!Environment.isExternalStorageManager()) return
        storageResult {
            val normalized = FolderPolicy.normalize(path)
            albums.removeEmptyFolder(volume, normalized) {
                store.deletes.removeEmptyFolder(store.volumeDirectory(volume).toPath().resolve(normalized.trimEnd('/')))
            }
        }
    }

    private fun isAvailable(item: MediaItemEntity) = !item.isMissing && !item.isPrivate && item.mediaStoreId != null
}

private data class HashCacheKey(val uri: Uri, val sizeBytes: Long, val generation: Long)
private data class TransferSource(val item: MediaItemEntity, val row: MediaRow)

private data class TransferWork(val target: AlbumEntity, val sources: Map<Uri, TransferSource>,
    val plan: AlbumTransferPlan<Uri>, val folders: List<AlbumTransferFile<Uri>>, val availableBytes: Long) {
    fun preview(ids: Set<String>) = AlbumTransferPreview(ids, target.albumId,
        plan.entries.map { sources.getValue(it.source.key).item.mediaId }, plan.alreadyInAlbum,
        plan.repeatedInSelection, ids.size - sources.size, plan.entries.size, plan.copyBytes, plan.moveBytes, availableBytes)
}

internal inline fun <T> storageResult(action: () -> T): T? = try { action() }
    catch (_: IOException) { null }
    catch (_: SecurityException) { null }
    catch (_: IllegalArgumentException) { null }
    catch (_: UnsupportedOperationException) { null }
    catch (_: SQLiteException) { null }
