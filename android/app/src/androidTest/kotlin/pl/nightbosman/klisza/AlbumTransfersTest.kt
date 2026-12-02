package pl.nightbosman.klisza

import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.DocumentsContract
import android.provider.MediaStore.MediaColumns.*
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import pl.nightbosman.klisza.ciemnia.CiemniaQueueSender
import pl.nightbosman.klisza.ciemnia.TransferNotifications
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.files.AlbumTransferResult
import pl.nightbosman.klisza.core.files.AlbumTransfers
import pl.nightbosman.klisza.core.files.AlbumUndoResult
import pl.nightbosman.klisza.core.files.CreateAlbumResult
import pl.nightbosman.klisza.core.files.DeleteTransferChoice
import pl.nightbosman.klisza.core.files.RenameResult
import pl.nightbosman.klisza.core.files.TransferMediaReader
import pl.nightbosman.klisza.core.files.TrashDeleteResult
import pl.nightbosman.klisza.core.files.TrashUndoResult
import pl.nightbosman.klisza.core.model.FolderClass
import pl.nightbosman.klisza.core.model.DeleteWarningLevel
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.core.model.HideScope
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.MediaStoreRecord
import pl.nightbosman.klisza.core.model.PRIVATE_ALBUM_PATH
import pl.nightbosman.klisza.core.model.trashPathFor
import pl.nightbosman.klisza.core.model.ReceiptVia
import pl.nightbosman.klisza.core.model.TransferState
import pl.nightbosman.klisza.viewer.readExternalMedia

class AlbumTransfersTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val resolver = context.contentResolver
    private val databaseName = "album-transfer-${UUID.randomUUID()}.db"
    private val db = MediaIndex.open(context, databaseName)
    private val transfers = AlbumTransfers(context, db, Mutex())
    private val primary = MediaStore.VOLUME_EXTERNAL_PRIMARY
    private val source = AlbumEntity("source", primary, "Pictures/Klisza-E2-source/", "Source")
    private val target = AlbumEntity("target", primary, "Pictures/Klisza-E2-target/", "Target")
    private val cleanups = linkedSetOf(source, target)
    private val date = 1_600_000_042_000L

    @Test fun missingSourceFailsOnlyTheAffectedEntryEvenInManualQueue() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val folder = source.copy(path = "Pictures/KliszaTest-${UUID.randomUUID()}/")
        cleanups += folder
        val removedUri = add(folder, "removed.jpg", "large.jpg")
        val removed = index(folder, removedUri, "removed")
        val present = index(folder, add(folder, "present.jpg", "large.jpg"), "present")
        val queue = TransferQueue(db)
        queue.enqueue(listOf(removed.mediaId, present.mediaId))
        val batch = requireNotNull(queue.nextBatch())
        assertNull(queue.nextBatch(immediate = false))
        assertEquals(1, resolver.delete(removedUri, null, null))
        db.media().markMissing(primary, listOf(requireNotNull(removed.mediaStoreId), requireNotNull(present.mediaStoreId)))
        val sender = CiemniaQueueSender(queue, TransferMediaReader(context), transfers.deleteCoordinator,
            TransferNotifications(context), context.getString(R.string.albums_private), context.getString(R.string.ciemnia_root_album))
        assertEquals(emptySet<String>(), sender.failMissingSources(setOf("not-mounted")))
        assertEquals(setOf(batch.batchId), sender.failMissingSources(setOf(primary)))
        val (failed, stillQueued) = queue.transfers(batch.batchId)
        assertEquals(TransferState.FAILED, failed.state)
        assertEquals("E-F1", failed.errorCode)
        assertEquals(TransferState.QUEUED, stillQueued.state)
        assertEquals(emptySet<String>(), sender.failMissingSources(setOf(primary)))
        assertEquals(1, queue.eventLog.first().count { it.errorCode == "E-F1" })
    }

    @Test fun transferReviewAndHeldTrashKeepTheOriginalQueueAndStartRetentionAtReceipt() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val folder = source.copy(path = "Pictures/KliszaTest-${UUID.randomUUID()}/", folderClass = FolderClass.OWN)
        cleanups += folder
        val items = (1..4).map { number ->
            val uri = add(folder, "$number.jpg", "large.jpg")
            index(folder, uri, "item-$number").copy(generationModified = column(uri, GENERATION_MODIFIED).toLong())
        }
        val (queued, received, firstNew, secondNew) = items
        val ids = items.mapTo(linkedSetOf()) { it.mediaId }
        db.media().putAlbum(folder.copy(archiveToCiemnia = true))
        db.media().putItems(items)
        val queue = TransferQueue(db)
        assertEquals(EnqueueResult.Added(1), queue.enqueue(listOf(queued.mediaId)))
        val oldBatch = requireNotNull(queue.nextBatch())
        val oldTransfer = queue.transfers(oldBatch.batchId).single()
        db.metadata().putReceipt(ReceiptEntity("previous", received.mediaId, "previous-file", "receiver",
            "0".repeat(64), "previous.jpg", ReceiptVia.UPLOAD, date))
        val coordinator = transfers.deleteCoordinator
        val off = requireNotNull(coordinator.reviewDeletion(ids, DeleteWarningLevel.OFF))
        assertEquals(listOf(queued.mediaId), off.warnings.map { it.item.mediaId })
        assertEquals(setOf(received.mediaId), off.received)
        assertEquals(3, requireNotNull(coordinator.reviewDeletion(ids, DeleteWarningLevel.ARCHIVED_ONLY)).warnings.size)
        db.media().putAlbum(folder)
        assertEquals(1, requireNotNull(coordinator.reviewDeletion(ids, DeleteWarningLevel.ARCHIVED_ONLY)).warnings.size)
        assertEquals(3, requireNotNull(coordinator.reviewDeletion(ids, DeleteWarningLevel.ALL)).warnings.size)
        try {
            val onlyReceived = coordinator.moveToTrash(off.received, 1, choice = DeleteTransferChoice.RECEIVED_ONLY)
            assertEquals(1, onlyReceived.moved)
            assertFalse(requireNotNull(db.metadata().trash(received.mediaId)).isExpiryHeld)
            assertEquals(TrashUndoResult(1, 0), coordinator.undo(requireNotNull(onlyReceived.undo)))
            val remaining = ids - received.mediaId
            assertEquals(3, coordinator.moveToTrash(remaining, 1, choice = DeleteTransferChoice.AFTER_RECEIPT).moved)
            assertEquals(oldTransfer.fileId, queue.transfers(oldBatch.batchId).single().fileId)
            val newFiles = queue.hubBatches.first().single { it.batch.batchId != oldBatch.batchId }.let {
                queue.transfers(it.batch.batchId)
            }
            assertEquals(setOf(firstNew.mediaId, secondNew.mediaId), newFiles.map { it.mediaId }.toSet())
            val held = requireNotNull(db.metadata().trash(queued.mediaId))
            assertTrue(held.isExpiryHeld)
            db.media().markMissing(primary, listOf(requireNotNull(queued.mediaStoreId)))
            assertEquals(held.trashedPath, queue.source(queued.mediaId)?.trash?.trashedPath)
            val cutoff = System.currentTimeMillis() + 1_000
            assertTrue(coordinator.expire(cutoff, cutoff))
            assertTrue(requireNotNull(db.metadata().trash(queued.mediaId)).isExpiryHeld)
            coordinator.recordReceipt(queue, oldTransfer, ReceiptEntity("accepted", queued.mediaId, oldTransfer.fileId,
                "receiver", "0".repeat(64), "accepted.jpg", ReceiptVia.UPLOAD, date))
            val released = requireNotNull(db.metadata().trash(queued.mediaId))
            assertEquals(held.trashedAtMs, released.trashedAtMs)
            assertFalse(released.isExpiryHeld)
            assertTrue(requireNotNull(released.retentionStartedAtMs) >= held.trashedAtMs)
            assertEquals(TransferState.RECEIVED, queue.transfers(oldBatch.batchId).single().state)
        } finally {
            coordinator.restore(ids)
        }
    }

    @Test fun trashUpdatesCoverAndEventAndUndoRecreatesTheOwnAlbum() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val folder = source.copy(path = "Pictures/KliszaTest-${UUID.randomUUID()}/", folderClass = FolderClass.OWN)
        cleanups += folder
        val originalUri = add(folder, "photo.webp", "animated.webp")
        val otherUri = add(folder, "other.jpg", "large.jpg")
        val expected = bytes(originalUri)
        val original = index(folder, originalUri, "first").copy(generationModified = column(originalUri, GENERATION_MODIFIED).toLong())
        val other = index(folder, otherUri, "second").copy(generationModified = column(otherUri, GENERATION_MODIFIED).toLong())
        val root = requireNotNull(context.getSystemService(StorageManager::class.java).primaryStorageVolume.directory)
        val coordinator = transfers.deleteCoordinator
        val dao = db.media()
        val favorite = FavoriteEntity(original.mediaId, date)
        dao.putItems(listOf(original, other))
        db.metadata().putFavorite(favorite)
        assertEquals(1, dao.setAlbumCover(original.mediaId))
        val trashFiles = mutableListOf<File>()
        try {
            val suggestion = requireNotNull(db.media().observeStatsItem(original.mediaId, false).first()).item
            val changed = suggestion.copy(generationModified = suggestion.generationModified + 1)
            assertEquals(0, coordinator.moveToTrash(setOf(original.mediaId), 30,
                expectedItems = mapOf(original.mediaId to changed)).moved)
            val first = coordinator.moveToTrash(setOf(original.mediaId, "missing"), 30,
                expectedItems = mapOf(original.mediaId to suggestion))
            assertEquals(1, first.moved)
            assertEquals(1, first.failed)
            val entry = requireNotNull(db.metadata().trash(original.mediaId))
            val trashed = File(root, entry.trashedPath).also { trashFiles += it }
            assertTrue(entry.trashedPath.startsWith(trashPathFor(context.packageName)))
            assertTrue(File(trashed.parentFile, ".nomedia").isFile)
            assertArrayEquals(expected, trashed.readBytes())
            assertEquals(original.modifiedAtMs, trashed.lastModified())
            assertFalse(File(root, original.path).exists())
            val card = dao.observeAlbumCards(false).first().single()
            assertEquals(other.mediaId, card.cover?.mediaId)
            assertEquals(listOf("MEDIA_TRASHED"), db.metadata().events().map { it.type })

            val second = coordinator.moveToTrash(setOf(other.mediaId), null)
            assertEquals(1, second.moved)
            trashFiles += File(root, requireNotNull(db.metadata().trash(other.mediaId)).trashedPath)
            assertFalse(File(root, folder.path).exists())
            assertNotNull(dao.album(folder.albumId)?.missingSinceMs)
            assertTrue(dao.observePhotos().first().isEmpty())

            assertEquals(TrashUndoResult(1, 0), coordinator.undo(requireNotNull(first.undo)))
            val restored = requireNotNull(dao.item(original.mediaId))
            assertEquals(original.path, restored.path)
            assertEquals(original.takenAt, restored.takenAt)
            assertEquals(original.albumId, restored.albumId)
            assertEquals(original.modifiedAtMs, File(root, restored.path).lastModified())
            assertArrayEquals(expected, bytes(entries(folder).getValue(original.displayName)))
            assertEquals(favorite, db.metadata().favorite(original.mediaId))
            assertNull(dao.album(folder.albumId)?.missingSinceMs)
            assertFalse(trashed.exists())
            assertEquals(TrashUndoResult(1, 0), coordinator.undo(requireNotNull(second.undo)))
        } finally {
            trashFiles.forEach { it.delete() }
        }
    }

    @Test fun automaticExpiryRemovesFilesAndManifestButKeepsHeldItems() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val folder = source.copy(path = "Pictures/KliszaTest-${UUID.randomUUID()}/")
        cleanups += folder
        val items = listOf("expired", "held").map { id ->
            val uri = add(folder, "$id.webp", "animated.webp")
            index(folder, uri, id).copy(generationModified = column(uri, GENERATION_MODIFIED).toLong())
        }
        db.media().putItems(items)
        val deletes = transfers.deleteCoordinator
        val metadata = db.metadata()
        val root = requireNotNull(context.getSystemService(StorageManager::class.java).primaryStorageVolume.directory)
        val manifest = File(root, "${trashPathFor(context.packageName)}trash-manifest.json")
        val move = deletes.moveToTrash(items.mapTo(linkedSetOf()) { it.mediaId }, 30)
        assertEquals(2, move.moved)
        val expired = requireNotNull(metadata.trash("expired"))
        val held = requireNotNull(metadata.trash("held")).copy(isExpiryHeld = true)
        metadata.putTrash(held)
        try {
            assertTrue(deletes.expire(expired.trashedAtMs - 1, expired.trashedAtMs))
            assertTrue(File(root, expired.trashedPath).isFile)
            assertTrue(deletes.expire(expired.trashedAtMs, expired.trashedAtMs + 1))
            assertTrue(deletes.expire(expired.trashedAtMs, expired.trashedAtMs + 2))
            assertFalse(File(root, expired.trashedPath).exists())
            assertNull(metadata.trash("expired"))
            assertTrue(requireNotNull(db.media().item("expired")).isMissing)
            assertTrue(File(root, held.trashedPath).isFile)
            assertEquals(held, metadata.trash("held"))
            val manifestEntries = JSONObject(manifest.readText()).getJSONObject("entries")
            assertFalse(manifestEntries.has(expired.trashedPath))
            assertTrue(manifestEntries.has(held.trashedPath))
            assertEquals(1, metadata.events().count { it.type == "TRASH_EXPIRED" })
        } finally {
            deletes.restore(setOf("expired", "held"))
        }
    }

    @Test fun manualDeletionRequiresTheConfirmedTrashEntryAndPrivateUnlock() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val folder = source.copy(path = "Pictures/KliszaTest-${UUID.randomUUID()}/")
        cleanups += folder
        val uri = add(folder, "private.webp", "animated.webp")
        val item = index(folder, uri, "permanent").copy(generationModified = column(uri, GENERATION_MODIFIED).toLong())
        db.media().putItems(listOf(item))
        assertEquals(1, transfers.privateAlbum.add(setOf(item.mediaId)).completed)
        val deletes = transfers.deleteCoordinator
        try {
            assertEquals(1, deletes.moveToTrash(setOf(item.mediaId), null) { true }.moved)
            val first = deletes.observeTrash().first().single()
            assertEquals(TrashDeleteResult(0, 1), deletes.deletePermanently(listOf(first)))
            assertEquals(TrashUndoResult(1, 0), deletes.restore(setOf(item.mediaId)) { true })
            assertEquals(1, deletes.moveToTrash(setOf(item.mediaId), null) { true }.moved)
            val current = deletes.observeTrash().first().single()
            val metadata = db.metadata()
            metadata.putTrash(requireNotNull(metadata.trash(item.mediaId)).copy(isExpiryHeld = true))
            assertEquals(TrashDeleteResult(0, 1), deletes.deletePermanently(listOf(first)) { true })
            val root = requireNotNull(context.getSystemService(StorageManager::class.java).primaryStorageVolume.directory)
            val file = File(root, current.trashedPath)
            val manifest = File(file.parentFile, "trash-manifest.json")
            assertTrue(file.isFile)
            assertEquals(TrashDeleteResult(0, 1), deletes.deletePermanently(listOf(current)) { true })
            val warned = deletes.observeTrash().first().single()
            assertEquals(TrashDeleteResult(1, 0), deletes.deletePermanently(listOf(warned)) { true })
            assertFalse(file.exists())
            assertFalse(JSONObject(manifest.readText()).getJSONObject("entries").has(current.trashedPath))
            assertTrue(deletes.observeTrash().first().isEmpty())
            assertTrue(requireNotNull(db.media().item(item.mediaId)).isMissing)
            assertEquals(1, metadata.events().count { it.type == "TRASH_DELETED" })
        } finally {
            deletes.restore(setOf(item.mediaId)) { true }
            val remaining = requireNotNull(db.media().item(item.mediaId))
            val root = requireNotNull(context.getSystemService(StorageManager::class.java).primaryStorageVolume.directory)
            val privateFile = File(root, remaining.path)
            privateFile.delete()
            File(privateFile.parentFile, ".nomedia").delete()
            privateFile.parentFile?.delete()
        }
    }

    @Test fun albumDeletionKeepsSystemFoldersAndUnlistedFilesAndAllowsUndo() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val deletes = transfers.deleteCoordinator
        val root = requireNotNull(context.getSystemService(StorageManager::class.java).primaryStorageVolume.directory)
        for (folderClass in listOf(FolderClass.SYSTEM, FolderClass.APP, FolderClass.OWN, FolderClass.UNKNOWN)) {
            val folder = source.copy(albumId = folderClass.name, path = "Pictures/KliszaTest-${UUID.randomUUID()}/", folderClass = folderClass)
            cleanups += folder
            val item = albumDeletionItem(folder, folder.albumId)
            val directory = File(root, folder.path)
            val extra = File(directory, "notes.txt")
            if (folderClass == FolderClass.OWN) extra.writeText("Klisza test")
            try {
                val plan = requireNotNull(deletes.previewAlbumDeletion(folder.albumId, false))
                assertEquals(1, plan.count)
                assertEquals(item.sizeBytes, plan.bytes)
                assertEquals(1, plan.unreceived)
                assertEquals(folderClass == FolderClass.OWN, plan.hasOtherFiles)
                assertEquals(folderClass == FolderClass.UNKNOWN, plan.removesFolder)
                val result = requireNotNull(deletes.deleteAlbum(plan, 30, 86_400_000, { false }) {})
                assertEquals(1, result.moved)
                assertEquals(plan.removesFolder, !directory.exists())
                if (folderClass == FolderClass.OWN) assertEquals("Klisza test", extra.readText())
                assertEquals(TrashUndoResult(1, 0), deletes.undo(requireNotNull(result.undo)))
                assertTrue(File(root, item.path).isFile)
            } finally {
                deletes.restore(setOf(item.mediaId))
                extra.delete()
            }
        }
    }

    @Test fun albumDeletionResumesTheConfirmedFilesAfterInterruptionButRespectsStop() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val deletes = transfers.deleteCoordinator
        val folder = source.copy(path = "Pictures/KliszaTest-${UUID.randomUUID()}/", folderClass = FolderClass.OWN)
        cleanups += folder
        albumDeletionItem(folder, "first")
        albumDeletionItem(folder, "second")
        try {
            val plan = requireNotNull(deletes.previewAlbumDeletion(folder.albumId, false))
            var stop = false
            val result = requireNotNull(deletes.deleteAlbum(plan, null, 86_400_000, { stop }) { stop = true })
            assertTrue(result.stopped)
            assertEquals(1, result.moved)
            transfers.recoverInterruptedChanges()
            assertEquals(listOf("first"), deletes.observeTrash().first().map { it.mediaId })
            assertEquals(TrashUndoResult(1, 0), deletes.undo(requireNotNull(result.undo)))

            val again = requireNotNull(deletes.previewAlbumDeletion(folder.albumId, false))
            launch {
                deletes.deleteAlbum(again, null, 86_400_000, { false }) {
                    if (it == 1) coroutineContext[kotlinx.coroutines.Job]?.cancel()
                }
            }.join()
            assertEquals(listOf("first"), deletes.observeTrash().first().map { it.mediaId })
            albumDeletionItem(folder, "new")
            val reopened = AlbumTransfers(context, db, Mutex())
            assertTrue(reopened.recoverInterruptedChanges().isEmpty())
            assertEquals(setOf("first", "second"), deletes.observeTrash().first().map { it.mediaId }.toSet())
            assertEquals(listOf("new"), db.media().observeAlbumGrid(folder.albumId).first().map { it.mediaId })
        } finally {
            transfers.recoverInterruptedChanges()
            deletes.restore(setOf("first", "second"))
        }
    }

    private suspend fun albumDeletionItem(folder: AlbumEntity, id: String): MediaItemEntity {
        val uri = add(folder, "$id.webp", "animated.webp")
        val item = index(folder, uri, id).copy(generationModified = column(uri, GENERATION_MODIFIED).toLong())
        db.media().putItems(listOf(item))
        return item
    }

    @Test fun trashManifestRecoversTheOriginalFolderDateAndIdentityInAnEmptyIndex() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val id = UUID.randomUUID().toString()
        val folder = source.copy(albumId = id, path = "Pictures/KliszaTest-$id/", folderClass = FolderClass.OWN)
        cleanups += folder
        val uri = add(folder, "photo.webp", "animated.webp")
        val item = index(folder, uri, id).copy(generationModified = column(uri, GENERATION_MODIFIED).toLong())
        db.media().putItems(listOf(item))
        val expected = bytes(uri)
        val favorite = FavoriteEntity(id, date)
        db.metadata().putFavorite(favorite)
        val root = requireNotNull(context.getSystemService(StorageManager::class.java).primaryStorageVolume.directory)
        val manifest = File(root, "${trashPathFor(context.packageName)}trash-manifest.json")
        val move = transfers.deleteCoordinator.moveToTrash(setOf(id), 30)
        assertEquals(1, move.moved)
        val entry = requireNotNull(db.metadata().trash(id))
        val trashed = File(root, entry.trashedPath)
        val recoveryName = "trash-recovery-$id.db"
        try {
            assertTrue(JSONObject(manifest.readText()).getJSONObject("entries").has(entry.trashedPath))
            assertFalse(File(root, folder.path).exists())
            val fresh = MediaIndex.open(context, recoveryName)
            try {
                val recovery = AlbumTransfers(context, fresh, Mutex())
                assertNull(fresh.media().item(id))
                assertTrue(recovery.recoverInterruptedChanges().isEmpty())
                assertTrue(recovery.recoverInterruptedChanges().isEmpty())
                val tile = recovery.deleteCoordinator.observeTrash().first().single { it.mediaId == id }
                assertEquals(entry.expiresAtMs, tile.expiresAtMs)
                assertTrue(fresh.media().observePhotos().first().none { it.mediaId == id })
                assertEquals(TrashUndoResult(1, 0), recovery.deleteCoordinator.restore(setOf(id)))
                val restored = requireNotNull(fresh.media().item(id))
                assertEquals(id, restored.mediaId)
                assertEquals(item.path, restored.path)
                assertEquals(item.takenAt, restored.takenAt)
                assertEquals(item.modifiedAtMs, File(root, restored.path).lastModified())
                assertEquals(folder.albumId, restored.albumId)
                assertEquals(FolderClass.OWN, fresh.media().album(folder.albumId)?.folderClass)
                assertEquals(favorite, fresh.metadata().favorite(id))
                assertArrayEquals(expected, bytes(entries(folder).getValue(item.displayName)))
                assertFalse(JSONObject(manifest.readText()).getJSONObject("entries").has(entry.trashedPath))
            } finally {
                fresh.close()
            }
        } finally {
            if (trashed.isFile) transfers.deleteCoordinator.undo(requireNotNull(move.undo))
            context.deleteDatabase(recoveryName)
        }
    }

    @Test fun privateMoveKeepsBytesAndMetadataAndIsolatesEveryGalleryEntryPoint() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val id = UUID.randomUUID().toString()
        val source = source.copy(path = "Pictures/Screenshots/", folderClass = FolderClass.SYSTEM)
        val destination = target.copy(path = "Pictures/KliszaTest-$id/")
        val originalUri = add(source, "KliszaTest-$id.webp", "animated.webp")
        val original = index(source, originalUri, id).copy(
            generationModified = column(originalUri, GENERATION_MODIFIED).toLong())
        val expected = bytes(originalUri)
        val dao = db.media()
        dao.putItems(listOf(original))
        dao.putAlbum(destination)
        db.metadata().putFavorite(FavoriteEntity(id, date))
        val root = requireNotNull(context.getSystemService(StorageManager::class.java).primaryStorageVolume.directory)
        val privatePath = "$PRIVATE_ALBUM_PATH$id/${original.displayName}"
        val file = File(root, privatePath)
        val locker = file.parentFile!!
        val privateRoot = locker.parentFile!!
        val appRoot = privateRoot.parentFile!!
        try {
            assertEquals(1, transfers.privateAlbum.add(setOf(id)).completed)
            assertFalse(File(root, original.path).exists())
            assertArrayEquals(expected, file.readBytes())
            for (folder in listOf(locker, privateRoot, appRoot)) assertTrue(File(folder, ".nomedia").isFile)
            val privateItem = requireNotNull(dao.item(id))
            assertEquals(original.takenAt, privateItem.takenAt)
            assertTrue(privateItem.isPrivate)
            assertNull(privateItem.mediaStoreId)
            assertNull(privateItem.albumId)
            assertEquals(id, dao.observePrivateGrid().first().single().mediaId)
            assertTrue(dao.observePrivateGrid().first().single().isFavorite)

            val leakedStoreId = requireNotNull(original.mediaStoreId) + 500_000L
            IndexSyncStore(db).apply(primary, listOf(MediaStoreRecord(leakedStoreId, privatePath,
                original.displayName, MediaType.VIDEO, "video/mp4", original.sizeBytes,
                modifiedAtMs = date, generation = 1)))
            assertNull(dao.storeItem(primary, leakedStoreId))
            assertTrue(dao.observePhotos().first().isEmpty())
            for (collection in Collection.entries) {
                assertTrue(dao.observeCollectionGrid(collection, null, false).first().isEmpty())
                assertNull(dao.observeCollectionCover(collection).first())
            }
            assertTrue(dao.observeAlbumGrid(source.albumId, true).first().isEmpty())
            assertTrue(dao.observeAlbumCards(true).first().none { it.cover != null })
            assertTrue(dao.observeAlbumTargets(true).first().none { it.cover != null || it.albumPath.startsWith(PRIVATE_ALBUM_PATH) })
            assertTrue(dao.observeScreenshotSources().first().isEmpty())
            assertTrue(dao.observeVisibleItems().first().isEmpty())
            assertEquals(0, dao.visibleCount())
            assertTrue(dao.cacheFolderCandidates().isEmpty())
            assertTrue(dao.observeExternalAlbum(primary, original.mediaStoreId!!).first().isEmpty())
            val document = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$privatePath")
            assertNull(readExternalMedia(context, document, original.mimeType, "demo"))

            val deletes = transfers.deleteCoordinator
            assertEquals(0, deletes.moveToTrash(setOf(id), 30).moved)
            val deletion = deletes.moveToTrash(setOf(id), 30) { true }
            assertEquals(1, deletion.moved)
            val trashed = File(root, requireNotNull(db.metadata().trash(id)).trashedPath)
            try {
                assertTrue(dao.observePrivateGrid().first().isEmpty())
                assertArrayEquals(expected, trashed.readBytes())
                assertTrue(deletes.observeTrash().first().single { it.mediaId == id }.isPrivate)
                assertEquals(TrashUndoResult(0, 1), deletes.restore(setOf(id)))
                assertEquals(TrashUndoResult(1, 0), deletes.restore(setOf(id)) { true })
                assertEquals(id, dao.observePrivateGrid().first().single().mediaId)
            } finally {
                trashed.delete()
            }

            assertEquals(0, transfers.privateAlbum.takeOut(setOf(id), destination.albumId) { false }.completed)
            assertTrue(file.exists())
            add(destination, original.displayName, "animated.webp")
            assertEquals(1, transfers.privateAlbum.takeOut(setOf(id), destination.albumId) { true }.completed)
            assertFalse(file.exists())
            val moved = requireNotNull(dao.item(id))
            assertFalse(moved.isPrivate)
            assertEquals(original.takenAt, moved.takenAt)
            assertEquals(destination.albumId, moved.albumId)
            assertArrayEquals(expected, bytes(entries(destination).getValue(moved.displayName)))
            assertTrue(dao.observePrivateGrid().first().isEmpty())
            assertEquals(id, dao.observePhotos().first().single().mediaId)
        } finally {
            entries(destination).values.forEach { resolver.delete(it, null, null) }
            entries(source)[original.displayName]?.let { resolver.delete(it, null, null) }
            file.delete()
            File(locker, ".nomedia").delete()
            locker.delete()
            File(root, destination.path).delete()
        }
    }

    @After fun clean() {
        for (album in cleanups) entries(album).values.forEach { resolver.delete(it, null, null) }
        db.close()
        context.deleteDatabase(databaseName)
    }

    @Test fun copiesWithSuffixSkipsDifferentNamedDuplicateAndPreservesBytesAndDate() = runBlocking {
        val uri = add(source, "media.webp", "animated.webp")
        val duplicate = add(source, "another.jpg", "large.jpg")
        val existing = add(target, "media.webp", "animated.webp", changeBytes = true)
        add(target, "different-name.jpg", "large.jpg")
        val first = index(source, uri, "first")
        val second = index(source, duplicate, "second")
        db.media().putAlbum(target)
        val preview = requireNotNull(transfers.preview(setOf(first.mediaId, second.mediaId), target.albumId))
        assertEquals(1, preview.duplicates)
        assertEquals(first.sizeBytes, preview.copyBytes)
        assertEquals(0L, preview.moveBytes)
        val existingBytes = bytes(existing)

        val result = transfers.execute(preview, move = false)
        assertEquals(AlbumTransferResult(1, 1, 0), result.copy(undo = null))

        val copy = entries(target).getValue("media (2).webp")
        assertArrayEquals(bytes(uri), bytes(copy))
        assertArrayEquals(existingBytes, bytes(existing))
        assertEquals(column(uri, DATE_MODIFIED), column(copy, DATE_MODIFIED))
        assertEquals(first.mediaStoreId, db.media().item(first.mediaId)?.mediaStoreId)
        assertEquals(2, transfers.preview(setOf(first.mediaId, second.mediaId), target.albumId)?.duplicates)
        assertEquals(AlbumUndoResult(1, 0), transfers.undo(requireNotNull(result.undo)))
        assertEquals(setOf("media.webp", "different-name.jpg"), entries(target).keys)
        assertEquals(setOf("media.webp", "another.jpg"), entries(source).keys)
    }

    @Test fun undoLeavesACopyThatChangedAfterTheOperation() = runBlocking {
        val first = index(source, add(source, "media.webp", "animated.webp"), "first")
        db.media().putAlbum(target)
        val preview = requireNotNull(transfers.preview(setOf(first.mediaId), target.albumId))
        val result = transfers.execute(preview, move = false)
        val copy = entries(target).getValue("media.webp")
        assertEquals(1, resolver.update(copy, ContentValues().apply { put(DISPLAY_NAME, "changed.webp") }, null, null))

        assertEquals(AlbumUndoResult(0, 1), transfers.undo(requireNotNull(result.undo)))
        assertEquals(copy, entries(target).getValue("changed.webp"))
    }

    @Test fun newAlbumReservesItsNameAndAcceptsItsFirstCopy() = runBlocking {
        val name = "Klisza-E2-${UUID.randomUUID()}"
        val draft = (transfers.createAlbum(name) as CreateAlbumResult.Created).album
        cleanups += draft
        assertTrue(draft.isDraft)
        assertEquals("Pictures/$name/", draft.path)
        assertTrue(entries(draft).isEmpty())
        assertNull(db.media().observeAlbumCards().first().single().cover)
        assertEquals(CreateAlbumResult.NameTaken, transfers.createAlbum(name.lowercase()))

        val first = index(source, add(source, "media.webp", "animated.webp"), "first")
        val preview = requireNotNull(transfers.preview(setOf(first.mediaId), draft.albumId))
        assertEquals(1, transfers.execute(preview, move = false).completed)
        assertNotNull(entries(draft)["media.webp"])
    }

    @Test fun movingOnOneVolumePreservesMediaStoreIdAndKliszaMetadata() = runBlocking {
        moveAndCheck(target, sameVolume = true)
    }

    @Test fun fileRenameKeepsExtensionAndIdentityAndRejectsOccupiedNames() = runBlocking {
        val uri = add(source, "original.jpg", "large.jpg")
        val item = index(source, uri, "rename")
        add(source, "Occupied.jpg", "large.jpg")
        val favorite = FavoriteEntity(item.mediaId, date)
        db.metadata().putFavorite(favorite)
        val file = requireNotNull(transfers.names.file(item.mediaId))
        assertEquals(RenameResult.NameTaken, transfers.names.check(file, "occupied"))
        assertEquals(RenameResult.NameTaken, transfers.names.rename(file, "occupied"))
        assertEquals(RenameResult.Renamed, transfers.names.rename(file, "new.name"))
        assertEquals(uri, entries(source).getValue("new.name.jpg"))
        assertEquals(source.path + "new.name.jpg", db.media().item(item.mediaId)?.path)
        assertEquals(favorite, db.metadata().favorite(item.mediaId))
    }

    @Test fun folderRenameKeepsMediaStoreRowsAndMovesFilesOutsideTheIndex() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val label = "Klisza-E3-${UUID.randomUUID()}"
        val origin = source.copy(path = "Pictures/$label/", name = label, folderClass = FolderClass.OWN)
        val destination = origin.copy(path = "Pictures/$label-renamed/", name = "$label-renamed")
        cleanups += listOf(origin, destination)
        val uri = add(origin, "original.jpg", "large.jpg")
        val original = index(origin, uri, "rename-folder")
        assertEquals(1, db.media().setAlbumCover(original.mediaId))
        val originalFolder = requireNotNull(File(column(uri, DATA)).parentFile)
        val sidecar = File(originalFolder, "sidecar.txt")
        val destinationFolder = File(originalFolder.parentFile, destination.name)
        val movedSidecar = File(destinationFolder, sidecar.name)
        try {
            assertTrue(sidecar.createNewFile())
            assertTrue(destinationFolder.mkdir())
            val folder = requireNotNull(transfers.names.folder(origin.albumId))
            assertEquals(RenameResult.NameTaken, transfers.names.check(folder, destination.name))
            assertEquals(RenameResult.NameTaken, transfers.names.rename(folder, destination.name))
            assertTrue(destinationFolder.delete())
            assertEquals(RenameResult.Renamed, transfers.names.rename(folder, destination.name))
            assertFalse(originalFolder.exists())
            assertTrue(movedSidecar.isFile)
            assertEquals(uri, entries(destination).getValue("original.jpg"))
            assertEquals(destination.path + "original.jpg", db.media().item(original.mediaId)?.path)
            assertEquals(destination.path, db.media().album(origin.albumId)?.path)
            assertEquals(original.mediaId, db.media().album(origin.albumId)?.coverMediaId)
        } finally {
            sidecar.delete()
            movedSidecar.delete()
        }
    }

    @Test fun movingLastItemRemovesAnEmptyOwnFolderAndUndoRestoresItsSettings() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val name = "Klisza-E3-empty-${UUID.randomUUID()}"
        val origin = source.copy(path = "Pictures/$name/", name = name, folderClass = FolderClass.OWN)
        cleanups += origin
        val uri = add(origin, "original.jpg", "large.jpg")
        val item = index(origin, uri, "empty")
        val originalFolder = requireNotNull(File(column(uri, DATA)).parentFile)
        assertEquals(1, db.media().setAlbumCover(item.mediaId))
        db.media().putAlbum(target)
        val preview = requireNotNull(transfers.preview(setOf(item.mediaId), target.albumId))

        val moved = transfers.execute(preview, move = true)
        assertEquals(1, moved.completed)
        assertFalse(originalFolder.exists())
        assertNotNull(db.media().album(origin.albumId)?.missingSinceMs)
        assertEquals(listOf("EMPTY_FOLDER_REMOVED"), db.metadata().events().map { it.type })

        assertEquals(AlbumUndoResult(1, 0), transfers.undo(requireNotNull(moved.undo)))
        assertEquals(uri, entries(origin).getValue("original.jpg"))
        assertNull(db.media().album(origin.albumId)?.missingSinceMs)
        assertEquals(item.mediaId, db.media().album(origin.albumId)?.coverMediaId)
    }

    @Test fun movingLastIndexedItemLeavesOtherFilesInAnOwnFolder() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val name = "Klisza-E3-sidecar-${UUID.randomUUID()}"
        val origin = source.copy(path = "Pictures/$name/", name = name, folderClass = FolderClass.OWN)
        cleanups += origin
        val uri = add(origin, "original.jpg", "large.jpg")
        val item = index(origin, uri, "sidecar")
        val originalFolder = requireNotNull(File(column(uri, DATA)).parentFile)
        val sidecar = File(originalFolder, "sidecar.txt")
        db.media().putAlbum(target)
        try {
            assertTrue(sidecar.createNewFile())
            val preview = requireNotNull(transfers.preview(setOf(item.mediaId), target.albumId))
            assertEquals(1, transfers.execute(preview, move = true).completed)
            assertTrue(sidecar.isFile)
            assertNull(db.media().album(origin.albumId)?.missingSinceMs)
            assertTrue(db.metadata().events().isEmpty())
        } finally {
            sidecar.delete()
        }
    }

    @Test fun systemHideRescansTheFolderAndItsChildrenWithoutDeletingMedia() = runBlocking {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val name = "Klisza-E4-${UUID.randomUUID()}"
        val album = source.copy(path = "Pictures/$name/", name = name)
        val child = album.copy(albumId = "child", path = album.path + "Child/", name = "Child")
        cleanups += listOf(album, child)
        val photo = add(album, "photo.jpg", "large.jpg")
        val nested = add(child, "nested.webp", "animated.webp")
        val indexed = index(album, photo, "system-hide")
        index(child, nested, "system-child")
        val original = bytes(photo)
        val folder = requireNotNull(File(column(photo, DATA)).parentFile)
        val marker = File(folder, ".nomedia")
        try {
            assertTrue(transfers.hiding.canHide(album.albumId))
            assertTrue(transfers.hiding.hide(album.albumId))
            assertTrue(marker.isFile)
            assertTrue(entries(album).isEmpty())
            assertTrue(entries(child).isEmpty())
            assertEquals(HideScope.SYSTEM, db.media().album(album.albumId)?.hideScope)
            assertTrue(db.media().observePhotos().first().isEmpty())
            assertTrue(transfers.hiding.show(album.albumId))
            assertFalse(marker.exists())
            assertEquals(photo, entries(album)["photo.jpg"])
            assertEquals(nested, entries(child)["nested.webp"])
            assertArrayEquals(original, bytes(photo))
            assertEquals(indexed.mediaId, db.media().item(indexed.mediaId)?.mediaId)
        } finally {
            if (marker.exists()) transfers.hiding.show(album.albumId)
        }
    }

    @Test fun movingToRemovableStoragePreservesKliszaMetadataAndTheOriginalBytes() = runBlocking {
        val removable = MediaStore.getExternalVolumeNames(context).firstOrNull { it != primary }
        assumeTrue("Removable shared storage is required", removable != null)
        val destination = target.copy(volumeName = requireNotNull(removable))
        cleanups += destination
        moveAndCheck(destination, sameVolume = false)
    }

    private suspend fun moveAndCheck(destination: AlbumEntity, sameVolume: Boolean) {
        val uri = add(source, "IMG_20200913_122602.jpg", "large.jpg")
        val original = index(source, uri, "first")
        val favorite = FavoriteEntity(original.mediaId, date)
        val line = TransferQueueEntity("file", "batch", original.mediaId, 0)
        val receipt = ReceiptEntity("receipt", original.mediaId, "file", "ciemnia", "a".repeat(64),
            "Images/demo.jpg", ReceiptVia.UPLOAD, date)
        db.media().putAlbum(destination)
        db.metadata().putFavorite(favorite)
        db.metadata().putBatch(BatchEntity("batch", date))
        db.metadata().putTransfer(line)
        db.metadata().putReceipt(receipt)
        val preview = requireNotNull(transfers.preview(setOf(original.mediaId), destination.albumId))
        assertEquals(if (sameVolume) 0L else original.sizeBytes, preview.moveBytes)
        assertEquals(emptyList<Any>(), transfers.writeRequests(preview))
        val before = bytes(uri)
        val modified = column(uri, DATE_MODIFIED)

        val result = transfers.execute(preview, move = true)
        assertEquals(AlbumTransferResult(1, 0, 0), result.copy(undo = null))

        val moved = entries(destination).getValue(original.displayName)
        assertTrue(entries(source).isEmpty())
        if (sameVolume) assertEquals(uri, moved) else assertNotEquals(uri, moved)
        assertArrayEquals(before, bytes(moved))
        assertEquals(modified, column(moved, DATE_MODIFIED))
        val indexed = requireNotNull(db.media().item(original.mediaId))
        assertEquals(destination.albumId, indexed.albumId)
        assertEquals(destination.volumeName, indexed.volumeName)
        assertEquals(original.takenAt, indexed.takenAt)
        assertEquals(ContentUris.parseId(moved), indexed.mediaStoreId)
        assertEquals(favorite, db.metadata().favorite(original.mediaId))
        assertEquals(listOf(line), db.metadata().transfers(line.batchId))
        assertEquals(listOf(receipt), db.metadata().receipts(original.mediaId))

        val occupied = add(source, original.displayName, "large.jpg")
        assertEquals(AlbumUndoResult(1, 0), transfers.undo(requireNotNull(result.undo)))
        assertTrue(entries(destination).isEmpty())
        assertEquals(occupied, entries(source).getValue(original.displayName))
        val restored = entries(source).getValue("IMG_20200913_122602 (2).jpg")
        assertArrayEquals(before, bytes(restored))
        assertEquals(modified, column(restored, DATE_MODIFIED))
        val returned = requireNotNull(db.media().item(original.mediaId))
        assertEquals(source.albumId, returned.albumId)
        assertEquals(ContentUris.parseId(restored), returned.mediaStoreId)
        assertEquals(favorite, db.metadata().favorite(original.mediaId))
        assertEquals(listOf(line), db.metadata().transfers(line.batchId))
        assertEquals(listOf(receipt), db.metadata().receipts(original.mediaId))
    }

    private suspend fun index(album: AlbumEntity, uri: Uri, id: String): MediaItemEntity {
        db.media().putAlbum(album)
        val name = column(uri, DISPLAY_NAME)
        val mimeType = column(uri, MIME_TYPE)
        return MediaItemEntity(id, album.volumeName, ContentUris.parseId(uri), album.path + name, name,
            MediaType.IMAGE, mimeType, album.albumId, column(uri, SIZE).toLong(),
            modifiedAtMs = column(uri, DATE_MODIFIED).toLong() * 1000, takenAt = date,
            ownerPackageName = context.packageName).also { db.media().putItems(listOf(it)) }
    }

    private fun add(album: AlbumEntity, name: String, asset: String, changeBytes: Boolean = false): Uri {
        val values = ContentValues().apply {
            put(RELATIVE_PATH, album.path)
            put(DISPLAY_NAME, name)
            put(MIME_TYPE, if (asset.endsWith(".jpg")) "image/jpeg" else "image/webp")
            put(IS_PENDING, 1)
        }
        val uri = requireNotNull(resolver.insert(collection(album), values))
        requireNotNull(resolver.openOutputStream(uri)).use { output ->
            instrumentation.context.assets.open(asset).use { it.copyTo(output) }
            if (changeBytes) output.write(0)
        }
        assertTrue(File(column(uri, DATA)).setLastModified(date))
        assertEquals(1, resolver.update(uri, ContentValues().apply { put(IS_PENDING, 0) }, null, null))
        return uri
    }

    private fun entries(album: AlbumEntity): Map<String, Uri> = requireNotNull(resolver.query(collection(album),
        arrayOf(DISPLAY_NAME, _ID), "$RELATIVE_PATH = ?", arrayOf(album.path), null)).use { cursor ->
        buildMap {
            while (cursor.moveToNext()) put(cursor.getString(0), ContentUris.withAppendedId(collection(album), cursor.getLong(1)))
        }
    }

    private fun column(uri: Uri, column: String): String =
        requireNotNull(resolver.query(uri, arrayOf(column), null, null, null)).use {
            check(it.moveToFirst())
            it.getString(0)
        }

    private fun bytes(uri: Uri) = requireNotNull(resolver.openInputStream(uri)).use { it.readBytes() }
    private fun collection(album: AlbumEntity) = MediaStore.Images.Media.getContentUri(album.volumeName)
}
