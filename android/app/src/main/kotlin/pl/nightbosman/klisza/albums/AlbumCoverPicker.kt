package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.AppSettings
import pl.nightbosman.klisza.core.model.ThumbnailRequest
import pl.nightbosman.klisza.photos.PhotosState
import pl.nightbosman.klisza.photos.PhotosTab

@Composable
internal fun rememberSetAlbumCover(albums: AlbumsViewModel?, notice: SnackbarHostState): ((String, String?) -> Unit)? {
    val haptics = rememberKliszaHaptics()
    val scope = rememberCoroutineScope()
    val saved = stringResource(R.string.album_cover_saved)
    val failed = stringResource(R.string.album_cover_failed)
    return albums?.let {
        { mediaId, albumId ->
            albums.setCover(mediaId, albumId) { written ->
                if (written) haptics.play(KliszaHaptic.CONFIRM)
                scope.launch { notice.showSnackbar(if (written) saved else failed) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AlbumCoverPicker(grid: PhotosState, settings: AppSettings,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    ModalBottomSheet(onDismiss, shape = KliszaShapes.sheet,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxHeight(.9f).testTag("album_cover_picker")) {
            Text(stringResource(R.string.album_set_cover),
                Modifier.padding(horizontal = KliszaSpacing.screen).semantics { heading() },
                style = MaterialTheme.typography.titleLarge)
            val peek = LocalThumbnailPeek.current
            PhotosTab(grid, loadThumbnail = loadThumbnail, density = settings.gridDensity, densityEnabled = false,
                sparseBadges = settings.sparseBadges, emptyMessage = R.string.album_empty,
                onOpen = { item, _ -> onPick(item.mediaId) }, peekThumbnail = peek, peekBestThumbnail = peek)
        }
    }
}
