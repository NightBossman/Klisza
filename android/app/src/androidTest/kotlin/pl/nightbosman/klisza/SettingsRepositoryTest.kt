package pl.nightbosman.klisza

import androidx.datastore.core.CorruptionException
import androidx.datastore.preferences.core.*
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.model.*

class SettingsRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "settings-b2-${UUID.randomUUID()}.preferences_pb")
    private var job = SupervisorJob()
    private fun store() = PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) { file }

    @After
    fun close() = runBlocking {
        job.cancelAndJoin()
        check(!file.exists() || file.delete())
    }

    @Test
    fun defaultsMatchSpecificationAndStoreIsSharedByApplication() = runBlocking {
        val value = SettingsRepository(store()).settings.first()
        assertEquals(ThemeMode.LIGHT, value.themeMode)
        assertEquals(4, value.gridDensity.columns)
        assertEquals(3, value.albumColumns)
        assertFalse(value.albumList)
        assertEquals(ViewerChrome.VISIBLE, value.viewerChrome)
        assertFalse(value.videoMuted)
        assertTrue(value.sendNotice); assertTrue(value.screenshotSources)
        assertEquals(SortField.DATE, value.sortField)
        assertEquals(SortDirection.DESCENDING, value.sortDirection)
        assertEquals(AlbumSort.LAST_ITEM, value.albumSort)
        assertFalse(value.sparseBadges); assertFalse(value.dynamicColors)
        assertFalse(value.showHidden); assertFalse(value.includeHiddenInStats); assertFalse(value.smallImageFilter)
        assertEquals(200, value.smallImageThresholdPx)
        assertEquals(30, value.trashRetention)
        assertEquals(AddToAlbumAction.ASK, value.addToAlbumAction)
        assertEquals(DeleteWarningLevel.ARCHIVED_ONLY, value.deleteWarningLevel)
        assertEquals(50_000_000L, value.cleanerLargeBytes)
        assertEquals(60, value.cleanerUnopenedDays); assertEquals(90, value.cleanerScreenshotDays)
        assertEquals(200, value.cleanerTinyPx)
        assertEquals(QueueMode.IMMEDIATE, value.queueMode)
        assertEquals("", value.manualAddress)
        assertFalse(value.onboardingCompleted)
        val app = context.applicationContext as KliszaApplication
        assertSame(app.settings, app.settings)
        assertSame(app.mediaIndex, app.mediaIndex)
    }

    @Test
    fun everySettingSurvivesReopenIncludingNeverExpire() = runBlocking {
        val expected = AppSettings(ThemeMode.DARK, GridDensity.COLS_12, 2, ViewerChrome.HIDDEN,
            SortField.SIZE, SortDirection.ASCENDING, AlbumSort.COUNT, true, true, true, true, true,
            300, null, AddToAlbumAction.COPY, DeleteWarningLevel.ALL, 70_000_000, 75, 120, 250,
            QueueMode.MANUAL, "demo.invalid", true, true, true, true, videoMuted = true, albumList = true,
            sendNotice = false, screenshotSources = false)
        val repository = SettingsRepository(store())
        repository.update { expected }
        assertEquals(expected, repository.settings.first())
        job.cancelAndJoin()
        job = SupervisorJob()
        val reopened = SettingsRepository(store())
        assertEquals(expected, reopened.settings.first())
        reopened.update { it.copy(themeMode = ThemeMode.SYSTEM, gridDensity = GridDensity.COLS_8, trashRetention = 17) }
        assertEquals(expected.copy(themeMode = ThemeMode.SYSTEM, gridDensity = GridDensity.COLS_8, trashRetention = 17), reopened.settings.first())
    }

    @Test
    fun concurrentUpdatesAreAtomicAndPreserveUnknownKeys() = runBlocking {
        val dataStore = store()
        val future = stringPreferencesKey("future_setting")
        dataStore.edit { it[future] = "keep" }
        val repository = SettingsRepository(dataStore)
        coroutineScope {
            repeat(40) { launch(Dispatchers.Default) { repository.update { it.copy(cleanerLargeBytes = it.cleanerLargeBytes + 1) } } }
            launch { repository.update { it.copy(showHidden = true) } }
        }
        assertEquals(50_000_040L, repository.settings.first().cleanerLargeBytes)
        assertTrue(repository.settings.first().showHidden)
        assertEquals("keep", dataStore.data.first()[future])
    }

    @Test
    fun recentAlbumTargetsPersistInUseOrderAndKeepEightUniqueEntries() = runBlocking {
        val repository = SettingsRepository(store())
        assertTrue(repository.recentAlbumTargets.first().isEmpty())
        repeat(10) { repository.rememberAlbumTarget("target-$it") }
        repository.rememberAlbumTarget("target-5")
        repository.update { it.copy(showHidden = true) }
        job.cancelAndJoin()
        job = SupervisorJob()
        val reopened = SettingsRepository(store())
        assertEquals(listOf(5, 9, 8, 7, 6, 4, 3, 2).map { "target-$it" }, reopened.recentAlbumTargets.first())
        assertTrue(reopened.settings.first().showHidden)
    }

    @Test
    fun invalidValuesFallBackIndividuallyWhileFileCorruptionIsReported() = runBlocking {
        val dataStore = store()
        dataStore.edit {
            it[stringPreferencesKey("theme_mode")] = "FUTURE_THEME"
            it[intPreferencesKey("album_columns")] = -1
            it[intPreferencesKey("trash_retention_days")] = -1
            it[intPreferencesKey("small_image_threshold_px")] = 0
            it[stringPreferencesKey("sparse_badges")] = "old-format"
            it[stringPreferencesKey("queue_mode")] = QueueMode.MANUAL.name
        }
        assertEquals(AppSettings(queueMode = QueueMode.MANUAL), SettingsRepository(dataStore).settings.first())
        job.cancelAndJoin()
        file.writeBytes(byteArrayOf(-1, -1, -1))
        job = SupervisorJob()
        try {
            SettingsRepository(store()).settings.first()
            fail("Corrupt preferences were silently reset")
        } catch (_: CorruptionException) { }
    }
}
