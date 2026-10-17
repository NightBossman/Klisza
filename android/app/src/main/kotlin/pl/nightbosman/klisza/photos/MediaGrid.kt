package pl.nightbosman.klisza.photos

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.flow.distinctUntilChanged
import pl.nightbosman.klisza.BenchmarkMediaSetup
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*

@Composable
fun PhotosTab(state: PhotosState = PhotosState(loading = false), active: Boolean = true,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap? = { null },
    onVisibleItems: (List<String>) -> Unit = {}, onRetry: () -> Unit = {}, density: GridDensity = GridDensity.COLS_4) {
    when {
        state.failed -> Column(Modifier.fillMaxSize().testTag("photos_content").padding(KliszaSpacing.screen),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.photos_read_failed), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error)
            KliszaButton(onRetry) { Text(stringResource(R.string.onboarding_retry)) }
        }
        state.loading -> Box(Modifier.fillMaxSize().testTag("photos_content"), contentAlignment = Alignment.Center) {
            KliszaLoadingIndicator(Modifier.size(48.dp))
        }
        state.items.isEmpty() -> Box(Modifier.fillMaxSize().testTag("photos_content").padding(KliszaSpacing.screen),
            contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.photos_empty), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        }
        else -> MediaGrid(state.items, active, loadThumbnail, onVisibleItems, density = density)
    }
}

@Composable
fun MediaGrid(items: List<GridMediaItem>, active: Boolean,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onVisibleItems: (List<String>) -> Unit,
    grid: LazyGridState = rememberLazyGridState(), density: GridDensity = GridDensity.COLS_4) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = active && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    var visible by remember { mutableStateOf(emptySet<String>()) }
    val reportVisible by rememberUpdatedState(onVisibleItems)
    LaunchedEffect(grid, running) {
        try {
            if (running) snapshotFlow { grid.layoutInfo.visibleItemsInfo.map { it.key as String } }
                .distinctUntilChanged().collect { ids -> visible = ids.toSet(); reportVisible(ids) }
        } finally { visible = emptySet(); reportVisible(emptyList()) }
    }
    LazyVerticalGrid(GridCells.Fixed(density.columns), Modifier.fillMaxSize().testTag("photos_content"), state = grid,
        horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items(items, key = { it.mediaId }, contentType = { "media" }) { item ->
            val request = remember(item.mediaId, item.volumeName, item.mediaStoreId, item.path,
                item.generationModified, item.modifiedAtMs, item.sizeBytes, item.mediaType, density) {
                ThumbnailRequest(BenchmarkMediaSetup.thumbnailUri(context, item).toString(), item.mediaId,
                    item.generationModified, item.modifiedAtMs, item.sizeBytes, density, item.mediaType)
            }
            Tile(item, request, running && item.mediaId in visible, loadThumbnail)
        }
    }
}

@Composable
private fun Tile(item: GridMediaItem, request: ThumbnailRequest, visible: Boolean,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?) {
    var bitmap by remember(request) { mutableStateOf<Bitmap?>(null) }
    val load by rememberUpdatedState(loadThumbnail)
    LaunchedEffect(request, visible) {
        if (visible) bitmap = load(request)
    }
    val type = stringResource(if (item.mediaType == MediaType.VIDEO) R.string.media_type_video else R.string.media_type_image)
    val description = stringResource(R.string.media_tile_description, type, item.displayName)
    Box(Modifier.fillMaxWidth().aspectRatio(1f).testTag("tile_${item.mediaId}")
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .semantics { contentDescription = description }) {
        bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}
