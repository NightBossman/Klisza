package pl.nightbosman.klisza.albums

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.AlbumCard
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.ThumbnailRequest

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CacheSuggestionBanner(onReview: () -> Unit) {
    Surface(Modifier.fillMaxWidth().testTag("cache_suggestion_banner"), color = MaterialTheme.colorScheme.primaryContainer) {
        FlowRow(Modifier.padding(horizontal = KliszaSpacing.screen, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.cache_suggestion_title), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium)
            KliszaTextButton(onReview) { Text(stringResource(R.string.cache_suggestion_review)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CacheSuggestionCard(folders: List<AlbumCard>, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?,
    saving: Boolean, onReview: () -> Unit, onHide: () -> Unit, onDismiss: () -> Unit) {
    Surface(Modifier.fillMaxWidth().testTag("cache_suggestion_card"), KliszaShapes.albumCover,
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
            Text(stringResource(R.string.cache_suggestion_title), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                for (folder in folders.take(3)) {
                    CoverImage(folder.cover, Modifier.size(48.dp), KliszaShapes.albumCover, KliszaIcons.Image, loadThumbnail)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                KliszaButton(onHide, enabled = !saving) { Text(stringResource(R.string.cache_suggestion_hide_all)) }
                KliszaTextButton(onReview, enabled = !saving) { Text(stringResource(R.string.cache_suggestion_review)) }
                KliszaTextButton(onDismiss, enabled = !saving) { Text(stringResource(R.string.cache_suggestion_dismiss)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CacheSuggestionReview(folders: List<AlbumCard>, loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?,
    onDismiss: () -> Unit, onOpen: (String) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, shape = KliszaShapes.sheet,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(KliszaSpacing.screen),
            flingBehavior = rememberKliszaFlingBehavior(),
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
            item {
                Text(stringResource(R.string.cache_suggestion_title), Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge)
            }
            items(folders, key = { it.albumId }) { folder ->
                KliszaTextButton({ onOpen(folder.albumId) }, Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit),
                        verticalAlignment = Alignment.CenterVertically) {
                        CoverImage(folder.cover, Modifier.size(48.dp), KliszaShapes.albumCover, KliszaIcons.Image, loadThumbnail)
                        Column {
                            Text(folder.albumName, style = MaterialTheme.typography.bodyLarge)
                            Text(folder.albumPath, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
