package pl.nightbosman.klisza.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.LocalGalleryTopPadding

@Composable
internal fun PhotosEmptyState(icon: ImageVector, message: String, action: String? = null, onAction: () -> Unit = {},
    error: Boolean = false) {
    Column(Modifier.fillMaxSize().testTag("photos_content")
        .verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())
        .padding(top = LocalGalleryTopPadding.current).padding(KliszaSpacing.screen),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(96.dp).testTag("photos_empty_icon")
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(48.dp), tint = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(KliszaSpacing.section))
        Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge,
            color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            KliszaButton(onAction) { Text(action) }
        }
    }
}

@Composable
fun PhotosIndexProgress(index: InitialIndexState) {
    if (index !is InitialIndexState.Scanning) return
    val description = stringResource(R.string.photos_indexing)
    val processed = stringResource(R.string.photos_indexing_processed, PolishFormats.number().format(index.processed))
    val total = index.total
    val progress = if (total != null && total > 0) index.processed.toFloat() / total else null
    Box(Modifier.fillMaxWidth().height(4.dp).testTag("photos_index_progress").semantics {
        contentDescription = description; stateDescription = processed
        progressBarRangeInfo = progress?.let { ProgressBarRangeInfo(it, 0f..1f) } ?: ProgressBarRangeInfo.Indeterminate
    }) {
        val indicator = Modifier.fillMaxSize().clearAndSetSemantics {}
        if (progress != null) LinearProgressIndicator(progress = { progress }, modifier = indicator)
        else if (LocalKliszaAnimationsEnabled.current) LinearProgressIndicator(indicator)
        else Box(indicator.background(MaterialTheme.colorScheme.primary, KliszaShapes.button))
    }
}
