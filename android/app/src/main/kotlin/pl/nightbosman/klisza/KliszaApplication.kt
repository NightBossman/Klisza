package pl.nightbosman.klisza

import android.app.Application
import androidx.work.Configuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import pl.nightbosman.klisza.core.data.MediaEnrichmentStore
import pl.nightbosman.klisza.core.data.MediaIndex
import pl.nightbosman.klisza.core.data.SettingsRepository
import pl.nightbosman.klisza.core.data.TransferQueue
import pl.nightbosman.klisza.core.data.AlbumRepository
import pl.nightbosman.klisza.core.media.AndroidFolderPresence
import pl.nightbosman.klisza.core.media.AndroidSourceApps
import pl.nightbosman.klisza.core.media.FilmstripLoader
import pl.nightbosman.klisza.core.media.ViewerImageCache
import pl.nightbosman.klisza.core.model.InitialIndexState
import pl.nightbosman.klisza.core.transfer.PairingStore
import pl.nightbosman.klisza.core.data.SourceAppRepository
import pl.nightbosman.klisza.core.files.AlbumTransfers
import pl.nightbosman.klisza.core.files.MediaContentHashReader
import pl.nightbosman.klisza.core.files.TransferMediaReader
import pl.nightbosman.klisza.albums.CacheFolderSuggestions
import pl.nightbosman.klisza.cleaner.DuplicateAnalysis
import pl.nightbosman.klisza.cleaner.Cleaner
import pl.nightbosman.klisza.ciemnia.CiemniaQueueSender
import pl.nightbosman.klisza.ciemnia.deviceDisplayName
import pl.nightbosman.klisza.ciemnia.CiemniaTransferWork
import pl.nightbosman.klisza.ciemnia.TransferNotifications
import pl.nightbosman.klisza.viewer.clearPrivateMediaDetails
import pl.nightbosman.klisza.viewer.clearPrivateViewerMetadata

class KliszaApplication : Application(), Configuration.Provider {
    internal val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    internal val startupPreload by lazy { StartupPreload(this) }
    private val thumbnailLoader = lazy { pl.nightbosman.klisza.core.media.ThumbnailLoader(this) }
    val thumbnails by thumbnailLoader
    private val filmstripLoader = lazy { FilmstripLoader(this) }
    val filmstrips by filmstripLoader
    private val viewerImageCache = lazy { ViewerImageCache() }
    val viewerImages by viewerImageCache
    val mediaIndex: MediaIndex by lazy { MediaIndex.open(this) }
    val settings: SettingsRepository by lazy { SettingsRepository.open(this) }
    val pairingStore by lazy { PairingStore(this) }
    internal val transferQueue by lazy { TransferQueue(mediaIndex) }
    internal val transferNotifications by lazy { TransferNotifications(this) }
    internal val transferWork by lazy {
        val enrichmentStore = MediaEnrichmentStore(mediaIndex)
        val sender = CiemniaQueueSender(transferQueue, TransferMediaReader(this), albumTransfers.deleteCoordinator,
            transferNotifications, getString(R.string.albums_private), getString(R.string.ciemnia_root_album),
            { TrashExpiryWork.scheduleAfterReceipt(this) }, { deviceDisplayName(this) },
            onContentHash = { item, hash -> enrichmentStore.applyContentHash(item, hash) })
        CiemniaTransferWork(this, transferQueue, settings, pairingStore, sender, transferNotifications)
    }
    val albums: AlbumRepository by lazy { AlbumRepository(mediaIndex) }
    private val androidSourceApps by lazy { AndroidSourceApps(this) }
    val sourceApps by lazy { SourceAppRepository(mediaIndex, androidSourceApps::lookup, androidSourceApps::fallbackLabel) }
    private fun requireMediaAccess() {
        if (!BenchmarkMediaSetup.isolated && !EnrichmentWork.canRead(this)) throw SecurityException("Full media access required")
    }
    val mediaEnrichment by lazy { MediaEnrichment(mediaIndex, contentResolver, sourceApps, ::requireMediaAccess) }
    internal val duplicateAnalysis by lazy {
        val reader = MediaContentHashReader(this, EnrichmentDispatcher.io)
        DuplicateAnalysis(mediaIndex, reader::read, ::requireMediaAccess)
    }
    internal val cleaner by lazy {
        Cleaner(mediaIndex, duplicateAnalysis, packageManager.getPackageInfo(packageName, 0).firstInstallTime, appScope)
    }
    val enrichmentQueue by lazy {
        MediaEnrichmentQueue(mediaIndex, { item ->
            mediaEnrichment.enrich(item, BenchmarkMediaSetup.enrichmentUri(this, item))
        }, ::requireMediaAccess, analyzeDuplicates = { BenchmarkMediaSetup.isolated || duplicateAnalysis.drain() })
    }
    private val storageMutex = Mutex()
    val albumTransfers by lazy { AlbumTransfers(this, mediaIndex, storageMutex) }
    internal val trashMaintenance by lazy { TrashMaintenance(this, settings, albumTransfers.deleteCoordinator) }
    val cacheFolderSuggestions by lazy {
        CacheFolderSuggestions(mediaIndex.media(), albums, settings, contentResolver, androidSourceApps::isGame)
    }
    private val mutableIndexState = MutableStateFlow<InitialIndexState>(InitialIndexState.Idle)
    val indexState = mutableIndexState.asStateFlow()
    val indexSync: IndexSync by lazy {
        IndexSync(mediaIndex, BenchmarkMediaSetup.indexSource(this), AndroidFolderPresence(this), sourceApps,
            storageMutex, albumTransfers::recoverInterruptedChanges,
            { if (!BenchmarkMediaSetup.isolated) cacheFolderSuggestions.refresh() },
            { if (!BenchmarkMediaSetup.isolated) transferWork.checkMissingSources(it) },
            mutableIndexState)
    }
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(EnrichmentWorkerFactory { enrichInBackground() }).build()

    override fun onCreate() {
        super.onCreate()
        startupPreload.start()
    }

    internal fun clearPrivateCaches() {
        if (filmstripLoader.isInitialized()) filmstrips.clearPrivateMemory()
        if (viewerImageCache.isInitialized()) viewerImages.clearPrivateMemory()
        clearPrivateViewerMetadata()
        clearPrivateMediaDetails()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (thumbnailLoader.isInitialized()) thumbnails.trimMemory(level)
        if (filmstripLoader.isInitialized()) filmstrips.clearMemory()
        if (viewerImageCache.isInitialized()) viewerImages.trimMemory(level)
    }
}
