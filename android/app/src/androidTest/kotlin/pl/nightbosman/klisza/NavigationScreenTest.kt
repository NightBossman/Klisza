package pl.nightbosman.klisza

import android.content.ContentUris
import android.content.ContentValues
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.data.AlbumEntity
import pl.nightbosman.klisza.core.data.AlbumRepository
import pl.nightbosman.klisza.core.data.FavoriteEntity
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.MediaEnrichmentStore
import pl.nightbosman.klisza.core.data.MediaItemEntity
import pl.nightbosman.klisza.core.data.SourceAppEntity
import pl.nightbosman.klisza.core.data.TrashEntity
import pl.nightbosman.klisza.core.data.TransferQueue
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.files.AlbumTransfers
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.*
import pl.nightbosman.klisza.albums.AlbumsTab
import pl.nightbosman.klisza.albums.AlbumsViewModel
import pl.nightbosman.klisza.ciemnia.CiemniaViewModel
import pl.nightbosman.klisza.core.transfer.PairingStore
import pl.nightbosman.klisza.photos.PhotosTab
import pl.nightbosman.klisza.photos.PhotosViewModel
import pl.nightbosman.klisza.photos.TileBadgeDescription
import pl.nightbosman.klisza.onboarding.*
import pl.nightbosman.klisza.stats.StatsRepository

class NavigationScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val job = SupervisorJob()
    private val models = ViewModelStore()
    private var file: File? = null
    private var mediaIndex: MediaIndex? = null
    private val navigation = NavigationViewModel(SavedStateHandle())
    private fun text(id: Int) = PolishFormats.text(compose.activity.getString(id))
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun tapWindow(window: View, x: Float, y: Float) = InstrumentationRegistry.getInstrumentation().runOnMainSync {
        val start = SystemClock.uptimeMillis()
        for ((action, time) in listOf(MotionEvent.ACTION_DOWN to start, MotionEvent.ACTION_UP to start + 50)) {
            val event = MotionEvent.obtain(start, time, action, x, y, 0)
            window.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    @After fun close() = runBlocking {
        compose.runOnUiThread { models.clear() }
        job.cancelAndJoin()
        mediaIndex?.close()
        file?.let { check(!it.exists() || it.delete()) }
        Unit
    }

    private fun renderApp(items: List<MediaItemEntity> = emptyList(), animations: Boolean = true,
        onHaptic: ((HapticFeedbackType) -> Unit)? = null, albums: List<AlbumEntity> = emptyList(), enableTrash: Boolean = false,
        ciemnia: CiemniaViewModel? = null, enableQueue: Boolean = false, onSystemBack: () -> Unit = {}) {
        val preferences = File(compose.activity.cacheDir, "navigation-${UUID.randomUUID()}.preferences_pb")
        file = preferences
        val repository = SettingsRepository(PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) { preferences })
        val dao = if (items.isEmpty()) null else Room.inMemoryDatabaseBuilder(compose.activity, MediaIndex::class.java)
            .build().also { mediaIndex = it }.media()
        runBlocking {
            repository.update {
                if (items.isEmpty()) it.copy(onboardingCompleted = true)
                else it.copy(onboardingCompleted = true, sortField = SortField.NAME, sortDirection = SortDirection.ASCENDING)
            }
            albums.forEach { dao?.putAlbum(it) }
            dao?.putItems(items)
            mediaIndex?.metadata()?.putSourceApp(SourceAppEntity("com.instagram.android", "Instagram", null, 0))
        }
        lateinit var onboarding: OnboardingViewModel
        compose.runOnUiThread {
            onboarding = OnboardingViewModel(repository, object : PermissionAccess {
                override fun snapshot() = MediaAccess(true, true, allFiles = enableTrash)
                override fun open(target: AccessTarget) = false
            }, SavedStateHandle(), flowOf(InitialIndexState.Ready(0)))
            models.put("onboarding", onboarding)
            compose.activity.onBackPressedDispatcher.addCallback(compose.activity, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = onSystemBack()
            })
            val photos = dao?.let {
                PhotosViewModel(it, repository.settings, mediaIndex?.metadata()).also { model -> models.put("photos", model) }
            }
            val albumsModel = mediaIndex?.let {
                AlbumsViewModel(it.media(), AlbumRepository(it), repository).also { model -> models.put("albums", model) }
            }
            val transfers = mediaIndex?.takeIf { enableTrash }?.let { AlbumTransfers(compose.activity, it, Mutex()) }
            val ciemniaModel = if (enableQueue) {
                val context = compose.activity.applicationContext
                CiemniaViewModel(context, PairingStore(context), TransferQueue(requireNotNull(mediaIndex)))
                    .also { models.put("ciemnia", it) }
            } else ciemnia
            compose.activity.setContent {
                val feedback = if (onHaptic == null) LocalHapticFeedback.current else remember {
                    object : HapticFeedback {
                        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = onHaptic(hapticFeedbackType)
                    }
                }
                KliszaTheme {
                    CompositionLocalProvider(LocalKliszaAnimationsEnabled provides animations,
                        LocalHapticFeedback provides feedback) {
                        KliszaApp(onboarding, {}, navigation = navigation, photosViewModel = photos,
                            albumsViewModel = albumsModel, albumTransfers = transfers,
                            stats = remember { mediaIndex?.let { StatsRepository(it, transfers?.hiding) } },
                            ciemnia = ciemniaModel)
                    }
                }
            }
        }
        compose.waitUntil(10_000) { !onboarding.state.value.visible }
        compose.onNodeWithTag("tab_PHOTOS").assertIsSelected()
    }

    @Test fun statsRecordsOpenAndRevealAnOffscreenTileInItsAlbum() {
        val album = AlbumEntity("stats-demo", "external_primary", "Pictures/Demo/", "Demo")
        val items = (1..90).map { number ->
            val name = "Demo_%03d.jpg".format(number)
            MediaItemEntity("stats-$number", album.volumeName, number.toLong(), album.path + name, name,
                MediaType.IMAGE, "image/jpeg", album.albumId, 1_000, width = 800, height = 600,
                modifiedAtMs = 1_700_000_000_000, takenAt = 1_700_000_000_000 - number * 86_400_000L)
        }
        renderApp(items, animations = false, albums = listOf(album))
        compose.onNodeWithContentDescription(text(R.string.gallery_menu)).performClick()
        compose.onNodeWithText(text(R.string.stats_title)).performClick()
        waitForTag("stats_scroll")
        val open = "stats_IMAGE_OLDEST_open"
        compose.onNodeWithTag("stats_scroll").performScrollToNode(hasTestTag(open))
        compose.onNodeWithTag(open).performClick()
        waitForTag("viewer_page_stats-90")
        compose.onNodeWithTag("viewer_page_stats-90").assertIsDisplayed()
        back()
        val reveal = "stats_IMAGE_OLDEST_reveal"
        compose.onNodeWithTag("stats_scroll").performScrollToNode(hasTestTag(reveal))
        compose.onNodeWithTag(reveal).performClick()
        compose.waitUntil(10_000) { navigation.state.value.albumId == album.albumId && navigation.state.value.gridTarget == null }
        compose.onNodeWithTag("album_detail").assertIsDisplayed()
        compose.onNodeWithTag("tile_stats-90").assertIsDisplayed()
    }

    @Test fun statsAndSettingsShareTheHiddenMediaPreference() {
        val album = AlbumEntity("stats-hidden", "external_primary", "Pictures/Demo/", "Demo", hideScope = HideScope.APP)
        val item = MediaItemEntity("record", album.volumeName, 1, album.path + "demo.jpg", "demo.jpg",
            MediaType.IMAGE, "image/jpeg", album.albumId, 1_000, modifiedAtMs = 1_700_000_000_000)
        renderApp(listOf(item), albums = listOf(album), animations = false)
        compose.onNodeWithContentDescription(text(R.string.gallery_menu)).performClick()
        compose.onNodeWithText(text(R.string.stats_title)).performClick()
        waitForTag("stats_scroll")
        val toggle = compose.onNodeWithText(text(R.string.stats_include_hidden))
        toggle.assertIsOff().performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText(text(R.string.stats_include_hidden)) and
                SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(text(R.string.stats_all_items) + " · 1").assertIsDisplayed()
        back()
        compose.onNodeWithContentDescription(text(R.string.gallery_menu)).performClick()
        compose.onNodeWithText(text(R.string.settings_title)).performClick()
        compose.onNodeWithText(text(R.string.settings_stats_include_hidden)).performScrollTo().assertIsOn()
    }

    @Test fun statsRefreshCameraAnalysisAndJumpToTheChosenMonthFromNameSort() {
        val album = AlbumEntity("month-demo", "external_primary", "Pictures/Demo/", "Demo")
        val january = LocalDate.of(2024, 1, 15)
        val items = (0..36).map { index ->
            val date = if (index == 0) january else LocalDate.of(2024, 2, 1).plusDays(index.toLong())
            val name = "Demo_$index.jpg"
            val time = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            MediaItemEntity("month-$index", album.volumeName, index.toLong() + 1, album.path + name, name,
                MediaType.IMAGE, "image/jpeg", album.albumId, 1_000, width = 800, height = 600,
                modifiedAtMs = time, takenAt = time)
        }
        renderApp(items, animations = false, albums = listOf(album))
        compose.onNodeWithContentDescription(text(R.string.gallery_menu)).performClick()
        compose.onNodeWithText(text(R.string.stats_title)).performClick()
        waitForTag("stats_scroll")
        val progress = PolishFormats.text(compose.activity.getString(R.string.stats_analysis, 0))
        compose.onNodeWithTag("stats_scroll").performScrollToNode(hasText(progress))
        compose.onNodeWithText(progress).assertIsDisplayed()
        runBlocking {
            mediaIndex!!.media().putItems(items.map { it.copy(cameraModel = "Demo Camera", enrichmentVersion = MediaEnrichmentStore.VERSION) })
        }
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Demo Camera · 37")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(progress).assertDoesNotExist()
        val month = "stats_month_2024-01"
        compose.onNodeWithTag("stats_scroll").performScrollToNode(hasTestTag(month))
        compose.onNodeWithTag(month).assertHasClickAction().performClick()
        compose.waitUntil(10_000) { navigation.state.value.statsTimeline && navigation.state.value.monthTarget == null }
        compose.onNodeWithTag("tab_PHOTOS").assertIsSelected()
        compose.onNodeWithTag("date_header_${january.toEpochDay()}").assertIsDisplayed()
        compose.onNodeWithTag("tile_month-0").assertIsDisplayed()
    }

    @Test fun viewerAndSelectionMoveToTrashImmediatelyWithUndo() {
        assumeTrue("All-files access is required", Environment.isExternalStorageManager())
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val resolver = context.contentResolver
        val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
        val images = MediaStore.Images.Media.getContentUri(volume)
        val folder = "Pictures/KliszaTest-${UUID.randomUUID()}/"
        val filename = "photo.webp"
        val album = AlbumEntity("trash-source", volume, folder, "Źródło", FolderClass.OWN)
        val uri = requireNotNull(resolver.insert(images, ContentValues().apply {
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/webp")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        try {
            requireNotNull(resolver.openOutputStream(uri)).use { output ->
                instrumentation.context.assets.open("animated.webp").use { it.copyTo(output) }
            }
            assertEquals(1, resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null))
            val columns = arrayOf(MediaStore.MediaColumns.GENERATION_MODIFIED, MediaStore.MediaColumns.SIZE)
            val item = requireNotNull(resolver.query(uri, columns, null, null, null)).use { row ->
                check(row.moveToFirst())
                MediaItemEntity("trash-photo", volume, ContentUris.parseId(uri), folder + filename, filename, MediaType.IMAGE,
                    "image/webp", album.albumId, row.getLong(1), modifiedAtMs = 0, generationModified = row.getLong(0))
            }
            renderApp(listOf(item), animations = false, albums = listOf(album), enableTrash = true)
            waitForTag("tile_trash-photo")
            compose.onNodeWithTag("tile_trash-photo").performClick()
            waitForTag("viewer_trash")
            val queue = TransferQueue(requireNotNull(mediaIndex))
            val batchId = runBlocking {
                queue.enqueue(listOf(item.mediaId))
                requireNotNull(queue.nextBatch()).batchId
            }
            compose.onNodeWithTag("viewer_trash").performClick()
            waitForTag("delete_transfer_review")
            compose.onNodeWithText(text(R.string.delete_transfer_after_receipt)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(text(R.string.add_album_cancel)).performScrollTo().performClick()
            compose.onNodeWithTag("viewer_trash").assertIsDisplayed()
            runBlocking { queue.discard(batchId, fileId = null, remove = false) }
            compose.onNodeWithTag("viewer_trash").performClick()
            waitForTag("trash_confirm_dialog")
            compose.onNodeWithText(text(R.string.add_album_cancel)).performClick()
            compose.waitUntil(5_000) { compose.onAllNodesWithTag("trash_confirm_dialog").fetchSemanticsNodes().isEmpty() }
            assertEquals("trash-photo", navigation.state.value.viewer?.mediaId)
            compose.onNodeWithTag("viewer_trash").performClick()
            confirmTrash()
            compose.waitUntil(8_000) { navigation.state.value.viewer == null }
            undoTrashInGallery()

            compose.onNodeWithTag("tile_trash-photo").performTouchInput { longClick() }
            waitForTag("selection_trash")
            compose.onNodeWithTag("selection_trash").performClick()
            confirmTrash()
            undoTrashInGallery()

            compose.onNodeWithTag("tile_trash-photo").performTouchInput { longClick() }
            compose.onNodeWithTag("selection_trash").performClick()
            confirmTrash()
            compose.waitUntil(10_000) {
                navigation.state.value.selected.isEmpty() &&
                    compose.onAllNodesWithTag("tile_trash-photo").fetchSemanticsNodes().isEmpty()
            }
            openTrash()
            waitForTag("trash_tile_trash-photo")
            compose.onNodeWithTag("trash_tile_trash-photo").performClick().assertIsOn()
            compose.onNodeWithTag("trash_restore").performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText(text(R.string.trash_restored)).fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithTag("trash_tile_trash-photo").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithText(text(R.string.trash_empty)).assertIsDisplayed()
            assertEquals(item.path, runBlocking { mediaIndex?.media()?.item(item.mediaId)?.path })

            back()
            compose.runOnUiThread { navigation.openAlbum(album.albumId) }
            waitForTag("album_detail")
            val menu = compose.activity.getString(R.string.claim_folder_menu, album.name)
            compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription(menu).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription(menu).performClick()
            compose.onNodeWithTag("album_delete").performClick()
            waitForTag("album_delete_dialog")
            compose.onNodeWithText(text(R.string.album_delete_remove_folder)).assertIsDisplayed()
            compose.onNodeWithTag("album_delete_confirm").performClick()
            compose.waitUntil(10_000) { navigation.state.value.albumId == null }
            openTrash()
            waitForTag("trash_tile_trash-photo")
            compose.onNodeWithTag("trash_empty_action").performClick()
            compose.onNodeWithTag("trash_delete_confirm").performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText(text(R.string.trash_deleted)).fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithTag("trash_tile_trash-photo").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithText(text(R.string.trash_empty)).assertIsDisplayed()
        } finally {
            val entry = mediaIndex?.let { runBlocking { it.metadata().trash("trash-photo") } }
            val root = requireNotNull(context.getSystemService(android.os.storage.StorageManager::class.java)
                .primaryStorageVolume.directory)
            entry?.let { File(root, it.trashedPath).delete() }
            resolver.delete(images, "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
                arrayOf(folder, filename))
            File(root, folder).delete()
        }
    }

    @Test fun trashShowsOneLockedPrivateTileAndOrdersTheRestByExpiry() {
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        fun item(id: String, path: String, private: Boolean = false) = MediaItemEntity(id, "demo", null,
            path, path.substringAfterLast('/'), MediaType.IMAGE, "image/jpeg", null, 42,
            modifiedAtMs = 0, isPrivate = private)
        val soon = item("soon", "Pictures/Demo/soon.jpg")
        val held = item("held", "Pictures/Demo/held.jpg")
        val secret = item("secret", "${PRIVATE_ALBUM_PATH}secret/secret.jpg", private = true)
        renderApp(listOf(held, secret, soon), animations = false, enableTrash = true)
        runBlocking {
            val metadata = checkNotNull(mediaIndex).metadata()
            for (item in listOf(held, secret, soon)) metadata.putTrash(TrashEntity(item.mediaId, null, item.path,
                item.displayName, "${trashPathFor(compose.activity.packageName)}${UUID.randomUUID()}.jpg",
                now - (if (item == soon) 27 else 29) * trashDayMs + 10_000 - trashDayMs / 2,
                now + (if (item == soon) 3 else 1) * day, isExpiryHeld = item == held))
        }
        openTrash()
        waitForTag("trash_private")
        compose.onNodeWithTag("trash_expiry_banner").assertIsDisplayed()
        compose.onNodeWithTag("trash_private").assert(hasText(compose.activity.getString(R.string.trash_private_count, "1")))
        compose.onNodeWithText(secret.displayName).assertDoesNotExist()
        compose.onNodeWithTag("trash_tile_secret").assertDoesNotExist()
        val first = compose.onNodeWithTag("trash_tile_soon")
        first.assert(hasText(compose.activity.getString(R.string.trash_expiry_days, "3")))
        val second = compose.onNodeWithTag("trash_tile_held")
        second.assert(hasText(text(R.string.trash_expiry_held)))
        val firstBounds = first.fetchSemanticsNode().boundsInRoot
        val secondBounds = second.fetchSemanticsNode().boundsInRoot
        assertTrue(firstBounds.top < secondBounds.top || firstBounds.top == secondBounds.top && firstBounds.left < secondBounds.left)
        compose.onNodeWithTag("trash_empty_action").performClick()
        compose.onNodeWithTag("trash_delete_dialog").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.trash_delete_private_remain)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.add_album_cancel)).performClick()
        first.performClick()
        compose.onNodeWithTag("trash_delete").performClick()
        compose.onNodeWithTag("trash_delete_confirm").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.add_album_cancel)).performClick()
        back()
        compose.runOnUiThread { navigation.open(GalleryScreen.PRIVATE_TRASH) }
        compose.onNodeWithText(text(R.string.private_locked)).assertIsDisplayed()
        compose.onNodeWithText(secret.displayName).assertDoesNotExist()
        back()
        compose.onNodeWithTag("trash_private").assertIsDisplayed()
    }

    private fun openTrash() {
        compose.onNodeWithTag("tab_ALBUMS").performClick()
        compose.onNodeWithTag("collection_TRASH").performClick()
        waitForTag("trash_screen")
    }

    private fun confirmTrash() {
        waitForTag("trash_confirm")
        compose.onNodeWithTag("trash_confirm").performClick()
    }

    private fun undoTrashInGallery() {
        val moved = hasText(text(R.string.trash_moved))
        compose.waitUntil(10_000) {
            compose.onAllNodes(moved).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("tile_trash-photo").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText(text(R.string.trash_moved)).assertIsDisplayed()
        compose.onNodeWithTag("tile_trash-photo").assertDoesNotExist()
        compose.onNodeWithText(text(R.string.add_album_undo)).performClick()
        waitForTag("tile_trash-photo")
        compose.waitUntil(5_000) { compose.onAllNodes(moved).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun albumSortAndViewerUseOnlyTheOpenAlbumAndBackReturnsToItsCard() {
        val camera = AlbumEntity("camera", "demo", "DCIM/Camera/", "Camera", FolderClass.SYSTEM)
        val own = AlbumEntity("own", "demo", "Pictures/Own/", "Album demonstracyjny", FolderClass.OWN)
        fun item(id: String, storeId: Long, album: AlbumEntity, bytes: Long) = MediaItemEntity(id, "demo", storeId,
            "${album.path}$id.jpg", "$id.jpg", MediaType.IMAGE, "image/jpeg", album.albumId, bytes, modifiedAtMs = 0)
        renderApp(listOf(item("a", 1, own, 10), item("b", 2, own, 42), item("outside", 3, camera, 100)),
            animations = false, albums = listOf(camera, own))
        compose.onNodeWithTag("tab_ALBUMS").performClick()
        waitForTag("album_card_own")
        compose.onNodeWithTag("albums_content").performScrollToNode(hasTestTag("album_card_own"))
        compose.onNodeWithTag("album_card_own").performClick()
        waitForTag("tile_a")
        compose.onNodeWithTag("tile_outside").assertDoesNotExist()
        val menu = compose.activity.getString(R.string.claim_folder_menu, own.name)
        compose.onNodeWithContentDescription(PolishFormats.text(menu)).performClick()
        compose.onNodeWithText(text(R.string.sort_title)).performClick()
        compose.onNodeWithTag("sort_SIZE").performClick()
        compose.onNodeWithTag("sort_DESCENDING").performClick()
        compose.onNodeWithTag("sort_apply").performClick()
        compose.waitUntil(5_000) {
            val a = compose.onNodeWithTag("tile_a").fetchSemanticsNode().boundsInRoot
            val b = compose.onNodeWithTag("tile_b").fetchSemanticsNode().boundsInRoot
            b.left < a.left
        }
        compose.onNodeWithTag("tile_b").performClick()
        compose.onNodeWithTag("viewer_page_b").performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) { navigation.state.value.viewer?.mediaId == "a" }
        back()
        compose.onNodeWithTag("tile_a").assertIsDisplayed()
        back()
        waitForTag("album_card_own")
        compose.onNodeWithTag("tab_ALBUMS").assertIsSelected()
    }

    @Test fun screenshotFilterScopesTheGridAndCanBeCleared() {
        val screenshots = AlbumEntity("screenshots", "demo", "Pictures/Screenshots/", "Screenshots", FolderClass.SYSTEM)
        fun item(id: String, storeId: Long, source: String?) = MediaItemEntity(id, "demo", storeId,
            "${screenshots.path}$id.jpg", "$id.jpg", MediaType.IMAGE, "image/jpeg", screenshots.albumId, 42,
            modifiedAtMs = 0, sourceApp = source)
        renderApp(listOf(item("instagram", 1, "com.instagram.android"), item("unknown", 2, null)),
            animations = false, albums = listOf(screenshots))
        compose.onNodeWithTag("tab_ALBUMS").performClick()
        compose.onNodeWithTag("collection_SCREENSHOTS").performClick()
        waitForTag("tile_unknown")
        waitForTag("screenshot_sources")
        compose.onNodeWithText("Instagram").performClick()
        waitForTag("tile_instagram")
        compose.onNodeWithTag("tile_unknown").assertDoesNotExist()
        compose.onNodeWithText(text(R.string.albums_sources_all)).performClick()
        waitForTag("tile_unknown")
        compose.onNodeWithText("Instagram").performClick()
        waitForTag("tile_instagram")
        compose.onNodeWithTag("album_menu").performClick()
        compose.onNodeWithTag("screenshot_sources_toggle").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("screenshot_sources").fetchSemanticsNodes().isEmpty() }
        waitForTag("tile_unknown")
        compose.onNodeWithTag("album_menu").performClick()
        compose.onNodeWithTag("screenshot_sources_toggle").performClick()
        waitForTag("screenshot_sources")
    }

    @Test fun selectionAddsOnlyNewFavoritesAndUndoLeavesExistingOnesInPlace() {
        val own = AlbumEntity("own", "demo", "Pictures/Own/", "Własny", FolderClass.OWN)
        val app = AlbumEntity("app", "demo", "Pictures/Instagram/", "Instagram", FolderClass.APP)
        fun item(id: String, storeId: Long) = MediaItemEntity(id, "demo", storeId,
            "${own.path}$id.jpg", "$id.jpg", MediaType.IMAGE, "image/jpeg", own.albumId, 42, modifiedAtMs = 0)
        renderApp(listOf(item("a", 1), item("b", 2)), animations = false, albums = listOf(own, app))
        val metadata = checkNotNull(mediaIndex).metadata()
        runBlocking { metadata.putFavorite(FavoriteEntity("a", 1)) }
        compose.onNodeWithTag("tile_a").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithTag("tile_b").performClick()
        compose.onNodeWithTag("selection_add_album").performClick()
        waitForTag("add_album_sheet")
        val sheet = compose.onNodeWithTag("add_album_sheet")
        sheet.performScrollToNode(hasTestTag("add_album_folder_own"))
        compose.onNodeWithTag("add_album_folder_own").assert(hasText(text(R.string.add_album_current)))
        compose.onNodeWithTag("add_album_folder_app").assertDoesNotExist()
        compose.onNodeWithTag("add_album_search").assertDoesNotExist()
        val showAll = text(R.string.add_album_show_folders)
        sheet.performScrollToNode(hasText(showAll))
        compose.onNodeWithText(showAll).performClick()
        sheet.performScrollToNode(hasTestTag("add_album_folder_app"))
        compose.onNodeWithTag("add_album_folder_app").assertIsDisplayed()
        sheet.performScrollToNode(hasTestTag("add_album_favorites"))
        compose.onNodeWithTag("add_album_favorites").performClick()
        val undo = text(R.string.add_album_undo)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(undo).fetchSemanticsNodes().isNotEmpty() }
        assertNotNull(runBlocking { metadata.favorite("b") })
        compose.onNodeWithText(undo).performClick()
        compose.waitUntil(5_000) { runBlocking { metadata.favorite("b") == null } }
        assertEquals(FavoriteEntity("a", 1), runBlocking { metadata.favorite("a") })
        compose.onNodeWithTag("selection_add_album").performClick()
        waitForTag("add_album_recent")
        compose.onNodeWithTag("add_album_recent").assertIsDisplayed()
    }

    @Test fun viewerAlbumSheetSearchesByNameAndKeepsVirtualCollectionsOut() {
        val camera = AlbumEntity("camera", "demo", "DCIM/Camera/", "Camera", FolderClass.SYSTEM)
        val folders = List(20) {
            AlbumEntity("demo-$it", "demo", "Pictures/Demo-$it/", "Folder $it", FolderClass.OWN)
        }
        val item = MediaItemEntity("a", "demo", 1, "${camera.path}a.jpg", "a.jpg", MediaType.IMAGE,
            "image/jpeg", camera.albumId, 42, modifiedAtMs = 0)
        renderApp(listOf(item), animations = false, albums = listOf(camera) + folders)
        compose.onNodeWithTag("tile_a").performClick()
        compose.onNodeWithContentDescription(text(R.string.viewer_options)).performClick()
        compose.onNodeWithText(text(R.string.add_to_album)).performClick()
        waitForTag("add_album_search")
        val sheet = compose.onNodeWithTag("add_album_sheet")
        sheet.performScrollToNode(hasTestTag("add_album_folder_camera"))
        compose.onNodeWithTag("add_album_folder_camera").assert(hasText(text(R.string.add_album_current)))
        compose.onNodeWithText(text(R.string.albums_videos)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.albums_screenshots)).assertDoesNotExist()
        sheet.performScrollToNode(hasTestTag("add_album_search"))
        compose.onNodeWithTag("add_album_search").performTextInput("Folder 19")
        sheet.performScrollToNode(hasTestTag("add_album_folder_demo-19"))
        compose.onNodeWithTag("add_album_folder_demo-19").assertIsDisplayed()
        compose.onNodeWithTag("add_album_folder_demo-18").assertDoesNotExist()
    }

    private fun waitForTag(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun viewerCountsOnlyDisplayedVisitsThatLastASecond() {
        val preview = ThumbHashCodec.encode(1, 1, byteArrayOf(40, 80, 120, -1))
        fun item(id: String, storeId: Long) = MediaItemEntity(id, "demo", storeId,
            "Pictures/Demo/$id.jpg", "$id.jpg", MediaType.IMAGE, "image/jpeg", null, 42, modifiedAtMs = 0,
            thumbHash = preview)
        renderApp(listOf(item("first", 1), item("second", 2)), animations = false)
        fun opens(id: String) = runBlocking { mediaIndex!!.metadata().opens(id)?.openCount ?: 0L }
        val first = compose.onNodeWithTag("tile_first")
        waitForTag("tile_first")
        compose.mainClock.autoAdvance = false
        try {
            first.performClick()
            compose.mainClock.advanceTimeBy(600)
            compose.onNodeWithTag("viewer_page_first").assertIsDisplayed()
            assertEquals(0L, opens("first"))
            back()
            compose.mainClock.advanceTimeBy(1_200)
            assertEquals(0L, opens("first"))
        } finally { compose.mainClock.autoAdvance = true }

        first.performClick()
        compose.waitUntil(5_000) { opens("first") == 1L }
        assertEquals(0L, opens("second"))
        compose.onNodeWithTag("viewer_page_first").performTouchInput { click() }
        compose.mainClock.advanceTimeBy(1_200)
        assertEquals(1L, opens("first"))
        compose.onNodeWithTag("viewer_page_first").performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) { opens("second") == 1L }
        compose.onNodeWithTag("viewer_page_second").performTouchInput { swipeRight() }
        compose.waitUntil(5_000) { opens("first") == 2L }
    }

    @Test fun viewerAndSelectionToggleTheSameFavoritesAndPlayHapticsForWrites() {
        fun item(id: String, storeId: Long) = MediaItemEntity(id, "demo", storeId,
            "Pictures/Demo/$id.jpg", "$id.jpg", MediaType.IMAGE, "image/jpeg", null, 42, modifiedAtMs = 0)
        val feedback = mutableListOf<HapticFeedbackType>()
        renderApp(listOf(item("first", 1), item("second", 2)), animations = false, onHaptic = { feedback += it })
        fun awaitToggle(tag: String, state: ToggleableState) {
            val match = hasTestTag(tag) and SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)
            compose.waitUntil(5_000) { compose.onAllNodes(match).fetchSemanticsNodes().size == 1 }
        }
        fun checkFeedback(vararg events: KliszaHaptic) {
            val expected = mutableListOf<HapticFeedbackType>()
            val haptics = KliszaHaptics(android.os.Build.VERSION.SDK_INT >= 34) { expected += it }
            events.forEach(haptics::play)
            compose.runOnIdle { assertEquals(expected, feedback) }
        }
        val first = compose.onNodeWithTag("tile_first")
        val second = compose.onNodeWithTag("tile_second")
        first.performClick()
        compose.onNodeWithTag("viewer_page_first").performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) { navigation.state.value.viewer?.mediaId == "second" }
        compose.onNodeWithTag("viewer_favorite").assertIsOff().performClick()
        awaitToggle("viewer_favorite", ToggleableState.On)
        checkFeedback(KliszaHaptic.FAVORITE_ON)
        back()
        first.assert(SemanticsMatcher.expectValue(TileBadgeDescription, "IMAGE"))
        second.assert(SemanticsMatcher.expectValue(TileBadgeDescription, "IMAGE,FAVORITE"))

        first.performSemanticsAction(SemanticsActions.OnLongClick)
        second.performClick()
        val selectionFavorite = compose.onNodeWithTag("selection_favorite")
        awaitToggle("selection_favorite", ToggleableState.Indeterminate)
        compose.runOnIdle { feedback.clear() }
        selectionFavorite.assertIsDisplayed().performClick()
        awaitToggle("selection_favorite", ToggleableState.On)
        first.assert(SemanticsMatcher.expectValue(TileBadgeDescription, "IMAGE,FAVORITE"))
        selectionFavorite.performClick()
        awaitToggle("selection_favorite", ToggleableState.Off)
        first.assert(SemanticsMatcher.expectValue(TileBadgeDescription, "IMAGE"))
        second.assert(SemanticsMatcher.expectValue(TileBadgeDescription, "IMAGE"))
        checkFeedback(KliszaHaptic.FAVORITE_ON, KliszaHaptic.FAVORITE_OFF)
    }

    @Test fun gridTapSwipesInSortOrderAndViewerChromeCanBeToggledWithoutChangingTheDefault() {
        val screenshot = "Screenshot_2026-09-12-11-20-37-100_com.instagram.android.jpg"
        fun item(id: String, storeId: Long, name: String, app: String? = null) = MediaItemEntity(id, "demo", storeId,
            "Pictures/Demo/$name", name, MediaType.IMAGE, "image/jpeg", null, 42, modifiedAtMs = 0, sourceApp = app)
        renderApp(listOf(item("screen", 1, screenshot, "com.instagram.android"), item("first", 2, "demo.jpg")))
        compose.onNodeWithTag("tile_first").performTouchInput { click() }
        compose.onNodeWithTag("viewer_page_first").assertIsDisplayed().performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) { navigation.state.value.viewer?.mediaId == "screen" }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Zrzut ekranu · Instagram").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("viewer_bottom_bar").assertIsDisplayed()
        compose.onNodeWithTag("viewer_page_screen").performTouchInput { click(center) }
        compose.onNodeWithTag("viewer_header").assertDoesNotExist()
        compose.onNodeWithTag("viewer_bottom_bar").assertDoesNotExist()
        compose.onNodeWithTag("viewer_page_screen").performTouchInput { click(center) }
        compose.onNodeWithTag("viewer_header").assertIsDisplayed()
        val bar = compose.onNodeWithTag("viewer_bottom_bar").assertIsDisplayed()
        val buttons = listOf("viewer_edit", "viewer_favorite", "viewer_send", "viewer_trash", "viewer_details")
            .map { compose.onNodeWithTag(it).assertIsDisplayed().getBoundsInRoot() }
        assertEquals(buttons.sortedBy { it.left }, buttons)
        val gaps = buttons.zipWithNext { left, right -> (right.left - left.right).value }
        gaps.forEach { assertEquals(gaps.first(), it, 1f) }
        compose.onNodeWithContentDescription(text(R.string.viewer_hide_chrome)).assertDoesNotExist()
        val options = compose.onNodeWithTag("viewer_options").assertIsDisplayed().getBoundsInRoot()
        val root = compose.onRoot().getBoundsInRoot()
        assertTrue(options.right.value > root.right.value - 64f && options.top.value < 120f)
        assertTrue(bar.getBoundsInRoot().top > options.bottom)
        compose.onNodeWithTag("viewer_edit").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.viewer_edit_soon)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("viewer_page_screen").performTouchInput { click(center) }
        compose.onNodeWithTag("viewer_bottom_bar").assertDoesNotExist()
        back()
        compose.onNodeWithTag("tile_first").assertIsDisplayed().performClick()
        compose.onNodeWithTag("viewer_bottom_bar").assertIsDisplayed()
        back()
        compose.onNodeWithTag("tile_first").performTouchInput { longClick() }
        compose.waitUntil(5_000) { navigation.state.value.selected == setOf("first") }
        compose.onNodeWithTag("viewer").assertDoesNotExist()
    }

    @Test fun holdingAPhotoForOneAndAHalfSecondsCopiesItAndKeepsTheControls() {
        val resolver = compose.activity.contentResolver
        val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
        val name = "KliszaCopy-${UUID.randomUUID()}.jpg"
        val folder = "Pictures/KliszaViewerTests/"
        val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.getContentUri(volume), ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
        }))
        val clipboard = compose.activity.getSystemService(android.content.ClipboardManager::class.java)
        var previous: android.content.ClipData? = null
        try {
            checkNotNull(resolver.openOutputStream(uri)).use { output ->
                val bitmap = android.graphics.Bitmap.createBitmap(64, 48, android.graphics.Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.rgb(200, 120, 40))
                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, output))
            }
            val photo = MediaItemEntity("photo", volume, ContentUris.parseId(uri), "$folder$name", name,
                MediaType.IMAGE, "image/jpeg", null, 1, modifiedAtMs = 0)
            val neighbor = MediaItemEntity("next", "demo", 1, "Pictures/Demo/Next.jpg", "Next.jpg",
                MediaType.IMAGE, "image/jpeg", null, 42, modifiedAtMs = 0)
            renderApp(listOf(photo, neighbor))
            compose.runOnUiThread { previous = clipboard.primaryClip; clipboard.clearPrimaryClip() }
            compose.onNodeWithTag("tile_photo").performClick()
            val page = compose.onNodeWithTag("viewer_page_photo").assertIsDisplayed()
            page.performTouchInput { down(center); advanceEventTime(800); up() }
            compose.runOnIdle { assertEquals(null, clipboard.primaryClip) }
            compose.onNodeWithTag("viewer_bottom_bar").assertIsDisplayed()
            page.performTouchInput { down(center); advanceEventTime(1_700); up() }
            compose.runOnIdle {
                val clip = requireNotNull(clipboard.primaryClip)
                assertEquals(name, clip.description.label)
                assertEquals("image/jpeg", clip.description.getMimeType(0))
                assertEquals(ContentUris.parseId(uri), ContentUris.parseId(clip.getItemAt(0).uri))
            }
            compose.onNodeWithTag("viewer_bottom_bar").assertIsDisplayed()
            assertEquals("photo", navigation.state.value.viewer?.mediaId)
            back()
        } finally {
            compose.runOnUiThread {
                val restored = previous?.let { runCatching { clipboard.setPrimaryClip(it) }.isSuccess } == true
                if (!restored) clipboard.clearPrimaryClip()
            }
            check(resolver.delete(uri, null, null) == 1)
        }
    }

    @Test fun filmstripTapDragAndAccessibilitySeekKeepTheVideoPaused() {
        val context = compose.activity
        val resolver = context.contentResolver
        val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
        val name = "KliszaFilmstrip-${UUID.randomUUID()}.mp4"
        val folder = "Movies/KliszaViewerTests/"
        val uri = checkNotNull(resolver.insert(MediaStore.Video.Media.getContentUri(volume), ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        try {
            checkNotNull(resolver.openOutputStream(uri)).use { output ->
                context.assets.open("demo-media/landscape.mp4").use { it.copyTo(output) }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            val film = MediaItemEntity("film", volume, ContentUris.parseId(uri), "$folder$name", name,
                MediaType.VIDEO, "video/mp4", null, 1, modifiedAtMs = 0, durationMs = 2_000)
            val neighbor = MediaItemEntity("next", "demo", 1, "Pictures/Demo/Next.jpg", "Next.jpg",
                MediaType.IMAGE, "image/jpeg", null, 42, modifiedAtMs = 0)
            renderApp(listOf(film, neighbor), animations = false)
            compose.onNodeWithTag("tile_film").performClick()
            val filmstrip = compose.onNodeWithTag("viewer_filmstrip")
            val track = hasTestTag("viewer_filmstrip") and SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)
            compose.waitUntil(8_000) { compose.onAllNodes(track).fetchSemanticsNodes().isNotEmpty() }
            fun position() = filmstrip.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current

            filmstrip.assertIsDisplayed().performTouchInput { click(Offset(width * .75f, centerY)) }
            compose.waitUntil(5_000) { position() in 1_400f..1_600f }
            filmstrip.performTouchInput { swipe(Offset(width * .75f, centerY), Offset(width * .25f, centerY)) }
            compose.waitUntil(5_000) { position() in 400f..600f }
            assertEquals("film", navigation.state.value.viewer?.mediaId)
            filmstrip.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(1_250f)) }
            compose.waitUntil(5_000) { position() == 1_250f }
            val play = hasContentDescription(text(R.string.viewer_video_play))
            val page = compose.onNodeWithTag("viewer_page_film").fetchSemanticsNode().boundsInWindow
            val window = compose.activity.window.decorView
            compose.onNode(play).assertIsDisplayed().performClick()
            // A playing video redraws its playhead every frame, so Compose never idles: the pausing tap goes
            // straight to the window, and the button returns with the filmstrip only if that tap paused it.
            Thread.sleep(1_000)
            tapWindow(window, page.center.x, page.top + page.height * .35f)
            compose.waitUntil(5_000) { compose.onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
            filmstrip.assertIsDisplayed()

            compose.onNodeWithTag("viewer_page_film").performTouchInput { click(Offset(centerX, height * .35f)) }
            filmstrip.assertDoesNotExist()
            compose.onNodeWithContentDescription(text(R.string.viewer_video_play)).assertIsDisplayed()
            compose.onNodeWithTag("viewer_page_film").performTouchInput { click(Offset(centerX, height * .35f)) }
            filmstrip.assertIsDisplayed()
            back()
        } finally {
            check(resolver.delete(uri, null, null) == 1)
        }
    }

    @Test fun optionsAndDetailsFollowTheSettledMediaAndBackClosesTheSheetFirst() {
        val name = "IMG-20261120-WA0001.jpg"
        val timestamp = java.time.Instant.parse("2026-11-20T12:00:00Z").toEpochMilli()
        val photo = MediaItemEntity("first", "demo", 1, "Pictures/Demo/$name", name, MediaType.IMAGE,
            "image/jpeg", null, 42, modifiedAtMs = timestamp + 61_000, mediaStoreTakenAtMs = timestamp,
            detectedFormat = "PNG", sourceApp = "com.instagram.android")
        val film = MediaItemEntity("second", "demo", 2, "Movies/Demo/zzz.mp4", "zzz.mp4", MediaType.VIDEO,
            "video/mp4", null, 84, modifiedAtMs = timestamp)
        renderApp(listOf(photo, film), animations = false)
        compose.onNodeWithTag("tile_first").performClick()
        val options = compose.onNodeWithContentDescription(text(R.string.viewer_options))
        options.performClick()
        compose.onNodeWithText(text(R.string.viewer_wallpaper)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.watermark)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.viewer_share)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.viewer_open_with)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.viewer_details)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.viewer_options)).assertDoesNotExist()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.viewer_share)).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("viewer_details").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(text(R.string.details_date_disagreement)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("PNG").assertExists()
        compose.onNodeWithText("Instagram").assertExists()
        compose.onNodeWithText(text(R.string.details_date_file_name)).assertExists()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.onNodeWithTag("viewer_page_first").assertIsDisplayed().performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) { navigation.state.value.viewer?.mediaId == "second" }
        options.performClick()
        compose.onNodeWithText(text(R.string.viewer_wallpaper)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.watermark)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.viewer_share)).assertIsDisplayed()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.viewer_share)).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("viewer_edit").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(text(R.string.viewer_edit_soon_video)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun shortDownwardDragReturnsAndLongDragClosesTheSettledPage() {
        renderApp(viewerItems())
        val tile = compose.onNodeWithTag("tile_second")
        val before = tile.fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("tile_first").performClick()
        tile.assertDoesNotExist()
        val first = compose.onNodeWithTag("viewer_page_first")
        first.performTouchInput { swipe(center, center.copy(y = centerY + height * .08f)) }
        first.assertIsDisplayed()
        compose.onNodeWithTag("viewer_bottom_bar").assertIsDisplayed()
        first.performTouchInput { swipe(center, center.copy(y = centerY - height * .35f)) }
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.details_file)).fetchSemanticsNodes().isNotEmpty() }
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.details_file)).fetchSemanticsNodes().isEmpty() }
        first.assertIsDisplayed()
        first.performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) { navigation.state.value.viewer?.mediaId == "second" }
        compose.onNodeWithTag("viewer_page_second").performTouchInput {
            swipe(center, center.copy(y = centerY + height * .35f))
        }
        compose.onNodeWithTag("viewer").assertDoesNotExist()
        tile.assertIsDisplayed()
        assertEquals(before, tile.fetchSemanticsNode().boundsInRoot)
    }

    @Test fun downwardDragDismissesWithSystemAnimationsDisabled() {
        renderApp(viewerItems(), animations = false)
        compose.onNodeWithTag("tile_first").performClick()
        compose.onNodeWithTag("viewer_page_first").performTouchInput {
            swipe(center, center.copy(y = centerY + height * .35f))
        }
        compose.onNodeWithTag("viewer").assertDoesNotExist()
        compose.onNodeWithTag("tile_first").assertIsDisplayed()
    }

    @Test fun removingSettledItemAdvancesToNeighborAndSelectionShowsShare() {
        renderApp(viewerItems(), animations = false)
        compose.onNodeWithTag("tile_first").performTouchInput { longClick() }
        compose.onNodeWithTag("selection_share").assertIsDisplayed()
        back()
        compose.onNodeWithTag("tile_first").performClick()
        compose.onNodeWithTag("viewer_page_first").assertIsDisplayed()
        runBlocking {
            requireNotNull(mediaIndex).openHelper.writableDatabase
                .execSQL("UPDATE media_items SET isMissing = 1 WHERE mediaId = 'first'")
            requireNotNull(mediaIndex).invalidationTracker.refreshVersionsAsync()
        }
        compose.waitUntil(5_000) { navigation.state.value.viewer?.mediaId == "second" }
        compose.onNodeWithTag("viewer_page_second").assertIsDisplayed()
        runBlocking {
            requireNotNull(mediaIndex).openHelper.writableDatabase
                .execSQL("UPDATE media_items SET isMissing = 1 WHERE mediaId = 'second'")
            requireNotNull(mediaIndex).invalidationTracker.refreshVersionsAsync()
        }
        compose.waitUntil(5_000) { navigation.state.value.viewer == null }
    }

    private fun viewerItems() = listOf("first", "second").mapIndexed { index, id ->
        MediaItemEntity(id, "demo", index.toLong() + 1, "Pictures/Demo/$id.jpg", "$id.jpg",
            MediaType.IMAGE, "image/jpeg", null, 42, modifiedAtMs = 0)
    }

    private fun renderShell(scale: Float = 1f, theme: ThemeMode = ThemeMode.LIGHT, animations: Boolean = true,
        longContent: Boolean = false) {
        compose.runOnUiThread {
            compose.activity.setContent {
                val state by navigation.state.collectAsState()
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    KliszaTheme(theme) {
                        CompositionLocalProvider(LocalKliszaAnimationsEnabled provides animations) {
                            Surface { GalleryShell(state.tab, navigation::selectTab, {}, {}, photos = {
                                if (longContent) LazyColumn(Modifier.fillMaxSize().testTag("scroll_photos"),
                                    contentPadding = PaddingValues(top = LocalGalleryTopPadding.current),
                                    flingBehavior = rememberKliszaFlingBehavior()) {
                                    items(100) { Text(compose.activity.getString(R.string.onboarding_index_ready, "$it"),
                                        Modifier.fillMaxWidth().padding(KliszaSpacing.section).testTag("scroll_item_$it")) }
                                } else PhotosTab()
                            }, albums = { AlbumsTab() }) }
                        }
                    }
                }
            }
        }
    }

    @Test fun tapsSwipesAndBackShareOneTabAndPhotosDelegateBackToTheSystem() {
        var systemBack = 0
        renderApp { systemBack++ }
        compose.onNodeWithTag("tab_ALBUMS").performClick().assertIsSelected()
        compose.onNodeWithTag("gallery_pages").performTouchInput { swipeRight() }
        compose.onNodeWithTag("tab_PHOTOS").assertIsSelected()
        compose.onNodeWithTag("gallery_pages").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("tab_ALBUMS").assertIsSelected()
        back()
        compose.onNodeWithTag("tab_PHOTOS").assertIsSelected()
        compose.runOnIdle { assertEquals(0, systemBack) }
        back()
        compose.runOnIdle { assertEquals(1, systemBack) }
    }

    @Test fun menuAndSettingsKeepAlbumsAndDoNotExposeUnimplementedActions() {
        renderApp()
        compose.onNodeWithTag("tab_ALBUMS").performClick()
        compose.onNodeWithContentDescription(text(R.string.gallery_menu)).performClick()
        compose.onNode(isPopup()).assertExists()
        compose.onAllNodesWithText(text(R.string.settings_title)).onLast().performClick()
        compose.onNodeWithText(text(R.string.settings_appearance)).assertExists()
        back()
        compose.onNodeWithTag("tab_ALBUMS").assertIsSelected()
        compose.onNodeWithContentDescription(text(R.string.gallery_menu)).performClick()
        compose.onNode(isPopup()).assertExists()
        back()
        compose.waitUntil(5_000) { compose.onAllNodes(isPopup()).fetchSemanticsNodes().isEmpty() }
        compose.onNode(isPopup()).assertDoesNotExist()
        compose.onNodeWithTag("tab_ALBUMS").assertIsSelected()
    }

    @Test fun unpairedCiemniaHasAnAccessibleStateAndReturnsToTheOriginatingTab() {
        val context = compose.activity.applicationContext
        val preferences = context.getSharedPreferences("ciemnia-ui", android.content.Context.MODE_PRIVATE)
        val opened = preferences.getBoolean("opened", false).takeIf { preferences.contains("opened") }
        preferences.edit().remove("opened").commit()
        try {
            val ciemnia = CiemniaViewModel(context, PairingStore(context))
            compose.runOnUiThread { models.put("ciemnia", ciemnia) }
            renderApp(ciemnia = ciemnia)
            compose.onNodeWithTag("tab_ALBUMS").performClick()
            val indicator = compose.onNodeWithContentDescription(text(R.string.ciemnia_unpaired_status))
            val new = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text(R.string.ciemnia_status_new))
            indicator.assert(new).performClick()
            compose.onNodeWithText(text(R.string.ciemnia_unpaired_description)).assertIsDisplayed()
            compose.onNodeWithText(text(R.string.ciemnia_scan)).assertHasClickAction()
            compose.onNodeWithContentDescription(text(R.string.navigation_back)).performClick()
            compose.onNodeWithTag("tab_ALBUMS").assertIsSelected()
            indicator.assert(!new)
        } finally {
            val editor = preferences.edit()
            if (opened == null) editor.remove("opened") else editor.putBoolean("opened", opened)
            editor.commit()
        }
    }

    @Test fun viewerAndSelectionCreateSeparateBatchesAndTheNoticeOpensCiemnia() {
        val items = listOf("one", "two").mapIndexed { index, id ->
            MediaItemEntity(id, "external_primary", index.toLong() + 1, "Pictures/Demo/$id.png", "$id.png",
                MediaType.IMAGE, "image/png", null, 512, modifiedAtMs = 1_700_000_000_000)
        }
        renderApp(items, animations = false, enableQueue = true)
        val queue = TransferQueue(requireNotNull(mediaIndex))
        compose.onNodeWithTag("tile_one").performClick()
        compose.onNodeWithTag("viewer_send").assertIsDisplayed().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.ciemnia_open_hub)).fetchSemanticsNodes().size == 1 }
        val first = runBlocking { requireNotNull(queue.nextBatch()) }
        assertEquals(listOf("one"), runBlocking { queue.transfers(first.batchId).map { it.mediaId } })
        compose.onNodeWithText(text(R.string.ciemnia_open_hub)).performClick()
        compose.onNodeWithText(text(R.string.ciemnia_hub_title)).assertIsDisplayed()
        back()
        runBlocking { queue.putBatch(first.copy(finishedAtMs = 1)) }
        compose.onNodeWithTag("tile_one").performTouchInput { longClick() }
        compose.onNodeWithTag("tile_two").performClick()
        compose.onNodeWithTag("selection_send").assertIsDisplayed().performClick()
        compose.waitUntil(5_000) { runBlocking { queue.nextBatch() != null } }
        val second = runBlocking { requireNotNull(queue.nextBatch()) }
        assertNotEquals(first.batchId, second.batchId)
        assertEquals(listOf("one", "two"), runBlocking { queue.transfers(second.batchId).map { it.mediaId } })
    }

    @Test fun verticalScrollMovesTheBarDirectlyAndTheOppositeDirectionRevealsIt() {
        renderShell(longContent = true)
        val initial = compose.onNodeWithTag("gallery_bar").fetchSemanticsNode().boundsInRoot.height
        val density = compose.activity.resources.displayMetrics.density
        assertEquals(64f * density, initial, 2f)
        val beforeItem = compose.onNodeWithTag("scroll_item_4").fetchSemanticsNode().boundsInRoot.top
        val drag = initial * 1.25f
        compose.onNodeWithTag("scroll_photos").performTouchInput {
            down(center)
            moveBy(Offset(0f, -drag), delayMillis = 300)
            advanceEventTime(150)
            up()
        }
        compose.waitForIdle()
        val hidden = compose.onNodeWithTag("gallery_bar").fetchSemanticsNode().boundsInRoot.height
        assertEquals(0f, hidden, 2f)
        val moved = beforeItem - compose.onNodeWithTag("scroll_item_4").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Expected 1:1 drag without top-bar double shift (moved=$moved, drag=$drag)", moved in (drag * 0.5f)..(drag + 12f))
        compose.onNodeWithTag("scroll_photos").performTouchInput { swipeDown() }
        assertTrue(compose.onNodeWithTag("gallery_bar").fetchSemanticsNode().boundsInRoot.height > 0f)
    }

    @Test fun tabsRemainUsableWithoutAnimations() {
        renderShell(animations = false)
        compose.onNodeWithTag("tab_ALBUMS").performClick().assertIsSelected()
        compose.onNodeWithTag("gallery_pages").performTouchInput { swipeRight() }
        compose.onNodeWithTag("tab_PHOTOS").assertIsSelected()
    }

    @Test fun bothThemesAndDoubleTextKeepLabelsAndTargetsVisible() {
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            for (scale in listOf(1f, 2f)) {
                renderShell(scale, theme)
                compose.onNodeWithText(text(R.string.photos_title)).assertIsDisplayed()
                compose.onNodeWithText(text(R.string.albums_title)).assertIsDisplayed()
                for (node in listOf(compose.onNodeWithTag("tab_PHOTOS"), compose.onNodeWithTag("tab_ALBUMS"),
                    compose.onNodeWithContentDescription(text(R.string.ciemnia_unpaired_status)),
                    compose.onNodeWithContentDescription(text(R.string.gallery_menu)))) {
                    val bounds = node.getUnclippedBoundsInRoot()
                    assertTrue((bounds.right - bounds.left).value >= 48f)
                    assertTrue((bounds.bottom - bounds.top).value >= 48f)
                }
                val image = compose.onRoot().captureToImage().asAndroidBitmap()
                File(compose.activity.getExternalFilesDir(null), "navigation-c2-${theme.name}-$scale.png").outputStream().use {
                    check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
            }
        }
    }
}
