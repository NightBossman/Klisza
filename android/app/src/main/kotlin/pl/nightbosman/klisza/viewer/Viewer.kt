package pl.nightbosman.klisza.viewer

import android.graphics.Bitmap
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filterNotNull
import pl.nightbosman.klisza.BenchmarkMediaSetup
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaSpecialColors
import pl.nightbosman.klisza.core.designsystem.icons.EyeOff
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.media.ThumbHashPreview
import pl.nightbosman.klisza.core.media.loadViewerImage
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.ViewerChrome
import pl.nightbosman.klisza.navigation.ViewerState

@Composable
internal fun Viewer(items: List<GridMediaItem>, state: ViewerState, openingPreview: Pair<String, Bitmap?>?,
    onPage: (String) -> Unit, onToggleChrome: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(KliszaSpecialColors.viewerBackground).testTag("viewer")) {
        if (items.isNotEmpty()) {
            val currentItems by rememberUpdatedState(items)
            val pager = remember {
                PagerState(currentPage = items.indexOfFirst { it.mediaId == state.mediaId }.coerceAtLeast(0),
                    pageCount = { currentItems.size })
            }
            val onPageChanged by rememberUpdatedState(onPage)
            LaunchedEffect(pager) {
                snapshotFlow { pager.layoutInfo.visiblePagesInfo.firstOrNull { it.index == pager.settledPage }?.key as? String }
                    .filterNotNull().collect { onPageChanged(it) }
            }
            val size = Size(constraints.maxWidth.coerceAtLeast(1), constraints.maxHeight.coerceAtLeast(1))
            val visible = state.chrome == ViewerChrome.VISIBLE
            val toggleLabel = stringResource(if (visible) R.string.viewer_hide_chrome else R.string.viewer_show_chrome)
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { items[it].mediaId }, beyondViewportPageCount = 1) {
                val item = items[it]
                ViewerPage(item, size, openingPreview?.takeIf { preview -> preview.first == item.mediaId }?.second,
                    toggleLabel, onToggleChrome)
            }
            if (visible) ViewerBottomBar(toggleLabel, onToggleChrome, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun ViewerPage(item: GridMediaItem, size: Size, openingPreview: Bitmap?, toggleLabel: String, onToggle: () -> Unit) {
    val context = LocalContext.current
    val uri = remember(item.volumeName, item.mediaStoreId, item.path, item.mediaType) {
        BenchmarkMediaSetup.thumbnailUri(context, item)
    }
    val image by key(uri, item.generationModified, item.modifiedAtMs, item.sizeBytes, size) {
        produceState<Bitmap?>(null) {
            value = loadViewerImage(context.contentResolver, uri, item.mediaType, size)
        }
    }
    val preview = image ?: openingPreview ?: item.thumbHash?.let { hash -> ThumbHashPreview.cached(hash) }
    Box(Modifier.fillMaxSize().testTag("viewer_page_${item.mediaId}")
        .clickable(interactionSource = null, indication = null, onClickLabel = toggleLabel, onClick = onToggle),
        contentAlignment = Alignment.Center) {
        if (preview != null) {
            Image(remember(preview) { preview.asImageBitmap() }, item.displayName, Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit)
        } else {
            Text(item.displayName, Modifier.padding(KliszaSpacing.screen), color = KliszaSpecialColors.viewerSecondary,
                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ViewerBottomBar(label: String, onHide: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().background(Brush.verticalGradient(
        listOf(Color.Transparent, KliszaSpecialColors.viewerScrimBottom)))
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
        .padding(horizontal = KliszaSpacing.screen).testTag("viewer_bottom_bar"),
        horizontalArrangement = Arrangement.End) {
        IconButton(onHide, modifier = Modifier.size(KliszaSpacing.touchTarget)) {
            Icon(KliszaIcons.EyeOff, label, Modifier.size(KliszaIconSizes.action), tint = KliszaSpecialColors.viewerContent)
        }
    }
}
