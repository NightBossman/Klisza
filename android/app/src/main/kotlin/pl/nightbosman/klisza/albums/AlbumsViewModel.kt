package pl.nightbosman.klisza.albums

import android.database.sqlite.SQLiteException
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.text.Collator
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.INDEX_UPDATE_PERIOD_MS
import pl.nightbosman.klisza.UserMutationBus
import pl.nightbosman.klisza.localDayStarts
import pl.nightbosman.klisza.core.data.*
import pl.nightbosman.klisza.core.files.SystemFolderHiding
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.photos.PhotosState
import pl.nightbosman.klisza.photos.buildGridLayout
import pl.nightbosman.klisza.photos.buildPositions
import pl.nightbosman.klisza.photos.initialPhotosLimit
import pl.nightbosman.klisza.stats.ResolvedStatsMedia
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
    private val dayStarts: Flow<Long> = localDayStarts(),
    private val zone: () -> ZoneId = ZoneId::systemDefault) : ViewModel() {
    private val settings = preferences.settings
    private val reload = MutableStateFlow(0)
    private val streamLock = Any()
    private val cachedStreams = object : LinkedHashMap<AlbumStreamKey, SharedFlow<AlbumContent>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<AlbumStreamKey, SharedFlow<AlbumContent>>) = size > 4
    }
    private val defaultSort = settings.map { MediaSort(it.sortField, it.sortDirection) }.distinctUntilChanged()
    private val gridDensity = settings.map { it.gridDensity }.distinctUntilChanged()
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
        // Keep album cards and covers hot across tab/album navigation to avoid re-scanning 20k rows on Back.
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), AlbumsState())

    internal val hiddenFolders = reload.flatMapLatest {
        combine(
            dao.observeAlbumCards(true).throttleLatest(INDEX_UPDATE_PERIOD_MS),
            dao.observeHiddenOwners().throttleLatest(INDEX_UPDATE_PERIOD_MS),
        ) { cards, owners ->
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

    internal fun peekAlbumCard(albumId: String): AlbumCard? = state.value.cards.firstOrNull { it.albumId == albumId }

    internal val addTargets = reload.flatMapLatest {
        showHidden.flatMapLatest { showHidden ->
            combine(dao.observeAlbumTargets(showHidden).throttleLatest(INDEX_UPDATE_PERIOD_MS).distinctUntilChanged(),
                dao.observeCollectionCover(Collection.FAVORITES).throttleLatest(INDEX_UPDATE_PERIOD_MS).distinctUntilChanged(),
                preferences.recentAlbumTargets) { folders, favorites, recent ->
                val collator = Collator.getInstance(PolishFormats.locale)
                val order = compareBy<AlbumTargetCard, String>(collator, { it.albumName }).thenBy { it.albumId }
                AddToAlbumTargets(folders.sortedWith(order), favorites?.cover, recent, loading = false)
            }
        }.catch { error ->
            if (error !is SQLiteException && error !is IOException) throw error
            emit(AddToAlbumTargets(loading = false, failed = true))
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000),
        AddToAlbumTargets())

    internal suspend fun rememberAlbumTarget(albumId: String) {
        try {
            preferences.rememberAlbumTarget(albumId)
        } catch (_: IOException) {
            Log.w("AlbumsViewModel", "Could not save recent album target")
        }
    }

    fun album(albumId: String): Flow<AlbumContent> =
        sharedStream(AlbumStreamKey(albumId, null, null, includeHidden = false, allFiles = false)) {
            readContent {
                showHidden.flatMapLatest { include ->
                    val albumFlow = dao.observeAlbum(albumId, include).distinctUntilChanged()
                    val albumSort = combine(albumFlow.map { (it != null) to (it?.sortField to it?.sortDirection) }.distinctUntilChanged(),
                        defaultSort) { (exists, own), fallback ->
                        exists to MediaSort(own.first ?: fallback.field, own.second ?: fallback.direction)
                    }.distinctUntilChanged()
                    val itemsFlow = flow {
                        val snapshot = settings.first()
                        val album = dao.album(albumId)
                        val field = album?.sortField ?: snapshot.sortField
                        val direction = album?.sortDirection ?: snapshot.sortDirection
                        if (album != null && field == SortField.DATE && direction == SortDirection.DESCENDING) {
                            val limit = initialPhotosLimit(snapshot.gridDensity)
                            val first = dao.albumInitialPage(albumId, include, limit)
                            emit(first to (first.size >= limit))
                        }
                        emitAll(dao.observeAlbumGrid(albumId, include).gridUpdates().map { it to false })
                    }.distinctUntilChanged()
                    val sorted = combine(albumSort, itemsFlow) { (exists, sort), (items, partial) ->
                        val ordered = sort.sorted(items.takeIf { exists }.orEmpty())
                        SortedAlbumItems(null, sort, ordered, buildPositions(ordered), partial = partial)
                    }
                    val gridFlow = combine(sorted, gridDensity) { prepared, density ->
                        PhotosState(prepared.items, loading = false, sort = prepared.sort,
                            layout = buildGridLayout(prepared.items, prepared.sort, density, zone(), prepared.positions),
                            partial = prepared.partial)
                    }
                    combine(gridFlow, albumFlow) { grid, album -> AlbumContent(grid, album) }
                }
            }
        }

    internal fun albumIncludingHidden(albumId: String, allFiles: Boolean): Flow<AlbumContent> =
        sharedStream(AlbumStreamKey(albumId, null, null, includeHidden = true, allFiles = allFiles)) {
            readContent {
                val media = dao.observeStatsAlbum(albumId).throttleLatest(INDEX_UPDATE_PERIOD_MS).map { rows ->
                    val lookup = if (allFiles) systemHiding?.indexedUriLookup() else null
                    rows.mapNotNull { row ->
                        if (!row.systemHidden) ResolvedStatsMedia(row)
                        else lookup?.invoke(row.item.volumeName, row.item.path, row.item.sizeBytes)
                            ?.let { ResolvedStatsMedia(row, it) }
                    }
                }.flowOn(Dispatchers.IO)
                val sorted = combine(dao.observeAlbum(albumId, true, includeMissing = true).distinctUntilChanged(), media,
                    defaultSort) { album, items, fallback ->
                    val sort = MediaSort(album?.sortField ?: fallback.field, album?.sortDirection ?: fallback.direction)
                    val ordered = sort.sorted(items.map { it.media.item })
                    val uris = HashMap<String, Uri>()
                    for (row in items) row.localUri?.let { uris[row.media.item.mediaId] = it }
                    SortedAlbumItems(album, sort, ordered, buildPositions(ordered), uris)
                }
                combine(sorted, gridDensity) { prepared, density ->
                    AlbumContent(PhotosState(prepared.items, loading = false, sort = prepared.sort,
                        layout = buildGridLayout(prepared.items, prepared.sort, density, zone(), prepared.positions)),
                        prepared.album, prepared.localUris)
                }
            }
        }

    fun collection(collection: Collection, source: String?): Flow<AlbumContent> =
        sharedStream(AlbumStreamKey(null, collection, source, includeHidden = false, allFiles = false)) {
            readContent {
                val itemsFlow = flow {
                    val sort = collectionSort(collection).first()
                    if (sort.field == SortField.DATE && sort.direction == SortDirection.DESCENDING) {
                        val limit = initialPhotosLimit(settings.first().gridDensity)
                        val first = dao.collectionInitialPage(collection, source, source != null, limit)
                        emit(first to (first.size >= limit))
                    }
                    emitAll(dao.observeCollectionGrid(collection, source, source != null).gridUpdates().map { it to false })
                }.distinctUntilChanged()
                val sorted = combine(itemsFlow, collectionSort(collection)) { (items, partial), sort ->
                    val ordered = sort.sorted(items)
                    SortedAlbumItems(null, sort, ordered, buildPositions(ordered), partial = partial)
                }
                combine(sorted, gridDensity) { prepared, density ->
                    AlbumContent(PhotosState(prepared.items, loading = false, sort = prepared.sort,
                        layout = buildGridLayout(prepared.items, prepared.sort, density, zone(), prepared.positions),
                        partial = prepared.partial))
                }
            }
        }

    internal fun privateAlbum(): Flow<AlbumContent> = readContent {
        val sorted = combine(dao.observePrivateGrid().gridUpdates(), collectionSort(Collection.PRIVATE)) { items, sort ->
            val ordered = sort.sorted(items)
            SortedAlbumItems(null, sort, ordered, buildPositions(ordered))
        }
        combine(sorted, gridDensity) { prepared, density ->
            AlbumContent(PhotosState(prepared.items, loading = false, sort = prepared.sort,
                layout = buildGridLayout(prepared.items, prepared.sort, density, zone(), prepared.positions)))
        }
    }

    private fun collectionSort(collection: Collection) =
        combine(preferences.collectionSort(collection), defaultSort) { own, fallback -> own ?: fallback }.distinctUntilChanged()

    fun setCollectionSort(collection: Collection, sort: MediaSort, result: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = try { preferences.setCollectionSort(collection, sort); true } catch (_: IOException) { false }
            if (ok) UserMutationBus.mark()
            result(ok)
        }
    }

    val screenshotSources = reload.flatMapLatest {
        dao.observeScreenshotSources().throttleLatest(INDEX_UPDATE_PERIOD_MS).map { sources ->
            val collator = Collator.getInstance(PolishFormats.locale)
            sources.sortedWith(compareBy<ScreenshotSource, String>(collator, { it.label }).thenBy { it.packageName })
        }.catch { emit(emptyList()) }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), emptyList())

    fun retry() { reload.value++ }

    fun setSort(albumId: String, sort: MediaSort, result: (Boolean) -> Unit) = write(result) {
        dao.setAlbumSort(albumId, sort.field, sort.direction) == 1
    }

    fun setArchive(albumId: String, enabled: Boolean, policy: NewItemsPolicy, result: (Boolean) -> Unit) =
        write(result) { dao.setAlbumArchive(albumId, enabled, policy) == 1 }

    internal fun missingArchive(albumId: String) =
        dao.observeMissingArchive(albumId).throttleLatest(INDEX_UPDATE_PERIOD_MS).distinctUntilChanged()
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
            val ok = try { action() } catch (_: SQLiteException) { false } catch (_: IllegalStateException) { false }
            if (ok) UserMutationBus.mark()
            result(ok)
        }
    }

    // Each cover scans the whole index, so it follows enrichment writes at the same pace as the album cards.
    private fun collectionCover(collection: Collection, dayStart: Long) =
        dao.observeCollectionCover(collection, dayStart).throttleLatest(INDEX_UPDATE_PERIOD_MS).distinctUntilChanged()

    // Keep recent non-private streams hot so configuration changes and filter toggles avoid blank reloads.
    private fun sharedStream(key: AlbumStreamKey, build: () -> Flow<AlbumContent>): Flow<AlbumContent> =
        synchronized(streamLock) {
            cachedStreams[key] ?: build().shareIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), replay = 1)
                .also { cachedStreams[key] = it }
        }

    private fun readContent(load: () -> Flow<AlbumContent>) = reload.flatMapLatest {
        load().catch { emit(AlbumContent(PhotosState(loading = false, failed = true))) }
    }.flowOn(Dispatchers.Default)
}

private data class AlbumStreamKey(val albumId: String?, val collection: Collection?,
    val source: String?, val includeHidden: Boolean, val allFiles: Boolean)

private class SortedAlbumItems(
    val album: AlbumEntity?,
    val sort: MediaSort,
    val items: List<GridMediaItem>,
    val positions: Map<String, Int>,
    val localUris: Map<String, Uri> = emptyMap(),
    val partial: Boolean = false,
)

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
