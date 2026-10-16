package pl.nightbosman.klisza

import android.annotation.SuppressLint
import android.os.Process
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.*
import androidx.work.testing.TestListenableWorkerBuilder
import java.io.IOException
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.model.*

class EnrichmentWorkTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, MediaIndex::class.java).build()
    private fun worker(perform: suspend () -> Boolean) = TestListenableWorkerBuilder<MediaEnrichmentWorker>(context)
        .setWorkerFactory(EnrichmentWorkerFactory(perform)).build()
    private suspend fun seed() = IndexSyncStore(db).apply("demo", listOf(
        MediaStoreRecord(1, "Pictures/Demo/1.png", "1.png", MediaType.IMAGE, "image/png", 100,
            modifiedAtMs = 1_791_028_800_000, generation = 1)))
    @After fun close() = db.close()

    @Test fun restoredWorkerUsesTheFactoryAndCommittedItemsAreNotReadAgain() = runBlocking {
        seed()
        var reads = 0
        fun queue() = MediaEnrichmentQueue(db, { item ->
            reads++
            MediaEnrichmentStore(db).apply(item, DetectedFormat.PNG, null, null, complete = true)
        }, pause = {})
        assertEquals(ListenableWorker.Result.success(), worker { queue().drain().pending == 0 }.doWork())
        assertEquals(ListenableWorker.Result.success(), worker { queue().drain().pending == 0 }.doWork())
        assertEquals(1, reads)
    }

    @Test fun failedFileRetriesWithoutMarkingCompletionThenRecovers() = runBlocking {
        seed()
        val broken = MediaEnrichmentQueue(db, { throw IOException("Synthetic file unavailable") }, pause = {})
        assertEquals(ListenableWorker.Result.retry(), worker { broken.drain().pending == 0 }.doWork())
        assertEquals(1, db.media().pendingEnrichmentCount(1))
        assertEquals(ListenableWorker.Result.retry(), worker { throw IOException("Synthetic database unavailable") }.doWork())
        val recovered = MediaEnrichmentQueue(db, { item ->
            MediaEnrichmentStore(db).apply(item, DetectedFormat.PNG, null, null, complete = true)
        }, pause = {})
        assertEquals(ListenableWorker.Result.success(), worker { recovered.drain().pending == 0 }.doWork())
    }

    @Test fun stoppingTheWorkerPropagatesCancellationAndLeavesPendingWork() = runBlocking {
        seed()
        val started = CompletableDeferred<Unit>()
        val queue = MediaEnrichmentQueue(db, { started.complete(Unit); awaitCancellation() }, pause = {})
        val job = launch { worker { queue.drain().pending == 0 }.doWork() }
        withTimeout(5000) { started.await() }
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
        assertEquals(1, db.media().pendingEnrichmentCount(1))
    }

    @Test fun revokedAccessStopsBackgroundRetriesAndOpeningCanResumeLater() = runBlocking {
        seed()
        assertEquals(ListenableWorker.Result.success(), worker { throw SecurityException("Synthetic revoked access") }.doWork())
        assertEquals(1, db.media().pendingEnrichmentCount(1))
        assertEquals(ListenableWorker.Result.retry(), worker { false }.doWork())
    }

    @SuppressLint("RestrictedApi")
    @Test fun separateRequestsImplementChargingOrBatteryNotLowWithoutNetworkOrIdle() {
        // Inspecting the submitted WorkSpec verifies the actual system constraints.
        val requests = EnrichmentWork.requests()
        assertEquals(2, requests.map { it.first }.distinct().size)
        val specs = requests.map { it.second.workSpec }
        assertEquals(setOf(true to false, false to true), specs.map {
            it.constraints.requiresCharging() to it.constraints.requiresBatteryNotLow()
        }.toSet())
        for (spec in specs) {
            assertEquals(MediaEnrichmentWorker::class.java.name, spec.workerClassName)
            assertEquals(NetworkType.NOT_REQUIRED, spec.constraints.requiredNetworkType)
            assertFalse(spec.constraints.requiresDeviceIdle())
            assertEquals(BackoffPolicy.EXPONENTIAL, spec.backoffPolicy)
            assertEquals(30_000L, spec.backoffDelayDuration)
        }
    }

    @Test fun contentReaderExecutorHasAndroidBackgroundPriority() = runBlocking {
        assertEquals(Process.THREAD_PRIORITY_BACKGROUND, withContext(EnrichmentDispatcher.io) {
            Process.getThreadPriority(Process.myTid())
        })
    }
}
