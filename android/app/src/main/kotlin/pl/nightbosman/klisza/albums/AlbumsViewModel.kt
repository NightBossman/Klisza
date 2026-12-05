package pl.nightbosman.klisza.albums

import android.database.sqlite.SQLiteException
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.text.Collator
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.INDEX_UPDATE_PERIOD_MS
import pl.nightbosman.klisza.localDayStarts
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.files.SystemFolderHiding
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.photos.PhotosState
import pl.nightbosman.klisza.stats.resolveStatsMedia
import pl.nightbosman.klisza.throttleLatest

data class AlbumsState(
    val cards: List<AlbumCard> = emptyList(),
    val covers: Map<Collection, CollectionCover?> = emptyMap(),
    val loading: Boolean = true,
    val failed: Boolean = false,
)

data class AlbumContent(val grid: PhotosState = PhotosState(), val album: AlbumEntity? = null,
    val localUris: Map<String, Uri> = emptyMap())

@OptIn(ExperimentalCoroutinesApi::class)
class AlbumsViewModel(private val dao: MediaDao, private val repository: AlbumRepository,
    private val preferences: SettingsRepository, private val sourceApps: SourceAppRepository? = null,
    private val systemHiding: SystemFolderHiding? = null,
    private val dayStarts: Flow<Long> = localDayStarts()) : ViewModel() {
    private val settings = preferences.settings
    private val reload = MutableStateFlow(0)
    private val defaultSort = settings.map { MediaSort(it.sortField, it.sortDirection) }.distinctUntilChanged()
    private val showHidden = settings.map { it.showHidden }.distinctUntilChanged()
    val state = reload.flatMapLatest { dayStarts.flatMapLatest { day ->
        combine(showHidden.flatMapLatest { dao.observeAlbumCards(it, day).throttleLatest(INDEX_UPDATE_PERIOD_MS) }.distinctUntilChanged(),
            settings.map { it.albumSort }.distinctUntilChanged(),
            collectionCover(Collection.FAVORITES, day), collectionCover(Collection.VIDEOS, day),
            collectionCover(Collection.SCREENSHOTS, day)) { cards, sort, favorites, videos, screenshots ->
            AlbumsState(sortAlbums(cards, sort), mapOf(Collection.FAVORITES to favorites,
                Collection.VIDEOS to videos, Collection.SCREENSHOTS to screenshots), loading = false)
        }
    }.catch { emit(AlbumsState(loading = false, failed = true)) } }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), AlbumsState())

    internal val hiddenFolders = reload.flatMapLatest {
        combine(dao.observeAlbumCards(true), dao.observeHiddenOwners()) { cards, owners ->
            HiddenFoldersState(sortAlbums(cards.filter { it.restorableScope != null }, AlbumSort.NAME), owners, loading = false)
        }.catch { error ->
            if (error !is SQLiteException) throw error
            emit(HiddenFoldersState(loading = false, failed = true))
        }
    }.flowOn(Dispatchers.Default)

    internal suspend fun hideOptionOwner(albumId: String): SourceAppEntity? = try {
        repository.folderOwner(albumId)?.let { sourceApps?.resolve(it) }?.takeIf { it.icon != null }
    } catch (_: SQLiteException) {
        null
    }

    fun hideFolders(ids: Set<String>, result: (Boolean) -> Unit) = write(result) { repository.hideFolders(ids) }
    fun hideOwner(albumId: String, owner: String, result: (Boolean) -> Unit) =
        write(result) { repository.hideOwner(albumId, owner) }
    suspend fun canHideInSystem(albumId: String) = systemHiding?.canHide(albumId) == true
    fun hideInSystem(albumId: String, result: (Boolean) -> Unit) =
        write(result) { systemHiding?.hide(albumId) == true }
    fun showFolder(albumId: String, result: (Boolean) -> Unit) = write(result) {
        if (systemHiding != null) systemHiding.show(albumId) else {
            repository.showFolder(albumId)
            true
        }
    }
    fun removeOwnerRule(ruleId: String, result: (Boolean) -> Unit) = write(result) { repository.removeOwnerRule(ruleId) }

    internal val addTargets = reload.flatMapLatest {
        showHidden.flatMapLatest { showHidden ->
            combine(dao.observeAlbumTargets(showHidden).distinctUntilChanged(),
                dao.observeCollectionCover(Collection.FAVORITES).distinctUntilChanged(),
                preferences.recentAlbumTargets) { folders, favorites, recent ->
                val collator = Collator.getInstance(PolishFormats.locale)
                val order = compareBy<AlbumTargetCard, String>(collator, { it.albumName }).thenBy { it.albumId }
                AddToAlbumTargets(folders.sortedWith(order), favorites?.cover, recent, loading = false)
            }.onStart { emit(AddToAlbumTargets()) }
        }.catch { error ->
            if (error !is SQLiteException && error !is IOException) throw error
            emit(AddToAlbumTargets(loading = false, failed = true))
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
        AddToAlbumTargets())

    internal suspend fun rememberAlbumTarget(albumId: String) {
        try {
            preferences.rememberAlbumTarget(albumId)
        } catch (_: IOException) {
            Log.w("AlbumsViewModel", "Could not save recent album target")
        }
    }

    fun album(albumId: String): Flow<AlbumContent> = readContent {
        showHidden.flatMapLatest { include ->
            combine(dao.observeAlbum(albumId, include).distinctUntilChanged(), dao.observeAlbumGrid(albumId, include).gridUpdates(),
                defaultSort) { album, items, fallback ->
                val sort = MediaSort(album?.sortField ?: fallback.field, album?.sortDirection ?: fallback.direction)
                AlbumContent(PhotosState(sort.sorted(items.takeIf { album != null }.orEmpty()), loading = false, sort = sort), album)
            }
        }
    }

    internal fun albumIncludingHidden(albumId: String, allFiles: Boolean): Flow<AlbumContent> = readContent {
        val media = dao.observeStatsAlbum(albumId).map { rows ->
            rows.mapNotNull { it.resolveStatsMedia(systemHiding.takeIf { allFiles }) }
        }.flowOn(Dispatchers.IO)
        combine(dao.observeAlbum(albumId, true, includeMissing = true).distinctUntilChanged(), media, defaultSort) { album, items, fallback ->
            val sort = MediaSort(album?.sortField ?: fallback.field, album?.sortDirection ?: fallback.direction)
            AlbumContent(PhotosState(sort.sorted(items.map { it.media.item }), loading = false, sort = sort), album,
                items.mapNotNull { row -> row.localUri?.let { row.media.item.mediaId to it } }.toMap())
        }
    }

    fun collection(collection: Collection, source: String?): Flow<AlbumContent> = readContent {
        combine(dao.observeCollectionGrid(collection, source, source != null).gridUpdates(), collectionSort(collection)) { items, sort ->
            AlbumContent(PhotosState(sort.sorted(items), loading = false, sort = sort))
        }
    }

    internal fun privateAlbum(): Flow<AlbumContent> = readContent {
        combine(dao.observePrivateGrid().distinctUntilChanged(), collectionSort(Collection.PRIVATE)) { items, sort ->
            AlbumContent(PhotosState(sort.sorted(items), loading = false, sort = sort))
        }
    }

    private fun collectionSort(collection: Collection) =
        combine(preferences.collectionSort(collection), defaultSort) { own, fallback -> own ?: fallback }.distinctUntilChanged()

    fun setCollectionSort(collection: Collection, sort: MediaSort, result: (Boolean) -> Unit) {
        viewModelScope.launch {
            result(try { preferences.setCollectionSort(collection, sort); true } catch (_: IOException) { false })
        }
    }

    val screenshotSources = reload.flatMapLatest {
        dao.observeScreenshotSources().throttleLatest(INDEX_UPDATE_PERIOD_MS).map { sources ->
            val collator = Collator.getInstance(PolishFormats.locale)
            sources.sortedWith(compareBy<ScreenshotSource, String>(collator, { it.label }).thenBy { it.packageName })
        }.catch { emit(emptyList()) }
    }.flowOn(Dispatchers.Default)

    fun retry() { reload.value++ }

    fun setSort(albumId: String, sort: MediaSort, result: (Boolean) -> Unit) = write(result) {
        dao.setAlbumSort(albumId, sort.field, sort.direction) == 1
    }

    fun setArchive(albumId: String, enabled: Boolean, policy: NewItemsPolicy, result: (Boolean) -> Unit) =
        write(result) { dao.setAlbumArchive(albumId, enabled, policy) == 1 }

    internal fun missingArchive(albumId: String) = dao.observeMissingArchive(albumId).distinctUntilChanged()
    internal fun archiveStep(albumId: String) = preferences.archiveStep(albumId)
    internal suspend fun saveArchiveStep(albumId: String, step: ArchiveStep) = preferences.setArchiveStep(albumId, step)

    fun setCover(mediaId: String, expectedAlbumId: String?, result: (Boolean) -> Unit) = write(result) {
        dao.setAlbumCover(mediaId, expectedAlbumId) == 1
    }

    fun setClaimed(albumId: String, claimed: Boolean, result: (Boolean) -> Unit) = write(result) {
        if (claimed) repository.claimFolder(albumId) else repository.unclaimFolder(albumId)
        true
    }

    private fun write(result: (Boolean) -> Unit, action: suspend () -> Boolean) {
        viewModelScope.launch {
            result(try { action() } catch (_: SQLiteException) { false } catch (_: IllegalStateException) { false })
        }
    }

    // Each cover scans the whole index, so it follows enrichment writes at the same pace as the album cards.
    private fun collectionCover(collection: Collection, dayStart: Long) =
        dao.observeCollectionCover(collection, dayStart).throttleLatest(INDEX_UPDATE_PERIOD_MS).distinctUntilChanged()

    private fun readContent(load: () -> Flow<AlbumContent>) = reload.flatMapLatest {
        load().catch { emit(AlbumContent(PhotosState(loading = false, failed = true))) }
    }.flowOn(Dispatchers.Default)
}

private fun Flow<List<GridMediaItem>>.gridUpdates() =
    throttleLatest(INDEX_UPDATE_PERIOD_MS).distinctUntilChanged()

internal fun AlbumCard.isCamera() = FolderPolicy.isCamera(albumPath)

private fun sortAlbums(cards: List<AlbumCard>, sort: AlbumSort): List<AlbumCard> {
    val collator = Collator.getInstance(PolishFormats.locale).apply { strength = Collator.SECONDARY }
    val byName = compareBy<AlbumCard, String>(collator, { it.albumName })
    val order = when (sort) {
        AlbumSort.LAST_ITEM -> compareBy(nullsLast(reverseOrder<Long>())) { it: AlbumCard -> it.latest }
        AlbumSort.NAME -> byName
        AlbumSort.COUNT -> compareByDescending { it: AlbumCard -> it.itemCount }
    }
    return cards.sortedWith(order.then(byName).thenBy { it.albumId })
}
