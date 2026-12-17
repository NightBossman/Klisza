package pl.nightbosman.klisza

import java.io.IOException
import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.*

class MediaIndexTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val databaseName = "media-index-b2-test.db"
    private var database: MediaIndex? = null

    @get:Rule
    val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), MediaIndex::class.java)

    @After
    fun close() {
        database?.close()
        context.deleteDatabase(databaseName)
    }

    private fun open(): MediaIndex = MediaIndex.open(context, databaseName).also { database = it }

    @Test fun queueReviewsOnlyPrivateItemsAndFollowsStableIdsAfterReopening() = runBlocking {
        migrations.createDatabase(databaseName, 9).close()
        migrations.runMigrationsAndValidate(databaseName, 10, true, MediaIndex.MIGRATION_9_10).close()
        val db = open()
        val privateItem = item()
        val public = privateItem.copy(mediaId = "public", mediaStoreId = 43, isPrivate = false)
        db.media().putAlbum(album())
        db.media().putItems(listOf(privateItem, public))
        val selection = listOf(public.mediaId, privateItem.mediaId, public.mediaId)
        val queue = TransferQueue(db)
        assertEquals(EnqueueResult.ReviewPrivate(setOf(privateItem.mediaId)), queue.enqueue(selection))
        assertFalse(queue.hasPendingBatches.first())
        assertEquals(EnqueueResult.Empty, queue.enqueue(listOf(privateItem.mediaId), omitPrivate = true))
        assertEquals(EnqueueResult.Added(1), queue.enqueue(selection, omitPrivate = true, now = 10))
        assertEquals(EnqueueResult.Added(2, queuedBehind = true),
            queue.enqueue(selection, approvedPrivate = setOf(privateItem.mediaId), now = 10))

        val renamed = public.copy(path = "Pictures/Demo/renamed.png", displayName = "renamed.png")
        db.media().putItems(listOf(renamed))
        val trash = TrashEntity(public.mediaId, public.albumId, renamed.path, renamed.displayName, "Trash/demo.png", 42, null)
        db.metadata().putTrash(trash)
        db.close()

        val reopened = TransferQueue(open())
        assertTrue(reopened.hasPendingBatches.first())
        val first = requireNotNull(reopened.nextBatch())
        val onlyPublic = reopened.transfers(first.batchId).single()
        assertEquals(public.mediaId, onlyPublic.mediaId)
        assertFalse(onlyPublic.privateApproved)
        assertEquals(renamed, reopened.source(public.mediaId)?.item?.copy(thumbHash = renamed.thumbHash))
        assertEquals(trash, reopened.source(public.mediaId)?.trash)
        assertEquals(album(), reopened.source(public.mediaId)?.album)
        reopened.putBatch(first.copy(finishedAtMs = 11))
        val second = requireNotNull(reopened.nextBatch())
        assertEquals(1024L, second.totalBytes)
        assertEquals(listOf(public.mediaId, privateItem.mediaId), reopened.transfers(second.batchId).map { it.mediaId })
        assertEquals(listOf(false, true), reopened.transfers(second.batchId).map { it.privateApproved })
        assertEquals(listOf(false, true), reopened.hubEntries(second.batchId).first().map { it.isPrivate })
        assertEquals(QueueProgress(2, 0), reopened.progress())
        val received = reopened.transfers(second.batchId).first().copy(state = TransferState.RECEIVED)
        reopened.putTransfer(received)
        assertEquals(QueueProgress(2, 1), reopened.progress())
        reopened.failBatch(second, "E-S2")
        assertEquals(listOf(TransferState.RECEIVED, TransferState.FAILED), reopened.transfers(second.batchId).map { it.state })
        assertFalse(reopened.hasPendingBatches.first())
        assertTrue(reopened.hasFailedTransfers.first())
    }

    @Test fun retryingOneHubErrorLeavesTheOtherFailedFileUntouched() = runBlocking {
        val db = open()
        val privateItem = item()
        val public = privateItem.copy(mediaId = "public", mediaStoreId = 43, isPrivate = false)
        db.media().putAlbum(album())
        db.media().putItems(listOf(privateItem, public))
        val queue = TransferQueue(db)
        queue.enqueue(listOf(privateItem.mediaId, public.mediaId), approvedPrivate = setOf(privateItem.mediaId))
        val batch = requireNotNull(queue.nextBatch()).copy(ciemniaId = "demo", sendRequested = true)
        val (first, second) = queue.transfers(batch.batchId)
        queue.putBatch(batch.copy(errorCode = "E-N5", attemptCount = 1, retryAtMs = 5_000))
        queue.putTransfer(first.copy(state = TransferState.FAILED, errorCode = "E-F1"))

        assertEquals(setOf("E-F1", "E-N5"), queue.hubErrors.first().map { it.errorCode }.toSet())
        assertTrue(queue.hubEntries(batch.batchId, errorCode = "E-F1").first().single().isPrivate)
        assertEquals(second.fileId, queue.hubEntries(batch.batchId, errorCode = "E-N5").first().single().fileId)
        queue.retryHubError("demo", batch.batchId, "E-N5")
        val retried = requireNotNull(queue.nextBatch())
        assertNull(retried.retryAtMs)
        assertEquals(1, retried.attemptCount)
        assertEquals(TransferState.FAILED, queue.transfers(batch.batchId).first().state)

        queue.failBatch(retried, "E-C3")
        queue.retryHubError("other", batch.batchId, "E-C3")
        assertNull(queue.nextBatch())
        queue.retryHubError("demo", batch.batchId, "E-C3")
        assertEquals(batch.batchId, queue.nextBatch()?.batchId)
        assertEquals(listOf(TransferState.FAILED, TransferState.QUEUED), queue.transfers(batch.batchId).map { it.state })
    }

    @Test fun transferLogKeepsTheLatestFiveHundredWithoutRemovingTrashEvents() = runBlocking {
        val db = open()
        val queue = TransferQueue(db)
        db.withTransaction {
            db.metadata().putEvent(EventLogEntity(occurredAtMs = 0, type = "MEDIA_TRASHED"))
            for (time in 1L..500L) db.metadata().putEvent(
                EventLogEntity(occurredAtMs = time, type = "CIEMNIA_TRANSFER_FAILURE", errorCode = "E-N5"))
        }
        queue.recordEvent(TransferEvent.DIAGNOSTICS_FINISHED, "E-N1")

        val entries = queue.eventLog.first()
        assertEquals(500, entries.size)
        assertEquals("E-N1", entries.first().errorCode)
        assertEquals(2L, entries.last().occurredAtMs)
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM event_log").use {
            assertTrue(it.moveToFirst())
            assertEquals(501, it.getInt(0))
        }
        db.openHelper.readableDatabase.query("SELECT type FROM event_log WHERE occurredAtMs = 0").use {
            assertTrue(it.moveToFirst())
            assertEquals("MEDIA_TRASHED", it.getString(0))
        }
    }

    @Test fun verifiedReceiptReleasesTrashAndUpdatesOnPcExactlyOnce() = runBlocking {
        val db = open()
        val visible = item().copy(isPrivate = false)
        val trashed = visible.copy(mediaId = "second", mediaStoreId = 43, path = "Pictures/Demo/second.png",
            displayName = "second.png")
        db.media().putAlbum(album().copy(hideScope = null, missingSinceMs = null))
        db.media().putItems(listOf(visible, trashed))
        val held = TrashEntity(trashed.mediaId, trashed.albumId, trashed.path, trashed.displayName,
            "Trash/demo.png", 42, null, isExpiryHeld = true)
        val metadata = db.metadata()
        metadata.putTrash(held)
        val queue = TransferQueue(db)
        queue.enqueue(listOf(visible.mediaId, trashed.mediaId))
        val (first, second) = queue.transfers(requireNotNull(queue.nextBatch()).batchId)
        val receipt = ReceiptEntity("receipt", visible.mediaId, first.fileId, "receiver", "a".repeat(64),
            "Demo/demo.png", ReceiptVia.UPLOAD, 100)
        assertFalse(db.media().observePhotos().first().single().isOnPc)
        queue.recordReceipt(first, receipt) { fail("Visible item has no trash entry") }
        assertTrue(db.media().observePhotos().first().single().isOnPc)

        val secondReceipt = receipt.copy(receiptId = "receipt-second", mediaId = trashed.mediaId,
            fileId = second.fileId, via = ReceiptVia.DEDUP)
        assertTrue(runCatching { queue.recordReceipt(second, secondReceipt) { throw IOException() } }.isFailure)
        assertEquals(held, metadata.trash(trashed.mediaId))
        assertTrue(metadata.receipts(trashed.mediaId).isEmpty())
        assertEquals(TransferState.QUEUED, queue.transfers(second.batchId).last().state)

        queue.recordReceipt(second, secondReceipt) {
            assertFalse(it.isExpiryHeld)
            assertTrue(requireNotNull(it.retentionStartedAtMs) >= held.trashedAtMs)
        }
        queue.recordReceipt(second, secondReceipt.copy(receiptId = "repeat")) { fail("Hold already released") }
        assertEquals(listOf(secondReceipt), metadata.receipts(trashed.mediaId))
        assertFalse(requireNotNull(metadata.trash(trashed.mediaId)).isExpiryHeld)
        assertEquals(TransferState.RECEIVED, queue.transfers(second.batchId).last().state)
        queue.putBatch(requireNotNull(metadata.batch(second.batchId)).copy(ciemniaId = secondReceipt.ciemniaId))
        val history = queue.hubEntries(second.batchId).first()
        assertEquals(listOf(ReceiptVia.UPLOAD, ReceiptVia.DEDUP), history.map { it.via })
        assertEquals(secondReceipt.contentHash, history.last().receiptHash)
        assertTrue(history.last().inTrash)
        assertEquals(2, queue.hubBatches.first().single().receivedCount)
    }

    @Test fun manualSendAndRetryStayScopedAfterRestart() = runBlocking {
        migrations.createDatabase(databaseName, 10).use { old ->
            old.execSQL("INSERT INTO batches (batchId, createdAtMs, state) VALUES ('started', 1, 'SENDING')")
            old.execSQL("INSERT INTO batches (batchId, createdAtMs, state) VALUES ('waiting', 2, 'QUEUED')")
        }
        migrations.runMigrationsAndValidate(databaseName, 11, true, MediaIndex.MIGRATION_10_11).close()
        val db = open()
        val queue = TransferQueue(db)
        val started = requireNotNull(queue.nextBatch(immediate = false))
        assertEquals("started", started.batchId)
        queue.failBatch(started.copy(ciemniaId = "first"), "E-S2")
        assertNull(queue.nextBatch(immediate = false))
        assertEquals("waiting", queue.nextBatch()?.batchId)
        queue.requestPendingBatches()
        val waiting = requireNotNull(queue.nextBatch(immediate = false))
        queue.putBatch(waiting.copy(errorCode = "E-N5", attemptCount = 2, retryAtMs = 1234))
        db.close()

        val reopened = TransferQueue(open())
        assertTrue(reopened.hasRequestedBatches.first())
        assertEquals(1234L, reopened.nextBatch(immediate = false)?.retryAtMs)
        assertFalse(reopened.hasRetryableBatches("second").first())
        reopened.retryFailedBatches("second")
        assertEquals("waiting", reopened.nextBatch(immediate = false)?.batchId)
        assertTrue(reopened.hasRetryableBatches("first").first())
        reopened.retryFailedBatches("first")
        val retried = requireNotNull(reopened.nextBatch(immediate = false))
        assertEquals(started.batchId, retried.batchId)
        assertEquals("first", retried.ciemniaId)
        assertEquals(TransferState.QUEUED, retried.state)
        assertNull(retried.errorCode)
    }

    @Test fun aPriorityFileSurvivesRestartWithoutReleasingTheRestOfTheManualQueue() = runBlocking {
        migrations.createDatabase(databaseName, 11).close()
        migrations.runMigrationsAndValidate(databaseName, 12, true, MediaIndex.MIGRATION_11_12).close()
        val db = open()
        val first = item().copy(isPrivate = false)
        val second = first.copy(mediaId = "second", mediaStoreId = 43)
        val third = first.copy(mediaId = "third", mediaStoreId = 44)
        db.media().putAlbum(album())
        db.media().putItems(listOf(first, second, third))
        val queue = TransferQueue(db)
        queue.enqueue(listOf(first.mediaId), now = 1)
        queue.enqueue(listOf(second.mediaId, third.mediaId), now = 2)
        val older = requireNotNull(queue.nextBatch())
        queue.pauseBatch(older.batchId)
        val newer = requireNotNull(queue.nextBatch())
        val (skip, priority) = queue.transfers(newer.batchId)
        assertNull(queue.nextBatch(immediate = false))
        queue.prioritizeTransfer(newer.batchId, priority.fileId)
        db.close()

        val reopened = TransferQueue(open())
        assertTrue(reopened.hasRequestedBatches.first())
        assertEquals(newer.batchId, reopened.nextBatch(immediate = false)?.batchId)
        assertEquals(listOf(priority.fileId), reopened.transfers(newer.batchId).filter { it.sendNow }.map { it.fileId })
        assertFalse(requireNotNull(reopened.nextBatch(immediate = false)).sendRequested)
        reopened.discard(newer.batchId, skip.fileId, remove = false)
        reopened.discard(newer.batchId, priority.fileId, remove = true)
        val entries = reopened.transfers(newer.batchId)
        assertEquals(listOf(TransferState.CANCELLED, TransferState.CANCELLED), entries.map { it.state })
        assertEquals(listOf(false, true), entries.map { it.removedFromQueue })
        assertEquals(skip.fileId, reopened.hubEntries(newer.batchId).first().single().fileId)
        assertNotNull(reopened.source(priority.mediaId))
        assertNull(reopened.nextBatch(immediate = false))
        reopened.resumeBatch(older.batchId)
        assertEquals(older.batchId, reopened.nextBatch(immediate = false)?.batchId)
    }

    @Test fun aPausedBatchSurvivesRestartAndKeepsItsOffsetUntilExplicitlyResumed() = runBlocking {
        val db = open()
        val item = item().copy(isPrivate = false)
        db.media().putAlbum(album())
        db.media().putItems(listOf(item))
        val queue = TransferQueue(db)
        queue.enqueue(listOf(item.mediaId), now = 1)
        queue.enqueue(listOf(item.mediaId), now = 2)
        val first = requireNotNull(queue.nextBatch())
        val file = queue.transfers(first.batchId).single()
        queue.putTransfer(file.copy(offsetBytes = 128, state = TransferState.VERIFYING))
        queue.pauseBatch(first.batchId)
        assertEquals(1, queue.waitingTransferCount())
        queue.requestPendingBatches(includePaused = false)
        val second = requireNotNull(queue.nextBatch(immediate = false))
        assertNotEquals(first.batchId, second.batchId)
        queue.putBatch(second.copy(state = TransferState.RECEIVED, finishedAtMs = 3))
        db.close()

        val reopened = TransferQueue(open())
        assertTrue(reopened.hasPendingBatches.first())
        assertFalse(reopened.hasUnpausedBatches.first())
        assertNull(reopened.nextBatch())
        assertNull(reopened.nextBatch(immediate = false))
        reopened.requestPendingBatches()
        assertEquals(first.batchId, reopened.nextBatch(immediate = false)?.batchId)
        assertEquals(file.copy(offsetBytes = 128), reopened.transfers(first.batchId).single())
    }

    @Test fun concurrentOpensPersistWithTheLatestTimestampAndSkipUnknownItems() = runBlocking {
        val db = open()
        val item = item()
        db.media().putAlbum(album())
        db.media().putItems(listOf(item))
        val metadata = db.metadata()
        (12L downTo 1L).map { time -> async { metadata.recordOpen(item.mediaId, time) } }.awaitAll()
        metadata.recordOpen("unindexed-external-media", 99)
        assertNull(metadata.opens("unindexed-external-media"))
        db.close()
        assertEquals(MediaOpenEntity(item.mediaId, 12, 12), open().metadata().opens(item.mediaId))
    }

    @Test fun statsObserveVisibilityWithoutIncludingPrivateOrTrashedMedia() = runBlocking {
        val db = open()
        val dao = db.media()
        val visible = album().copy(hideScope = null, missingSinceMs = null)
        val hidden = visible.copy(albumId = "hidden", path = "Pictures/Hidden/", hideScope = HideScope.APP)
        val system = visible.copy(albumId = "system", path = "Pictures/System/", hideScope = HideScope.SYSTEM)
        val child = visible.copy(albumId = "child", path = "Pictures/System/Child/", hideScope = HideScope.APP, missingSinceMs = 1)
        for (folder in listOf(visible, hidden, system, child)) dao.putAlbum(folder)
        db.metadata().putHideRule(HideRuleEntity("owner-rule", HideRuleType.BY_APP, sourceApp = "demo.hidden"))
        fun row(id: String, storeId: Long?, folder: AlbumEntity = visible) = item().copy(mediaId = id,
            mediaStoreId = storeId, albumId = folder.albumId, path = "${folder.path}$id.png", isPrivate = false)
        val trash = row("trash", 1)
        val privateTrash = row("private-trash", null).copy(isPrivate = true)
        dao.putItems(listOf(trash, privateTrash, row("visible", 2), row("app-folder", 3, hidden),
            row("app-owner", 4).copy(ownerPackageName = "demo.hidden"),
            row("system-child", null, child).copy(isMissing = true),
            row("missing", 5).copy(isMissing = true), row("private", null).copy(isPrivate = true)))
        for (entry in listOf(trash, privateTrash)) db.metadata().putTrash(TrashEntity(entry.mediaId, entry.albumId,
            entry.path, entry.displayName, "Trash/${entry.mediaId}.png", 100, 200))

        assertEquals(setOf("visible"), dao.observeStatsMedia(false).first().map { it.record.item.mediaId }.toSet())
        val all = dao.observeStatsMedia(true).first().associateBy { it.record.item.mediaId }
        assertEquals(setOf("visible", "app-folder", "app-owner", "system-child"), all.keys)
        assertTrue(all.getValue("system-child").record.systemHidden)
        assertFalse(all.getValue("app-folder").record.systemHidden)
        assertEquals(hidden.path, all.getValue("app-folder").folderPath)
        assertEquals(listOf("Trash/trash.png"), db.metadata().observeStatsTrash().first().map { it.trashedPath })
    }

    @Test fun watermarkPresetsRestoreTheLastUsedAndUpdateTheSameName() = runBlocking {
        val initial = Watermark(text = "Klisza", x = .25f, y = .75f, color = WatermarkColor.LIGHT)
        val current = initial.copy(mode = WatermarkMode.TILED, transparency = 34)
        var presets = WatermarkPresets(open().metadata())
        presets.save("Pierwszy", initial)
        presets.save("Drugi", current)
        presets.use(presets.load().single { it.name == "Pierwszy" })
        database?.close()
        presets = WatermarkPresets(open().metadata())
        val restored = presets.load()
        assertEquals(listOf("Pierwszy", "Drugi"), restored.map { it.name })
        assertEquals(initial, restored.first().watermark)
        presets.save("Pierwszy", current)
        val updated = presets.load()
        assertEquals(2, updated.size)
        assertEquals(restored.first().id, updated.first().id)
        assertEquals(current, updated.first().watermark)
    }

    private fun album() = AlbumEntity("album-a", "external_primary", "Pictures/Demo/", "Demo",
        folderClass = FolderClass.OWN, coverMediaId = "media-a", sortField = SortField.SIZE,
        sortDirection = SortDirection.ASCENDING, hideScope = HideScope.APP, archiveToCiemnia = true,
        newItemsPolicy = NewItemsPolicy.AUTO, missingSinceMs = 1234)

    private fun item() = MediaItemEntity("media-a", "external_primary", 42, "Pictures/Demo/demo.png", "demo.png",
        MediaType.IMAGE, "image/png", "album-a", 512, width = 70000, height = 70000,
        rotationDegrees = 90, durationMs = 2000, exifTakenAtMs = 1000, mediaStoreTakenAtMs = 2000,
        fileNameTakenAtMs = 3000, modifiedAtMs = 4000, addedAtMs = 5000, takenAt = 1000,
        isSuspiciousDate = true, detectedFormat = "PNG", sourceApp = "demo.source",
        thumbHash = byteArrayOf(0, 127, -1), contentHash = "a".repeat(64), perceptualHash = Long.MIN_VALUE,
        generationModified = 17, isPrivate = true, enrichmentVersion = 1)

    @Test fun migrationAndVideoPositionsSurviveReopenAndIgnoreStaleWrites() = runBlocking {
        migrations.createDatabase(databaseName, 4).close()
        migrations.runMigrationsAndValidate(databaseName, 5, true, MediaIndex.MIGRATION_4_5).close()
        val db = open()
        val video = item().copy(mediaType = MediaType.VIDEO, durationMs = 42_000)
        db.media().putAlbum(album())
        db.media().putItems(listOf(video))
        val id = video.mediaId
        val modifiedAt = video.modifiedAtMs
        val size = video.sizeBytes
        val generation = video.generationModified
        db.metadata().saveVideoPosition(id, generation, modifiedAt, size, 15_000)
        db.close()
        val reopened = open()
        assertEquals(15_000L, reopened.metadata().videoPosition(id, generation, modifiedAt, size))

        val newGeneration = generation + 1
        reopened.media().putItems(listOf(video.copy(generationModified = newGeneration)))
        assertNull(reopened.metadata().videoPosition(id, generation, modifiedAt, size))
        assertNull(reopened.metadata().videoPosition(id, newGeneration, modifiedAt, size))
        reopened.metadata().saveVideoPosition(id, newGeneration, modifiedAt, size, 4_000)
        reopened.metadata().saveVideoPosition(id, generation, modifiedAt, size, 18_000)
        assertEquals(4_000L, reopened.metadata().videoPosition(id, newGeneration, modifiedAt, size))
    }

    @Test fun migrationMergesFoldersThatDifferOnlyInLetterCase() = runBlocking {
        migrations.createDatabase(databaseName, 14).apply {
            execSQL("INSERT INTO albums (albumId, volumeName, path, name, folderClass, coverMediaId, sortField, " +
                "sortDirection, archiveToCiemnia, newItemsPolicy, missingSinceMs) VALUES " +
                "('big', 'external_primary', 'Pictures/Demo/', 'Demo', 'UNKNOWN', NULL, NULL, NULL, 0, 'REMIND', NULL), " +
                "('small', 'external_primary', 'pictures/Demo/', 'Demo', 'OWN', 'm3', 'SIZE', 'ASCENDING', 1, 'AUTO', 99), " +
                "('other', 'external_primary', 'Pictures/Other/', 'Other', 'UNKNOWN', NULL, NULL, NULL, 0, 'REMIND', NULL), " +
                "('shots', 'external_primary', 'dcim/Screenshots/', 'Screenshots', 'UNKNOWN', NULL, NULL, NULL, 0, 'REMIND', NULL)")
            listOf("m1" to "big", "m2" to "big", "m3" to "small", "m4" to "other").forEachIndexed { index, (id, album) ->
                val folder = if (album == "small") "pictures/Demo/" else if (album == "big") "Pictures/Demo/" else "Pictures/Other/"
                execSQL("INSERT INTO media_items (mediaId, volumeName, mediaStoreId, path, displayName, mediaType, mimeType, " +
                    "albumId, sizeBytes, width, height, rotationDegrees, modifiedAtMs, isSuspiciousDate, generationModified, " +
                    "isPrivate, isMissing, enrichmentVersion) VALUES ('$id', 'external_primary', $index, '$folder$id.jpg', " +
                    "'$id.jpg', 'IMAGE', 'image/jpeg', '$album', 1, 1, 1, 0, 1, 0, 1, 0, 0, 0)")
            }
            execSQL("INSERT INTO hide_rules VALUES ('rule', 'BY_FOLDER', 'small', NULL, 'APP')")
            execSQL("INSERT INTO trash (mediaId, originalAlbumId, originalPath, originalDisplayName, trashedPath, trashedAtMs, " +
                "isExpiryHeld) VALUES ('m3', 'small', 'pictures/Demo/m3.jpg', 'm3.jpg', 'Pictures/.trashed-m3.jpg', 1, 0)")
            execSQL("INSERT INTO archive_arrivals VALUES ('m2', 'small', 1)")
            close()
        }
        migrations.runMigrationsAndValidate(databaseName, 15, true, MediaIndex.MIGRATION_14_15).close()
        val db = open()
        val dao = db.media()
        assertNull(dao.album("small"))
        val merged = dao.album("big")!!
        assertEquals("Pictures/Demo/", merged.path)
        assertEquals(FolderClass.OWN, merged.folderClass)
        assertEquals("m3", merged.coverMediaId)
        assertEquals(SortField.SIZE to SortDirection.ASCENDING, merged.sortField to merged.sortDirection)
        assertFalse(merged.archiveToCiemnia)
        assertNull(merged.missingSinceMs)
        assertEquals(listOf("big", "big", "big", "other"), listOf("m1", "m2", "m3", "m4").map { dao.item(it)?.albumId })
        assertEquals("big", db.metadata().trash("m3")!!.originalAlbumId)
        assertTrue(db.metadata().hideRules().isEmpty())
        db.openHelper.readableDatabase.query("SELECT albumId FROM archive_arrivals WHERE mediaId = 'm2'").use {
            assertTrue(it.moveToFirst())
            assertEquals("big", it.getString(0))
        }
        assertEquals(FolderClass.SYSTEM, dao.album("shots")!!.folderClass)
        assertEquals("big", dao.folder("external_primary", "PICTURES/demo/")?.albumId)
        try {
            dao.putAlbum(AlbumEntity("again", "external_primary", "PICTURES/DEMO/", "DEMO"))
            fail("A folder differing only in letter case was accepted")
        } catch (_: android.database.sqlite.SQLiteConstraintException) { }
    }

    @Test fun migrationAddsAnEmptyAlbumArrivalTimeAndKeepsTheAddedDate() = runBlocking {
        migrations.createDatabase(databaseName, 15).apply {
            execSQL("INSERT INTO albums (albumId, volumeName, path, name, folderClass, coverMediaId, sortField, " +
                "sortDirection, archiveToCiemnia, newItemsPolicy, missingSinceMs) VALUES " +
                "('demo', 'external_primary', 'Pictures/Demo/', 'Demo', 'UNKNOWN', NULL, NULL, NULL, 0, 'REMIND', NULL)")
            execSQL("INSERT INTO media_items (mediaId, volumeName, mediaStoreId, path, displayName, mediaType, mimeType, " +
                "albumId, sizeBytes, width, height, rotationDegrees, modifiedAtMs, addedAtMs, isSuspiciousDate, " +
                "generationModified, isPrivate, isMissing, enrichmentVersion) VALUES ('m1', 'external_primary', 1, " +
                "'Pictures/Demo/m1.jpg', 'm1.jpg', 'IMAGE', 'image/jpeg', 'demo', 1, 1, 1, 0, 1, 5000, 0, 1, 0, 0, 0)")
            close()
        }
        migrations.runMigrationsAndValidate(databaseName, 16, true, MediaIndex.MIGRATION_15_16).close()
        val item = open().media().item("m1")!!
        assertNull(item.albumAddedAtMs)
        assertEquals(5000L, item.addedAtMs)
    }

    @Test fun migrationSixteenToSeventeenAddsIndexesAndPreservesData() = runBlocking {
        migrations.createDatabase(databaseName, 16).apply {
            execSQL("INSERT INTO albums (albumId, volumeName, path, name, folderClass, coverMediaId, sortField, " +
                "sortDirection, archiveToCiemnia, newItemsPolicy, missingSinceMs) VALUES " +
                "('demo', 'external_primary', 'Pictures/Demo/', 'Demo', 'OWN', NULL, NULL, NULL, 0, 'REMIND', NULL)")
            execSQL("INSERT INTO media_items (mediaId, volumeName, mediaStoreId, path, displayName, mediaType, mimeType, " +
                "albumId, sizeBytes, width, height, rotationDegrees, modifiedAtMs, addedAtMs, takenAt, isSuspiciousDate, " +
                "generationModified, isPrivate, isMissing, enrichmentVersion, albumAddedAtMs) VALUES ('m1', 'external_primary', 1, " +
                "'Pictures/Demo/m1.jpg', 'm1.jpg', 'IMAGE', 'image/jpeg', 'demo', 4096, 100, 100, 0, 1, 5000, 6000, 0, 1, 0, 0, 5, 5500)")
            close()
        }
        migrations.runMigrationsAndValidate(databaseName, 17, true, MediaIndex.MIGRATION_16_17).close()
        val db = open()
        val item = db.media().item("m1")!!
        assertEquals(4096L, item.sizeBytes)
        assertEquals(5500L, item.albumAddedAtMs)
        assertEquals(listOf("m1"), db.media().observeAlbumGrid("demo").first().map { it.mediaId })
        assertEquals(1, db.media().observeAlbumCards().first().single().itemCount)
    }

    @Test fun migrationSeventeenToEighteenRequestsAFullResyncForDownloadDates() = runBlocking {
        migrations.createDatabase(databaseName, 17).apply {
            execSQL("INSERT INTO index_sync VALUES ('external_primary', 'v1', 42)")
            close()
        }
        migrations.runMigrationsAndValidate(databaseName, 18, true, MediaIndex.MIGRATION_17_18).close()
        assertEquals(-1L, open().media().sync("external_primary")!!.generation)
    }

    @Test fun migrationFromOnePreservesSettingsAndRequestsOwnerBackfill() = runBlocking {
        migrations.createDatabase(databaseName, 1).apply {
            execSQL("INSERT INTO albums (albumId, volumeName, path, name, folderClass, archiveToCiemnia, newItemsPolicy) VALUES ('old', 'demo', 'Pictures/Demo/', 'Demo', 'OWN', 1, 'AUTO')")
            execSQL("INSERT INTO index_sync VALUES ('demo', 'v1', 42)")
            close()
        }
        migrations.runMigrationsAndValidate(databaseName, 9, true, MediaIndex.MIGRATION_1_2, MediaIndex.MIGRATION_2_3,
            MediaIndex.MIGRATION_3_4, MediaIndex.MIGRATION_4_5, MediaIndex.MIGRATION_5_6, MediaIndex.MIGRATION_6_7,
            MediaIndex.MIGRATION_7_8, MediaIndex.MIGRATION_8_9).close()
        val db = open()
        assertEquals(FolderClass.OWN, db.media().album("old")!!.folderClass)
        assertTrue(db.media().album("old")!!.archiveToCiemnia)
        assertFalse(db.media().album("old")!!.isDraft)
        assertEquals(-1L, db.media().sync("demo")!!.generation)
    }

    @Test fun migrationKeepsExistingStatsAndQueuesOnlyPhotosForTheNewAnalysis() = runBlocking {
        migrations.createDatabase(databaseName, 7).apply {
            for ((type, mime) in listOf("IMAGE" to "image/jpeg", "VIDEO" to "video/mp4")) {
                execSQL("""INSERT INTO media_items (mediaId, volumeName, mediaStoreId, path, displayName, mediaType,
                    mimeType, sizeBytes, width, height, rotationDegrees, modifiedAtMs, isSuspiciousDate,
                    generationModified, isPrivate, isMissing, enrichmentVersion, cameraModel, videoFrameRate)
                    VALUES (?, 'demo', ?, ?, ?, ?, ?, 512, 640, 480, 0, 0, 0, 1, 0, 0, 3, ?, ?)""",
                    arrayOf(type, if (type == "IMAGE") 1 else 2, "Pictures/Demo/$type", type, type, mime,
                        "Demo".takeIf { type == "IMAGE" }, 24.takeIf { type == "VIDEO" }))
            }
            close()
        }
        migrations.runMigrationsAndValidate(databaseName, 9, true, MediaIndex.MIGRATION_7_8, MediaIndex.MIGRATION_8_9).close()
        val dao = open().media()
        val image = requireNotNull(dao.item("IMAGE"))
        assertEquals("Demo", image.cameraModel)
        assertNull(image.perceptualHash)
        assertFalse(image.hasExif)
        assertNull(image.meanBrightness)
        assertNull(image.laplacianVariance)
        assertEquals(24, dao.item("VIDEO")?.videoFrameRate)
        assertEquals(MediaEnrichmentStore.VERSION, dao.item("VIDEO")?.enrichmentVersion)
        assertEquals(listOf("IMAGE"), dao.pendingEnrichmentPage(MediaEnrichmentStore.VERSION, null, "").map { it.mediaId })
    }

    @Test
    fun versionOneSchemaAndEveryMetadataTableSurviveReopen() = runBlocking {
        migrations.createDatabase(databaseName, 1).close()
        val db = open()
        db.media().putAlbum(album())
        val item = item()
        db.media().putItems(listOf(item))
        val sync = IndexSyncEntity("external_primary", "demo-version", 17)
        db.media().putSync(sync)
        val favorite = FavoriteEntity(item.mediaId, 100)
        val rule = HideRuleEntity("rule-a", HideRuleType.BY_FOLDER, albumId = "album-a")
        val trash = TrashEntity(item.mediaId, "album-a", item.path, item.displayName, ".Klisza/Kosz/demo.png", 100, 200, true)
        val batch = BatchEntity("batch-a", 100, TransferState.SENDING)
        val transfer = TransferQueueEntity("file-a", batch.batchId, item.mediaId, 0, TransferState.VERIFYING,
            offsetBytes = 300, attemptCount = 2, errorCode = "E-N5", retryAtMs = 123, deleteAfterReceipt = true)
        val receipt = ReceiptEntity("receipt-a", item.mediaId, "file-a", "demo-ciemnia", "a".repeat(64),
            "Demo/demo.png", ReceiptVia.UPLOAD, 111)
        val opened = MediaOpenEntity(item.mediaId, 4, 123)
        val ignored = CleanerIgnoreEntity(item.mediaId, CleanerCategory.DARK, 123)
        val preset = WatermarkPresetEntity("preset-a", "Demo", "Klisza", color = WatermarkColor.DARK, mode = WatermarkMode.TILED)
        val source = SourceAppEntity("demo.source", "Demo", byteArrayOf(1, 2, 3), 123)
        db.metadata().apply {
            putFavorite(favorite); putHideRule(rule); putTrash(trash); putBatch(batch); putTransfer(transfer)
            putReceipt(receipt); putOpen(opened); putIgnore(ignored); putPreset(preset); putSourceApp(source)
            putEvent(EventLogEntity(occurredAtMs = 123, type = "TRANSFER_FAILED", errorCode = "E-N5"))
        }
        db.close()
        val reopened = open()
        assertEquals(album(), reopened.media().album("album-a"))
        val restored = reopened.media().item(item.mediaId)!!
        assertArrayEquals(item.thumbHash, restored.thumbHash)
        assertEquals(item.copy(thumbHash = null), restored.copy(thumbHash = null))
        assertEquals(4_900_000_000L, restored.pixelArea)
        assertEquals(sync, reopened.media().sync("external_primary"))
        reopened.metadata().apply {
            assertEquals(favorite, favorite(item.mediaId)); assertEquals(listOf(rule), hideRules())
            assertEquals(trash, trash(item.mediaId)); assertEquals(batch, batch(batch.batchId))
            assertEquals(listOf(transfer), transfers(batch.batchId)); assertEquals(listOf(receipt), receipts(item.mediaId))
            assertEquals(opened, opens(item.mediaId)); assertEquals(listOf(ignored), ignores(item.mediaId))
            assertEquals(listOf(preset), presets())
            val restoredSource = sourceApp(source.sourceApp)!!
            assertEquals(source.copy(icon = null), restoredSource.copy(icon = null))
            assertArrayEquals(source.icon, restoredSource.icon)
            assertEquals("E-N5", events().single().errorCode)
        }
        val schemaVersion = reopened.openHelper.readableDatabase.version
        reopened.close()
        migrations.runMigrationsAndValidate(databaseName, schemaVersion, true).close()
    }

    @Test
    fun changingMediaStoreIdentityAndPathPreservesOwnMetadata() = runBlocking {
        val db = open()
        db.media().putAlbum(album())
        db.media().putItems(listOf(item()))
        val favorite = FavoriteEntity("media-a", 100)
        val transfer = TransferQueueEntity("file-a", "batch-a", "media-a", 0)
        db.metadata().putFavorite(favorite)
        db.metadata().putBatch(BatchEntity("batch-a", 100))
        db.metadata().putTransfer(transfer)
        val moved = item().copy(mediaStoreId = 99, path = "Pictures/Demo/renamed.png", displayName = "renamed.png", isMissing = true)
        db.media().putItems(listOf(moved))
        db.media().putAlbum(album().copy(path = "Pictures/Renamed/", name = "Renamed"))
        assertEquals(99L, db.media().item("media-a")!!.mediaStoreId)
        assertEquals(favorite, db.metadata().favorite("media-a"))
        assertEquals(listOf(transfer), db.metadata().transfers("batch-a"))
        assertEquals("media-a", db.media().album("album-a")!!.coverMediaId)
    }

    @Test
    fun mediaStoreIdsAreScopedToVolumeAndUnknownIdsRemainDistinct() = runBlocking {
        val db = open()
        db.media().putAlbum(album())
        db.media().putItems(listOf(item(), item().copy(mediaId = "sd", volumeName = "demo-sd", albumId = null),
            item().copy(mediaId = "private-a", mediaStoreId = null), item().copy(mediaId = "private-b", mediaStoreId = null)))
        assertNotNull(db.media().item("sd"))
        assertNotNull(db.media().item("private-a"))
        assertNotNull(db.media().item("private-b"))
        try {
            db.media().putItems(listOf(item().copy(mediaId = "new", mediaStoreId = 43), item().copy(mediaId = "duplicate")))
            fail("Duplicate MediaStore identity was accepted")
        } catch (_: android.database.sqlite.SQLiteConstraintException) { }
        assertEquals("media-a", db.media().item("media-a")!!.mediaId)
        assertNull(db.media().item("new"))
    }

    @Test
    fun secondaryUniqueKeysRejectConflictsWithoutReplacingParents() = runBlocking {
        val db = open()
        db.media().putAlbum(album())
        db.media().putItems(listOf(item(), item().copy(mediaId = "media-b", mediaStoreId = 43)))
        suspend fun rejects(action: suspend () -> Unit) {
            try { action(); fail("Conflicting identity was accepted") }
            catch (_: android.database.sqlite.SQLiteConstraintException) { }
        }
        rejects { db.media().putAlbum(album().copy(albumId = "duplicate")) }
        rejects { db.media().putAlbum(album().copy(albumId = "duplicate", path = "PICTURES/demo/")) }
        assertEquals("album-a", db.media().folder("external_primary", "pictures/DEMO/")?.albumId)
        val rule = HideRuleEntity("rule-a", HideRuleType.BY_FOLDER, albumId = "album-a")
        db.metadata().putHideRule(rule)
        rejects { db.metadata().putHideRule(rule.copy(ruleId = "duplicate")) }
        db.metadata().putBatch(BatchEntity("batch-a", 1))
        val transfer = TransferQueueEntity("file-a", "batch-a", "media-a", 0)
        db.metadata().putTransfer(transfer)
        rejects { db.metadata().putTransfer(transfer.copy(fileId = "duplicate", mediaId = "media-b")) }
        val receipt = ReceiptEntity("receipt-a", "media-a", "file-a", "demo-ciemnia", "a".repeat(64), "Demo/demo.png", ReceiptVia.DEDUP, 1)
        db.metadata().putReceipt(receipt)
        rejects { db.metadata().putReceipt(receipt.copy(receiptId = "duplicate")) }
        assertEquals(album(), db.media().album("album-a"))
        assertNull(db.media().album("duplicate"))
        assertEquals(listOf(rule), db.metadata().hideRules())
        assertEquals(listOf(transfer), db.metadata().transfers("batch-a"))
        assertEquals(listOf(receipt), db.metadata().receipts("media-a"))
    }

    @Test
    fun foreignKeysRejectOrphansAndFlowObservesUpdates() = runBlocking {
        val db = open()
        try {
            db.metadata().putFavorite(FavoriteEntity("missing", 1))
            fail("Orphan metadata was accepted")
        } catch (_: android.database.sqlite.SQLiteConstraintException) { }
        val ready = CompletableDeferred<Unit>()
        val changed = async {
            withTimeout(5000) { db.media().observeAlbums().first { albums ->
                if (albums.isEmpty()) ready.complete(Unit)
                albums.any { it.albumId == "album-a" }
            } }
        }
        withTimeout(5000) { ready.await() }
        db.media().putAlbum(album())
        assertEquals(album(), changed.await().single())
    }

    @Test
    fun unsupportedVersionFailsWithoutDiscardingMetadata() = runBlocking {
        val db = open()
        db.media().putAlbum(album())
        db.media().putItems(listOf(item()))
        db.metadata().putFavorite(FavoriteEntity("media-a", 100))
        db.close()
        val unsupportedVersion = SQLiteDatabase.openDatabase(context.getDatabasePath(databaseName).path, null,
            SQLiteDatabase.OPEN_READWRITE).use {
            val nextVersion = it.version + 1
            it.version = nextVersion
            nextVersion
        }
        val incompatible = open()
        try {
            incompatible.media().album("album-a")
            fail("Missing migration was accepted")
        } catch (error: IllegalStateException) {
            assertTrue(error.message.orEmpty(), error.message.orEmpty().contains("migration", ignoreCase = true))
        }
        incompatible.close()
        SQLiteDatabase.openDatabase(context.getDatabasePath(databaseName).path, null, SQLiteDatabase.OPEN_READONLY).use {
            assertEquals(unsupportedVersion, it.version)
            it.rawQuery("SELECT mediaId FROM favorites", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("media-a", cursor.getString(0))
                assertFalse(cursor.moveToNext())
            }
        }
    }

    @Test fun migrationThreeToFourPreservesCompletedMetadataAndSyncPosition() = runBlocking {
        migrations.createDatabase(databaseName, 3).apply {
            execSQL("INSERT INTO index_sync VALUES ('demo', 'v3', 42)")
            close()
        }
        migrations.runMigrationsAndValidate(databaseName, 4, true, MediaIndex.MIGRATION_3_4).use { db ->
            db.query("SELECT generation FROM index_sync WHERE volumeName = 'demo'").use {
                assertTrue(it.moveToFirst())
                assertEquals(42L, it.getLong(0))
            }
        }
        // Only the later full resync for download dates resets it (D-433).
        assertEquals(-1L, open().media().sync("demo")!!.generation)
    }
}
