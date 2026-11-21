package pl.nightbosman.klisza

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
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
import pl.nightbosman.klisza.core.model.OnboardingStep
import pl.nightbosman.klisza.core.model.ViewerChrome
import pl.nightbosman.klisza.onboarding.*
import pl.nightbosman.klisza.albums.ClaimFoldersViewModel
import pl.nightbosman.klisza.photos.PhotosViewModel

class MainActivity : ComponentActivity() {
    private var frameDiagnostics: FrameDiagnostics? = null
    private val dependencies get() = application as KliszaApplication
    private val access by lazy { AndroidPermissionAccess(this) }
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        window.attributes = window.attributes.apply { preferredRefreshRate = 120f }
        if (BenchmarkMediaSetup.prepare(this)) return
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
            KliszaTheme(settings.themeMode, settings.dynamicColors) {
                KliszaApp(onboarding, ::grantAccess, claimFolders, dependencies.enrichmentQueue::setVisible,
                    photosViewModel = photos, thumbnails = dependencies.thumbnails) { chrome ->
                    LaunchedEffect(darkTheme, chrome) { applyViewerSystemBars(darkTheme, chrome) }
                }
            }
        }
        frameDiagnostics = FrameDiagnostics(window)
    }

    internal fun applySystemBars(darkTheme: Boolean) {
        val style = if (darkTheme) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    private fun applyViewerSystemBars(darkTheme: Boolean, chrome: ViewerChrome?) {
        applySystemBars(darkTheme || chrome != null)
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
