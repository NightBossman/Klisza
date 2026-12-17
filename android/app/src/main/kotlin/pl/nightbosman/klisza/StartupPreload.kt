package pl.nightbosman.klisza

import android.graphics.Paint
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.photos.*

internal class StartupPreload(private val app: KliszaApplication) : StartupPhotos {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutableSettings = MutableStateFlow<AppSettings?>(null)
    val settings: StateFlow<AppSettings?> = mutableSettings.asStateFlow()
    private val mutablePhotos = MutableStateFlow<PreloadedPhotos?>(null)
    private val photosDone = CompletableDeferred<PreloadedPhotos?>()
    override val current: PreloadedPhotos? get() = mutablePhotos.value
    override suspend fun awaitReady(): PreloadedPhotos? = photosDone.await()

    fun settingsOrPeek(): AppSettings? = mutableSettings.value ?: app.settings.peekStartupSettings()?.also {
        mutableSettings.compareAndSet(null, it)
    }

    fun start() {
        // Warm font and Minikin fallback loading off the main thread before first Compose text measure.
        scope.launch {
            try {
                val typeface = app.resources.getFont(pl.nightbosman.klisza.core.designsystem.R.font.instrument_sans)
                Paint().apply { this.typeface = typeface; textSize = 36f }.measureText("Zdjęcia Albumy 1234")
            } catch (_: Exception) { }
        }
        scope.launch {
            var preloaded: PreloadedPhotos? = null
            try {
                val active = app.settings.peekStartupSettings()?.also {
                    mutableSettings.value = it
                    // Keep DataStore warm in parallel so authoritative reads finish right behind the snapshot.
                    launch { try { app.settings.settings.first() } catch (_: Exception) { } }
                } ?: try {
                    app.settings.settings.first().also { mutableSettings.value = it }
                } catch (_: Exception) { null }
                if (active != null && active.onboardingCompleted &&
                    (BenchmarkMediaSetup.isolated || EnrichmentWork.canRead(app)) &&
                    active.sortField == SortField.DATE && active.sortDirection == SortDirection.DESCENDING) {
                    val minPx = if (active.smallImageFilter) active.smallImageThresholdPx else 0
                    val limit = initialPhotosLimit(active.gridDensity)
                    val items = app.mediaIndex.media().photosInitialPage(minPx, limit)
                    val layout = withContext(Dispatchers.Default) {
                        buildGridLayout(items, MediaSort(), active.gridDensity, ZoneId.systemDefault())
                    }
                    preloaded = PreloadedPhotos(minPx, PhotosState(items, loading = false, sort = MediaSort(),
                        layout = layout, partial = items.size >= limit))
                    mutablePhotos.value = preloaded
                    photosDone.complete(preloaded)
                    val viewportCount = when (active.gridDensity) {
                        GridDensity.COLS_4 -> 28
                        GridDensity.COLS_8 -> 56
                        GridDensity.COLS_12 -> 96
                    }
                    val requests = items.take(viewportCount).mapNotNull { item ->
                        if (item.mediaStoreId == null) null else item.request(app, active.gridDensity)
                    }
                    if (requests.isNotEmpty()) app.thumbnails.preloadCached(requests)
                }
            } catch (_: Exception) {
            } finally {
                photosDone.complete(preloaded)
            }
        }
    }
}
