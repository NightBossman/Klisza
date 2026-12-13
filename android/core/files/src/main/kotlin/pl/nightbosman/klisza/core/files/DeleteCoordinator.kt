package pl.nightbosman.klisza.core.files

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore.MediaColumns.GENERATION_MODIFIED
import android.provider.MediaStore.MediaColumns.IS_PENDING
import android.provider.MediaStore.MediaColumns.IS_TRASHED
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.nio.file.DirectoryNotEmptyException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import pl.nightbosman.klisza.core.data.AlbumRepository
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.data.MediaStoreAddress
import pl.nightbosman.klisza.core.data.ReceiptEntity
import pl.nightbosman.klisza.core.data.DeletionItem
import pl.nightbosman.klisza.core.data.TransferQueue
import pl.nightbosman.klisza.core.data.TransferQueueEntity
import pl.nightbosman.klisza.core.data.TrashEntity
import pl.nightbosman.klisza.core.data.TrashRepository
import pl.nightbosman.klisza.core.data.TrashSnapshot
import pl.nightbosman.klisza.core.data.TrashTile
import pl.nightbosman.klisza.core.model.FolderPolicy
import pl.nightbosman.klisza.core.model.DeleteWarningLevel
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.PRIVATE_ALBUM_PATH
import pl.nightbosman.klisza.core.model.TRASH_PATH
import pl.nightbosman.klisza.core.model.isTrashPath
import pl.nightbosman.klisza.core.model.trashPathFor
import pl.nightbosman.klisza.core.model.ThumbnailRequest
import pl.nightbosman.klisza.core.model.numberedFileName

data class TrashMoveResult(val moved: Int, val failed: Int, val undo: TrashUndo? = null)
class TrashUndo internal constructor(internal val paths: Map<String, String>) {
    val mediaIds: Set<String> get() = paths.keys
}
data class TrashUndoResult(val restored: Int, val failed: Int)
data class TrashDeleteResult(val deleted: Int, val failed: Int)
enum class DeleteTransferChoice { AFTER_RECEIPT, RECEIVED_ONLY, ANYWAY }
data class DeleteTransferReview(val warnings: List<DeletionItem>, val received: Set<String>, val unreceivedPrivateCount: Int)

@ConsistentCopyVisibility
data class AlbumDeletionPreview internal constructor(val album: AlbumEntity, val count: Int, val bytes: Long,
    val unreceived: Int, val hasOtherFiles: Boolean, val removesFolder: Boolean, val showHidden: Boolean,
    internal val targets: List<AlbumDeletionTarget>) {
    val mediaIds: Set<String> get() = targets.mapTo(linkedSetOf()) { it.mediaId }
}

data class AlbumDeletionResult(val moved: Int, val failed: Int, val stopped: Boolean, val resumable: Boolean,
    val keptFolder: Boolean, val undo: TrashUndo?)

class DeleteCoordinator internal constructor(context: Context, database: MediaIndex, private val storageMutex: Mutex,
    private val store: AlbumMediaStore) {
    private val dao = database.media()
    private val metadata = database.metadata()
    private val trash = TrashRepository(database)
    private val transfers = TransferQueue(database)
    private val albums = AlbumRepository(database)
    private val journal = AtomicFile(File(context.noBackupFilesDir, "trash-move.json"))
    private val albumJournal = AtomicFile(File(context.noBackupFilesDir, "album-delete.json"))
    private val trashPath = trashPathFor(context.packageName)
    private val verifiedManifests = HashMap<String, ManifestCheckState>()

    private data class ManifestCheckState(val stamp: Pair<Long, Long>?, val count: Int, val pathHash: Int)

    private inner class ManifestSession {
        private val loaded = HashMap<Pair<String, String>, Pair<TrashManifest, JSONObject>>()
        private val dirty = HashSet<Pair<String, String>>()

        fun entries(volume: String, directory: String): JSONObject =
            loaded.getOrPut(volume to directory) {
                val manifest = TrashManifest(store, volume, directory)
                manifest to manifest.read()
            }.second

        fun put(volume: String, directory: String, snapshot: TrashSnapshot, replace: Boolean = false) {
            val key = volume to directory
            val data = entries(volume, directory)
            val path = snapshot.entry.trashedPath
            if (replace || !data.has(path)) {
                data.put(path, TrashManifest.encode(snapshot))
                dirty.add(key)
            }
        }

        fun remove(volume: String, directory: String, trashedPath: String) {
            val key = volume to directory
            val data = entries(volume, directory)
            if (data.remove(trashedPath) != null) dirty.add(key)
        }

        suspend fun flush() {
            if (dirty.isEmpty()) return
            withContext(NonCancellable) {
                for (key in dirty) {
                    val (manifest, data) = loaded.getValue(key)
                    storageResult { manifest.write(data) }
                    verifiedManifests.remove(key.first)
                }
                dirty.clear()
            }
        }
    }

    fun observeTrash() = trash.observe()
    fun observeExpiry() = trash.observeExpiry()

    suspend fun <T> withTransferSource(read: suspend () -> T): T = storageMutex.withLock { read() }

    suspend fun nextTransferBatch(immediate: Boolean) = storageMutex.withLock {
        withContext(Dispatchers.IO) {
            storageResult { recover() }
            transfers.claimNextBatch(immediate)
        }
    }

    suspend fun reviewDeletion(ids: Set<String>, level: DeleteWarningLevel, privateUnlocked: () -> Boolean = { false })
        : DeleteTransferReview? = withContext(Dispatchers.IO) {
        storageResult {
            val items = ids.chunked(900).flatMap { dao.deletionItems(it) }.filter { !it.isPrivate || privateUnlocked() }
            val warnings = items.filter { entry ->
                entry.transferState != null || !entry.item.isOnPc && when (level) {
                    DeleteWarningLevel.OFF -> false
                    DeleteWarningLevel.ARCHIVED_ONLY -> entry.archived
                    DeleteWarningLevel.ALL -> true
                }
            }
            DeleteTransferReview(warnings, items.filter { it.item.isOnPc }.mapTo(linkedSetOf()) { it.item.mediaId },
                items.count { it.isPrivate && !it.item.isOnPc })
        }
    }

    suspend fun recordReceipt(queue: TransferQueue, item: TransferQueueEntity, receipt: ReceiptEntity) =
        storageMutex.withLock {
            withContext(Dispatchers.IO) {
                queue.recordReceipt(item, receipt) { released ->
                    val directory = indexedTrashDirectory(released.trashedPath) ?: throw IOException("Invalid trash path")
                    val snapshot = trash.snapshot(released) ?: throw IOException("Trash media is no longer indexed")
                    TrashManifest(store, snapshot.item.volumeName, directory).put(snapshot, replace = true)
                    verifiedManifests.remove(snapshot.item.volumeName)
                }
            }
        }

    suspend fun thumbnail(entry: TrashTile, privateUnlocked: () -> Boolean): ThumbnailRequest? = withContext(Dispatchers.IO) {
        if (indexedTrashDirectory(entry.trashedPath) == null || entry.isPrivate && !privateUnlocked())
            return@withContext null
        storageResult {
            val file = store.resolvePath(entry.volumeName, entry.trashedPath)
            if (!Files.isRegularFile(file, NOFOLLOW_LINKS)) return@storageResult null
            ThumbnailRequest(Uri.fromFile(file.toFile()).toString(), entry.mediaId, entry.trashedAtMs,
                entry.modifiedAtMs, entry.sizeBytes, mediaType = entry.mediaType)
        }
    }

    suspend fun moveToTrash(ids: Set<String>, retentionDays: Int?, dayMs: Long = TimeUnit.DAYS.toMillis(1),
        expectedItems: Map<String, GridMediaItem>? = null, choice: DeleteTransferChoice = DeleteTransferChoice.ANYWAY,
        privateUnlocked: () -> Boolean = { false }): TrashMoveResult =
        storageMutex.withLock {
            withContext(Dispatchers.IO) {
                if (!ready()) return@withContext TrashMoveResult(0, ids.size)
                val completed = mutableMapOf<String, String>()
                val now = System.currentTimeMillis()
                val expiresAt = retentionDays?.let { now + dayMs * it }
                val batchId = receiptBatch(choice)
                val manifests = ManifestSession()
                try {
                    for (id in ids) {
                        currentCoroutineContext().ensureActive()
                        val expected = expectedItems?.get(id)
                        if (expectedItems != null && expected == null) continue
                        val destination = storageResult {
                            trashItem(id, now, expiresAt, privateUnlocked, expected = expected, receiptBatchId = batchId,
                                requireReceipt = choice == DeleteTransferChoice.RECEIVED_ONLY, manifests = manifests)
                        }
                        if (destination != null) completed[id] = destination
                        if (journal.readRecord() != null) break
                    }
                } finally {
                    manifests.flush()
                }
                TrashMoveResult(completed.size, ids.size - completed.size, completed.takeIf { it.isNotEmpty() }?.let(::TrashUndo))
            }
        }

    suspend fun previewAlbumDeletion(albumId: String, showHidden: Boolean): AlbumDeletionPreview? =
        storageMutex.withLock { withContext(Dispatchers.IO) { storageResult { albumDeletionPreview(albumId, showHidden) } } }

    private suspend fun albumDeletionPreview(albumId: String, showHidden: Boolean): AlbumDeletionPreview? {
        if (!Environment.isExternalStorageManager()) return null
        val album = dao.observeAlbum(albumId, showHidden).first() ?: return null
        val items = dao.observeAlbumGrid(albumId, showHidden).first()
        val targets = items.map { AlbumDeletionTarget(it.mediaId, it.path, requireNotNull(it.mediaStoreId), it.generationModified) }
            .sortedBy { it.mediaId }
        val names = targets.mapTo(hashSetOf()) { it.path.substringAfterLast('/') }
        val hasOtherFiles = if (album.path.isEmpty()) true else {
            val folder = store.resolvePath(album.volumeName, album.path.trimEnd('/'))
            if (Files.notExists(folder, NOFOLLOW_LINKS)) {
                if (items.isNotEmpty() || !album.isDraft) return null
                false
            } else Files.newDirectoryStream(folder).use { entries ->
                entries.any {
                    val name = it.fileName.toString()
                    name !in names && (name != ".nomedia" || !Files.isRegularFile(it, NOFOLLOW_LINKS))
                }
            }
        }
        val removesFolder = !FolderPolicy.operations(album.folderClass).contentsOnly && !hasOtherFiles
        if (targets.isEmpty() && !removesFolder) return null
        val bytes = items.fold(0L) { total, item -> total + item.sizeBytes.coerceIn(0, Long.MAX_VALUE - total) }
        return AlbumDeletionPreview(album, items.size, bytes, items.count { !it.isOnPc }, hasOtherFiles, removesFolder,
            showHidden, targets)
    }

    suspend fun deleteAlbum(preview: AlbumDeletionPreview, retentionDays: Int?, dayMs: Long,
        stop: () -> Boolean, choice: DeleteTransferChoice = DeleteTransferChoice.ANYWAY,
        receivedIds: Set<String> = emptySet(),
        progress: (Int) -> Unit): AlbumDeletionResult? = storageMutex.withLock {
        withContext(Dispatchers.IO) {
            storageResult {
                if (!ready() || albumJournal.readRecord() != null) return@storageResult null
                val current = albumDeletionPreview(preview.album.albumId, preview.showHidden)
                if (current != preview) return@storageResult null
                val receivedOnly = choice == DeleteTransferChoice.RECEIVED_ONLY
                val targets = if (receivedOnly) preview.targets.filter {
                    it.mediaId in receivedIds && metadata.hasReceipt(it.mediaId)
                } else preview.targets
                if (receivedOnly && targets.isEmpty()) return@storageResult null
                val plan = PendingAlbumDeletion(preview.album.albumId, preview.album.volumeName, preview.album.path,
                    preview.removesFolder && !receivedOnly, targets, retentionDays?.let { it * dayMs }, receiptBatch(choice))
                albumJournal.writeRecord(plan.toJson())
                runAlbumDeletion(plan, stop, progress)
            }
        }
    }

    internal suspend fun recoverAlbumDeletion(): String? {
        val plan = albumJournal.readRecord()?.let(::PendingAlbumDeletion) ?: return null
        if (!Environment.isExternalStorageManager() || plan.volume !in store.volumes()) return plan.volume
        val result = storageResult {
            val batchId = plan.receiptBatchId?.let { transfers.writableHeldBatchId(it) }
            val restored = plan.copy(receiptBatchId = batchId)
            if (restored != plan) albumJournal.writeRecord(restored.toJson())
            runAlbumDeletion(restored, stop = { false }, progress = {})
        }
        return plan.volume.takeIf { result == null || result.resumable }
    }

    private suspend fun runAlbumDeletion(plan: PendingAlbumDeletion, stop: () -> Boolean,
        progress: (Int) -> Unit): AlbumDeletionResult {
        val moved = mutableMapOf<String, String>()
        var stopped = false
        val manifests = ManifestSession()
        try {
            for ((index, target) in plan.targets.withIndex()) {
                currentCoroutineContext().ensureActive()
                if (stop()) {
                    stopped = true
                    break
                }
                val existing = metadata.trash(target.mediaId)
                if (existing != null) {
                    if (existing.originalPath == target.path)
                        moved[target.mediaId] = existing.trashedPath
                } else {
                    val item = dao.item(target.mediaId)
                    if (item != null && !item.isPrivate && item.albumId == plan.albumId && item.volumeName == plan.volume &&
                        item.path == target.path && item.mediaStoreId == target.storeId && item.generationModified == target.generation) {
                        val now = System.currentTimeMillis()
                        val destination = storageResult {
                            trashItem(item.mediaId, now, plan.retentionMs?.let { now + it }, { false }, albumDeletion = true,
                                receiptBatchId = plan.receiptBatchId, manifests = manifests)
                        }
                        if (destination != null) moved[item.mediaId] = destination
                    }
                }
                progress(index + 1)
                if (journal.readRecord() != null) break
            }
        } finally {
            manifests.flush()
        }
        currentCoroutineContext().ensureActive()
        stopped = stopped || stop()
        val resumable = !stopped && (journal.readRecord() != null || plan.volume !in store.volumes())
        val failed = plan.targets.size - moved.size
        var keptFolder = false
        if (!resumable) {
            if (!stopped && failed == 0 && plan.removeFolder) {
                keptFolder = storageResult {
                    if (dao.album(plan.albumId)?.path != plan.path) return@storageResult false
                    val folder = store.resolvePath(plan.volume, plan.path.trimEnd('/'))
                    albums.removeEmptyFolder(plan.volume, plan.path, explicit = true) {
                        Files.notExists(folder, NOFOLLOW_LINKS) || store.deletes.removeEmptyFolder(folder)
                    }
                } != true
            }
            albumJournal.delete()
        }
        return AlbumDeletionResult(moved.size, failed, stopped, resumable, keptFolder,
            moved.takeIf { it.isNotEmpty() }?.let(::TrashUndo))
    }

    suspend fun undo(undo: TrashUndo, privateUnlocked: () -> Boolean = { false }): TrashUndoResult =
        restore(undo.paths, privateUnlocked)

    suspend fun restore(ids: Set<String>, privateUnlocked: () -> Boolean = { false }): TrashUndoResult =
        restore(ids.associateWith { null }, privateUnlocked)

    suspend fun deletePermanently(confirmed: List<TrashTile>, privateUnlocked: () -> Boolean = { false }): TrashDeleteResult =
        storageMutex.withLock {
            withContext(Dispatchers.IO) {
                val targets = confirmed.distinctBy { it.mediaId }
                if (!ready()) return@withContext TrashDeleteResult(0, targets.size)
                val byFolder = targets.mapNotNull { tile ->
                    val directory = indexedTrashDirectory(tile.trashedPath) ?: return@mapNotNull null
                    val entry = metadata.trash(tile.mediaId)?.takeIf {
                        it.trashedPath == tile.trashedPath && it.trashedAtMs == tile.trashedAtMs
                    }
                        ?: return@mapNotNull null
                    if (!tile.needsTransferWarning && !metadata.hasReceipt(tile.mediaId) &&
                        (entry.isExpiryHeld || metadata.wasDirectedToCiemnia(tile.mediaId))) return@mapNotNull null
                    val item = dao.item(tile.mediaId) ?: return@mapNotNull null
                    if (item.volumeName != tile.volumeName || item.isPrivate != tile.isPrivate) return@mapNotNull null
                    (item.volumeName to directory) to entry
                }.groupBy({ it.first }, { it.second })
                val now = System.currentTimeMillis()
                var deleted = 0
                for ((folder, entries) in byFolder) {
                    deleted += storageResult {
                        purgeOnVolume(folder.first, folder.second, entries, now, automatic = false, privateUnlocked)
                    } ?: 0
                }
                TrashDeleteResult(deleted, targets.size - deleted)
            }
        }

    suspend fun expire(trashedBy: Long, now: Long): Boolean = storageMutex.withLock {
        withContext(Dispatchers.IO) {
            if (!ready()) return@withContext false
            var complete = true
            for (volume in store.volumes()) {
                val due = trash.entries(volume).filter {
                    !it.isExpiryHeld && (it.retentionStartedAtMs ?: it.trashedAtMs) <= trashedBy &&
                        TrashManifest.isTrashMediaPath(it.trashedPath, trashPath)
                }
                if (due.isNotEmpty() && storageResult {
                        purgeOnVolume(volume, trashPath, due, now, automatic = true) } != due.size) complete = false
            }
            complete
        }
    }

    private suspend fun purgeOnVolume(volume: String, directory: String, targets: List<TrashEntity>, now: Long,
        automatic: Boolean, privateUnlocked: () -> Boolean = { false }): Int {
        if (volume !in store.volumes()) return 0
        val manifest = TrashManifest(store, volume, directory)
        val entries = manifest.read()
        val folder = store.resolvePath(volume, directory.trimEnd('/'))
        if (!Files.isDirectory(folder, NOFOLLOW_LINKS)) return 0
        val removed = mutableListOf<TrashEntity>()
        var manifestChanged = false
        try {
            for (entry in targets) {
                currentCoroutineContext().ensureActive()
                val gone = storageResult {
                    val path = store.resolvePath(volume, entry.trashedPath)
                    val item = dao.item(entry.mediaId) ?: return@storageResult false
                    if (metadata.trash(entry.mediaId) != entry || (automatic && entry.isExpiryHeld)) return@storageResult false
                    if (!automatic && item.isPrivate && !privateUnlocked()) return@storageResult false
                    Files.notExists(path, NOFOLLOW_LINKS) ||
                        (Files.isRegularFile(path, NOFOLLOW_LINKS) && Files.size(path) == item.sizeBytes &&
                            store.deletes.removePrivateFile(path))
                }
                if (gone == true) {
                    removed += entry
                    if (entries.remove(entry.trashedPath) != null) manifestChanged = true
                }
            }
        } finally {
            withContext(NonCancellable) {
                if (manifestChanged) {
                    manifest.write(entries)
                    verifiedManifests.remove(volume)
                }
                trash.recordPermanentDeletion(removed, now, automatic)
            }
        }
        return removed.size
    }

    private suspend fun restore(paths: Map<String, String?>, privateUnlocked: () -> Boolean): TrashUndoResult = storageMutex.withLock {
        withContext(Dispatchers.IO) {
            if (!ready()) return@withContext TrashUndoResult(0, paths.size)
            var restored = 0
            val manifests = ManifestSession()
            val dirCache = HashMap<Path, MutableMap<String, Path>>()
            try {
                for ((id, path) in paths) {
                    currentCoroutineContext().ensureActive()
                    val entry = metadata.trash(id)?.takeIf { path == null || it.trashedPath == path } ?: continue
                    if (storageResult { restoreItem(entry, privateUnlocked, manifests, dirCache) } == true) restored++
                    if (journal.readRecord() != null) break
                }
            } finally {
                manifests.flush()
            }
            TrashUndoResult(restored, paths.size - restored)
        }
    }

    private suspend fun ready() = Environment.isExternalStorageManager() && storageResult { recover() == null } == true

    private fun indexedTrashDirectory(path: String): String? = when {
        TrashManifest.isTrashMediaPath(path, trashPath) -> trashPath
        TrashManifest.isTrashMediaPath(path, TRASH_PATH) -> TRASH_PATH
        else -> null
    }

    private fun receiptBatch(choice: DeleteTransferChoice) =
        if (choice == DeleteTransferChoice.AFTER_RECEIPT) UUID.randomUUID().toString() else null

    private suspend fun trashItem(id: String, now: Long, expiresAt: Long?, privateUnlocked: () -> Boolean,
        albumDeletion: Boolean = false, expected: GridMediaItem? = null, receiptBatchId: String? = null,
        requireReceipt: Boolean = false, manifests: ManifestSession? = null): String? {
        // A detached volume marks its index rows missing before it can be mounted and checked again.
        val item = dao.item(id)?.takeUnless { it.isMissing && !albumDeletion } ?: return null
        if (expected != null && (item.volumeName != expected.volumeName || item.mediaStoreId != expected.mediaStoreId ||
                item.path != expected.path || item.generationModified != expected.generationModified ||
                item.modifiedAtMs != expected.modifiedAtMs || item.sizeBytes != expected.sizeBytes)) return null
        if (metadata.trash(id) != null || isTrashPath(item.path)) return null
        val source = store.resolvePath(item.volumeName, item.path)
        if (!Files.isRegularFile(source, NOFOLLOW_LINKS)) return null
        if (item.isPrivate) {
            if (!item.path.startsWith(PRIVATE_ALBUM_PATH) || !privateUnlocked()) return null
        } else {
            if (item.mediaStoreId == null) return null
            val row = store.row(store.sourceUri(item)) ?: return null
            if (row.pending || row.path != item.path || row.generation != item.generationModified ||
                row.diskPath?.let { File(it).canonicalFile.toPath() } != source || row.size != Files.size(source)) return null
        }
        val extension = item.displayName.substringAfterLast('.', "").takeIf { it.length in 1..12 && it.all(Char::isLetterOrDigit) }
        val targetPath = trashPath + UUID.randomUUID() + extension?.let { ".$it" }.orEmpty()
        val target = store.resolvePath(item.volumeName, targetPath)
        store.markHidden(target.parent)
        val received = (requireReceipt || receiptBatchId != null) && metadata.hasReceipt(id)
        if (requireReceipt && !received) return null
        val move = TrashMove(id, item.volumeName, item.path, targetPath, now, expiresAt, removeEmptyFolder = !albumDeletion,
            receiptBatchId = receiptBatchId.takeUnless { received })
        writeManifestEntry(move, item, manifests)
        if (item.isPrivate && !privateUnlocked()) return null
        return targetPath.takeIf { relocate(move, source, target, manifests) && metadata.trash(id)?.trashedPath == targetPath }
    }

    private suspend fun restoreItem(entry: TrashEntity, privateUnlocked: () -> Boolean,
        manifests: ManifestSession, dirCache: MutableMap<Path, MutableMap<String, Path>>): Boolean {
        val item = dao.item(entry.mediaId) ?: return false
        val directory = indexedTrashDirectory(entry.trashedPath) ?: return false
        if (item.isPrivate &&
            (!entry.originalPath.startsWith(PRIVATE_ALBUM_PATH) || !privateUnlocked())) return false
        val source = store.resolvePath(item.volumeName, entry.trashedPath)
        if (!Files.isRegularFile(source, NOFOLLOW_LINKS)) return false
        manifests.entries(item.volumeName, directory)
        val original = store.resolvePath(item.volumeName, entry.originalPath)
        val folder = original.parent
        if (item.isPrivate) store.markHidden(folder) else Files.createDirectories(folder)
        val target = restoreTarget(source, original, dirCache) ?: return false
        val targetPath = entry.originalPath.removeSuffix(original.fileName.toString()) + target.fileName
        if (item.isPrivate && !privateUnlocked()) return false
        return relocate(TrashMove(item.mediaId, item.volumeName, entry.trashedPath, targetPath), source, target, manifests) &&
            metadata.trash(item.mediaId) == null
    }

    private suspend fun restoreTarget(source: Path, original: Path,
        dirCache: MutableMap<Path, MutableMap<String, Path>>): Path? {
        val names = dirCache.getOrPut(original.parent) {
            Files.newDirectoryStream(original.parent).use { entries ->
                entries.associateByTo(HashMap()) { it.fileName.toString().lowercase() }
            }
        }
        val name = original.fileName.toString()
        val occupied = names[name.lowercase()]
        if (occupied == null) {
            names[name.lowercase()] = original
            return original
        }
        if (Files.isRegularFile(occupied, NOFOLLOW_LINKS) && Files.size(occupied) == Files.size(source)) {
            val coroutine = currentCoroutineContext()
            val existing = store.hash(Uri.fromFile(occupied.toFile()), coroutine::ensureActive)
            if (existing != null && existing == store.hash(Uri.fromFile(source.toFile()), coroutine::ensureActive)) return null
        }
        var suffix = 2
        var candidate = numberedFileName(name, suffix++)
        while (candidate.lowercase() in names) candidate = numberedFileName(name, suffix++)
        val chosen = original.resolveSibling(candidate)
        names[candidate.lowercase()] = chosen
        return chosen
    }

    private suspend fun relocate(move: TrashMove, source: Path, target: Path,
        manifests: ManifestSession? = null): Boolean = withContext(NonCancellable) {
        journal.writeRecord(move.toJson())
        try {
            Files.move(source, target)
        } catch (error: IOException) {
            if (Files.isRegularFile(source, NOFOLLOW_LINKS) &&
                (error is FileAlreadyExistsException || Files.notExists(target, NOFOLLOW_LINKS))) journal.delete()
            throw error
        }
        recoverWith(manifests) == null
    }

    internal suspend fun recover(): String? = recoverWith(null)

    private suspend fun recoverWith(manifests: ManifestSession?): String? {
        val move = journal.readRecord()?.let(::TrashMove) ?: return null
        val complete = storageResult {
            if (!Environment.isExternalStorageManager() || move.volume !in store.volumes()) return@storageResult false
            val source = store.resolvePath(move.volume, move.source)
            val target = store.resolvePath(move.volume, move.target)
            if (Files.isRegularFile(source, NOFOLLOW_LINKS)) return@storageResult Files.notExists(target, NOFOLLOW_LINKS)
            if (!Files.notExists(source, NOFOLLOW_LINKS) || !Files.isRegularFile(target, NOFOLLOW_LINKS)) return@storageResult false
            val item = dao.item(move.mediaId) ?: return@storageResult false
            if (move.trashedAt != null) finishTrashMove(move, item, source, manifests)
            else finishRestore(move, item, target, manifests)
        }
        if (complete != true) return move.volume
        journal.delete()
        return null
    }

    internal suspend fun recoverManifests(blockedVolume: String?) {
        if (!Environment.isExternalStorageManager()) return
        for (volume in store.volumes().filterNot { it == blockedVolume }) storageResult {
            val manifest = TrashManifest(store, volume, trashPath)
            val stamp = manifest.stamp()
            val indexed = trash.entries(volume)
            if (stamp == null && indexed.isEmpty()) {
                verifiedManifests[volume] = ManifestCheckState(null, 0, 0)
                return@storageResult
            }
            var pathHash = 0
            for (entry in indexed) pathHash = pathHash xor entry.trashedPath.hashCode()
            val currentState = ManifestCheckState(stamp, indexed.size, pathHash)
            if (verifiedManifests[volume] == currentState) return@storageResult
            val entries = manifest.read()
            val indexedPaths = indexed.mapTo(hashSetOf()) { it.trashedPath }
            val recovered = entries.keys().asSequence().filterNot { it in indexedPaths }
                .mapNotNull { path -> manifest.decode(entries, path) }.toList()
            if (recovered.isNotEmpty()) trash.importMissing(recovered)
            var changed = false
            for (entry in indexed) {
                if (!entries.has(entry.trashedPath) && manifest.hasFile(entry.trashedPath)) {
                    val snapshot = trash.snapshot(entry) ?: continue
                    entries.put(entry.trashedPath, TrashManifest.encode(snapshot))
                    changed = true
                }
            }
            if (changed) manifest.write(entries)
            if (recovered.isEmpty()) {
                verifiedManifests[volume] = ManifestCheckState(manifest.stamp(), indexed.size, pathHash)
            } else {
                verifiedManifests.remove(volume)
            }
        }
    }

    private suspend fun finishTrashMove(move: TrashMove, item: MediaItemEntity, source: Path,
        manifests: ManifestSession?): Boolean {
        val entry = writeManifestEntry(move, item, manifests)
        if (!trash.recordMove(entry, move.receiptBatchId)) return false
        if (!item.isPrivate) {
            store.scan(source)
            if (move.removeEmptyFolder) storageResult {
                val folder = FolderPolicy.normalize(move.source.substringBeforeLast('/', ""))
                albums.removeEmptyFolder(move.volume, folder) { store.deletes.removeEmptyFolder(source.parent) }
            }
        }
        return true
    }

    private suspend fun writeManifestEntry(move: TrashMove, item: MediaItemEntity,
        manifests: ManifestSession? = null): TrashEntity {
        val directory = indexedTrashDirectory(move.target) ?: throw IOException("Invalid trash path")
        val entry = metadata.trash(item.mediaId)?.takeIf { it.trashedPath == move.target }
            ?: TrashEntity(item.mediaId, item.albumId, move.source, item.displayName, move.target,
                requireNotNull(move.trashedAt), move.expiresAt, isExpiryHeld = move.receiptBatchId != null)
        val snapshot = trash.snapshot(entry) ?: throw IOException("Trash media is no longer indexed")
        if (manifests != null) {
            manifests.put(move.volume, directory, snapshot)
        } else {
            TrashManifest(store, move.volume, directory).put(snapshot)
            verifiedManifests.remove(move.volume)
        }
        return entry
    }

    private suspend fun finishRestore(move: TrashMove, item: MediaItemEntity, target: Path,
        manifests: ManifestSession?): Boolean {
        val directory = indexedTrashDirectory(move.source) ?: return false
        val entry = metadata.trash(item.mediaId)
        if (entry == null) {
            if (item.path != move.target) return false
            if (manifests != null) manifests.remove(move.volume, directory, move.source)
            else {
                TrashManifest(store, move.volume, directory).remove(move.source)
                verifiedManifests.remove(move.volume)
            }
            return true
        }
        if (entry.trashedPath != move.source) return false
        val address = if (item.isPrivate) null else {
            val uri = store.scan(target, item.mimeType) ?: return false
            val row = store.row(uri)?.takeIf { !it.pending && it.path == move.target } ?: return false
            MediaStoreAddress(ContentUris.parseId(uri), row.generation)
        }
        if (!trash.recordRestore(entry, move.target, address)) return false
        if (manifests != null) manifests.remove(move.volume, directory, move.source)
        else {
            TrashManifest(store, move.volume, directory).remove(move.source)
            verifiedManifests.remove(move.volume)
        }
        return true
    }

    private data class TrashMove(val mediaId: String, val volume: String, val source: String, val target: String,
        val trashedAt: Long? = null, val expiresAt: Long? = null, val removeEmptyFolder: Boolean = true,
        val receiptBatchId: String? = null) {
        constructor(data: JSONObject) : this(data.getString("id"), data.getString("volume"), data.getString("source"),
            data.getString("target"), data.getLong("trashedAt").takeUnless { it == 0L },
            data.getLong("expiresAt").takeUnless { it == 0L }, data.optBoolean("removeEmptyFolder", true),
            data.optString("receiptBatchId").takeIf { it.isNotEmpty() })

        fun toJson(): JSONObject = JSONObject().put("id", mediaId).put("volume", volume)
            .put("source", source).put("target", target).put("trashedAt", trashedAt ?: 0L).put("expiresAt", expiresAt ?: 0L)
            .put("removeEmptyFolder", removeEmptyFolder).put("receiptBatchId", receiptBatchId)
    }

    internal class Storage(private val resolver: ContentResolver) {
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
}
