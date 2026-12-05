package pl.nightbosman.klisza

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import pl.nightbosman.klisza.core.media.mediaStoreChanges
import pl.nightbosman.klisza.core.designsystem.KliszaTheme
import pl.nightbosman.klisza.core.designsystem.isDark
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.Collection
import pl.nightbosman.klisza.core.model.OnboardingStep
import pl.nightbosman.klisza.core.model.ViewerChrome
import pl.nightbosman.klisza.onboarding.*
import pl.nightbosman.klisza.stats.StatsRepository
import pl.nightbosman.klisza.albums.ClaimFoldersViewModel
import pl.nightbosman.klisza.albums.AlbumsViewModel
import pl.nightbosman.klisza.albums.PrivateAlbumAccess
import pl.nightbosman.klisza.navigation.NavigationViewModel
import pl.nightbosman.klisza.navigation.GalleryScreen
import pl.nightbosman.klisza.ciemnia.CiemniaViewModel
import pl.nightbosman.klisza.ciemnia.availabilityReceiverId
import pl.nightbosman.klisza.ciemnia.opensTransferHub
import pl.nightbosman.klisza.ciemnia.pairingLink
import pl.nightbosman.klisza.photos.PhotosViewModel
import pl.nightbosman.klisza.viewer.ExternalViewer

class MainActivity : ComponentActivity() {
    private var frameDiagnostics: FrameDiagnostics? = null
    private var externalView by mutableStateOf<Intent?>(null)
    private var externalSequence = 0
    private var startedForView = false
    private var openingPairing by mutableStateOf(false)
    private var openingTransferHub by mutableStateOf(false)
    private var availabilityReceiver: String? = null
    private val dependencies get() = application as KliszaApplication
    private var pendingTrashAction by mutableStateOf<TrashNotificationAction?>(null)
    private var restoreTrashRequested by mutableStateOf(false)
    private val privateAccess by lazy { PrivateAlbumAccess(this, lifecycleScope) }
    private val access by lazy { AndroidPermissionAccess(this) }
    private val ciemnia by lazy {
        ViewModelProvider(this, object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return CiemniaViewModel(applicationContext, dependencies.pairingStore, dependencies.transferQueue,
                    if (BenchmarkMediaSetup.isolated) null else dependencies.transferWork, dependencies.settings) as T
            }
        })[CiemniaViewModel::class.java]
    }
    private val onboarding by lazy {
        ViewModelProvider(this, object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                @Suppress("UNCHECKED_CAST")
                return OnboardingViewModel(dependencies.settings, access,
                    extras.createSavedStateHandle(), dependencies.indexSync.state,
                    retryIndex = dependencies.indexSync::synchronize,
                    visibleCount = dependencies.mediaIndex.media().observeVisibleCount()) as T
            }
        })[OnboardingViewModel::class.java]
    }
    private val runtimePermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        onboarding.runtimeResult()
    }
    private val claimFolders by lazy {
        ViewModelProvider(this, object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                @Suppress("UNCHECKED_CAST")
                return ClaimFoldersViewModel(dependencies.albums, extras.createSavedStateHandle()) as T
            }
        })[ClaimFoldersViewModel::class.java]
    }
    private val photos by lazy {
        ViewModelProvider(this, object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return PhotosViewModel(dependencies.mediaIndex.media(), dependencies.settings.settings,
                    dependencies.mediaIndex.metadata()) as T
            }
        })[PhotosViewModel::class.java]
    }
    private val stats by lazy { StatsRepository(dependencies.mediaIndex, dependencies.albumTransfers.hiding) }
    private val albums by lazy {
        ViewModelProvider(this, object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return AlbumsViewModel(dependencies.mediaIndex.media(), dependencies.albums,
                    dependencies.settings, dependencies.sourceApps, dependencies.albumTransfers.hiding) as T
            }
        })[AlbumsViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            pendingTrashAction = intent.trashNotificationAction()
            openingTransferHub = intent.opensTransferHub()
            availabilityReceiver = intent.availabilityReceiverId()
            if (!openPairingLink(intent)) externalView = intent.asMediaView()
            startedForView = externalView != null
        } else {
            pendingTrashAction = savedInstanceState.getString("trashAction")?.let(TrashNotificationAction::valueOf)
            openingTransferHub = savedInstanceState.getBoolean("openingTransferHub")
            availabilityReceiver = savedInstanceState.getString("availabilityReceiver")
            restoreTrashRequested = savedInstanceState.getBoolean("restoreTrashRequested")
            externalView = savedInstanceState.getParcelable("externalView", Intent::class.java)
            externalSequence = savedInstanceState.getInt("externalSequence")
            startedForView = savedInstanceState.getBoolean("startedForView")
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        window.attributes = window.attributes.apply { preferredRefreshRate = 120f }
        if (BenchmarkMediaSetup.prepare(this)) return
        lifecycle.addObserver(privateAccess)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                if (!BenchmarkMediaSetup.isolated) {
                    ciemnia.foreground(true)
                    try { kotlinx.coroutines.awaitCancellation() } finally { ciemnia.foreground(false) }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) { dependencies.trashMaintenance.observeWhileOpen() }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                onboarding.state.map { it.access.canReadMedia || BenchmarkMediaSetup.isolated }
                    .distinctUntilChanged().collectLatest { allowed ->
                        if (allowed) {
                            EnrichmentWork.schedule(this@MainActivity)
                            try {
                                coroutineScope {
                                    launch { dependencies.enrichmentQueue.observe(dependencies.indexSync.state) }
                                    if (BenchmarkMediaSetup.isolated) dependencies.indexSync.synchronize()
                                    else dependencies.indexSync.observe(mediaStoreChanges(contentResolver))
                                }
                            } finally { EnrichmentWork.schedule(this@MainActivity, append = true) }
                        }
                    }
            }
        }
        setContent {
            val state by onboarding.state.collectAsStateWithLifecycle()
            val settings = state.settings ?: AppSettings()
            val darkTheme = settings.themeMode.isDark(isSystemInDarkTheme())
            val mediaView = externalView
            val screens = rememberSaveableStateHolder()
            KliszaTheme(settings.themeMode, settings.dynamicColors) {
                val navigation: NavigationViewModel = viewModel { NavigationViewModel(createSavedStateHandle()) }
                LaunchedEffect(openingPairing) {
                    if (openingPairing) {
                        navigation.open(GalleryScreen.CIEMNIA)
                        openingPairing = false
                    }
                }
                LaunchedEffect(openingTransferHub, settings.onboardingCompleted, state.reviewing) {
                    if (openingTransferHub && settings.onboardingCompleted && !state.reviewing) {
                        navigation.open(GalleryScreen.CIEMNIA)
                        availabilityReceiver?.let(ciemnia::requestAvailableTransfer)
                        availabilityReceiver = null
                        openingTransferHub = false
                    }
                }
                LaunchedEffect(pendingTrashAction, settings.onboardingCompleted, state.reviewing) {
                    val action = pendingTrashAction ?: return@LaunchedEffect
                    if (settings.onboardingCompleted && !state.reviewing) {
                        navigation.openCollection(Collection.TRASH)
                        restoreTrashRequested = action == TrashNotificationAction.RESTORE
                        pendingTrashAction = null
                    }
                }
                LaunchedEffect(navigation) {
                    navigation.state.map { it.inPrivate }.distinctUntilChanged().collectLatest { private ->
                        if (!private) {
                            withFrameNanos { }
                            withFrameNanos { }
                        }
                        setRecentsScreenshotEnabled(!private)
                    }
                }
                if (mediaView != null) key(externalSequence) {
                    ExternalViewer(mediaView.data, mediaView.type, state, dependencies.mediaIndex.media(), photos, albums,
                        dependencies.thumbnails, dependencies.albumTransfers,
                        setVideoMuted = onboarding::setVideoMuted, onClose = ::closeExternalView, onOpenAlbum = { id ->
                            navigation.openAlbum(id)
                            externalView = null
                        }, ciemnia = ciemnia, onOpenHub = {
                            startedForView = false
                            externalView = null
                            navigation.open(GalleryScreen.CIEMNIA)
                        }, followSystemBars = true) { chrome ->
                        LaunchedEffect(chrome) { applyViewerSystemBars(darkTheme = true, chrome = chrome) }
                    }
                } else screens.SaveableStateProvider("galleryEntry") {
                    KliszaApp(onboarding, ::grantAccess, claimFolders, dependencies.enrichmentQueue::setVisible,
                        navigation = navigation, photosViewModel = photos, thumbnails = dependencies.thumbnails, albumsViewModel = albums,
                        albumTransfers = dependencies.albumTransfers, cacheSuggestions = dependencies.cacheFolderSuggestions,
                        privateAccess = privateAccess, trashMaintenance = dependencies.trashMaintenance,
                        stats = stats, cleaner = dependencies.cleaner,
                        ciemnia = if (BenchmarkMediaSetup.isolated) null else ciemnia,
                        restoreTrashRequested = restoreTrashRequested,
                        consumeTrashRestore = { restoreTrashRequested = false }, followSystemBars = true) { chrome ->
                        LaunchedEffect(darkTheme, chrome) { applyViewerSystemBars(darkTheme, chrome) }
                    }
                }
            }
        }
        frameDiagnostics = FrameDiagnostics(window)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (openPairingLink(intent)) return
        if (intent.opensTransferHub()) {
            privateAccess.lock()
            externalView = null
            startedForView = false
            availabilityReceiver = intent.availabilityReceiverId()
            openingTransferHub = true
            return
        }
        intent.trashNotificationAction()?.let {
            privateAccess.lock()
            externalView = null
            startedForView = false
            pendingTrashAction = it
        }
        intent.asMediaView()?.let {
            privateAccess.lock()
            externalSequence++
            externalView = it
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("trashAction", pendingTrashAction?.name)
        outState.putBoolean("openingTransferHub", openingTransferHub)
        outState.putString("availabilityReceiver", availabilityReceiver)
        outState.putBoolean("restoreTrashRequested", restoreTrashRequested)
        outState.putParcelable("externalView", externalView)
        outState.putInt("externalSequence", externalSequence)
        outState.putBoolean("startedForView", startedForView)
    }

    private fun closeExternalView() {
        if (startedForView) finish() else externalView = null
    }

    private fun Intent.asMediaView() = if (action == Intent.ACTION_VIEW) Intent(action).setDataAndType(data, type) else null

    private fun openPairingLink(intent: Intent): Boolean {
        val link = intent.pairingLink() ?: return false
        setIntent(Intent(Intent.ACTION_MAIN))
        privateAccess.lock()
        externalView = null
        startedForView = false
        pendingTrashAction = null
        ciemnia.offerPairing(link.toString())
        openingPairing = true
        return true
    }

    internal fun applySystemBars(darkTheme: Boolean) {
        val style = if (darkTheme) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    private var appliedDarkBars: Boolean? = null

    /** Restyling only when the style changes leaves a viewer tap as a single hide or show request to the system. */
    private fun applyViewerSystemBars(darkTheme: Boolean, chrome: ViewerChrome?) {
        val dark = darkTheme || chrome != null
        if (appliedDarkBars != dark) {
            applySystemBars(dark)
            appliedDarkBars = dark
        }
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        if (chrome == ViewerChrome.HIDDEN) {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onResume() {
        super.onResume()
        frameDiagnostics?.start()
        onboarding.refreshAccess()
    }

    override fun onPause() {
        frameDiagnostics?.stop()
        super.onPause()
    }

    private fun grantAccess(step: OnboardingStep) {
        when (step) {
            OnboardingStep.MEDIA, OnboardingStep.LOCATION -> {
                val requested = access.runtimeRequest(step)
                if (requested.isEmpty()) onboarding.refreshAccess() else runtimePermissions.launch(requested)
            }
            OnboardingStep.ALL_FILES -> onboarding.open(AccessTarget.ALL_FILES)
            OnboardingStep.MANAGE_MEDIA -> onboarding.open(AccessTarget.MANAGE_MEDIA)
            else -> Unit
        }
    }
}
