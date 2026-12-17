package pl.nightbosman.klisza.viewer

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.rememberDecodedIcon
import pl.nightbosman.klisza.core.data.ViewerMetadata
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.kliszaViewerColors
import pl.nightbosman.klisza.core.designsystem.icons.EllipsisVertical
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.FileNameKind
import pl.nightbosman.klisza.core.model.FileNameParser
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.SourceAppPolicy

private val publicMetadataLru = LruCache<String, ViewerMetadata>(32)
private val privateMetadataLru = LruCache<String, ViewerMetadata>(32)

internal fun clearPrivateViewerMetadata() = privateMetadataLru.evictAll()

/** Isolates per-page metadata reads so neighbor emissions never recompose the entire Viewer. */
@Stable
internal class ViewerMetadataStore(private val privateAlbum: Boolean) {
    private val states = ConcurrentHashMap<String, MutableState<ViewerMetadata?>>()
    private val lru get() = if (privateAlbum) privateMetadataLru else publicMetadataLru

    fun stateFor(mediaId: String): State<ViewerMetadata?> =
        states.computeIfAbsent(mediaId) { mutableStateOf(lru.get(mediaId)) }

    fun put(mediaId: String, metadata: ViewerMetadata?) {
        if (metadata != null) lru.put(mediaId, metadata)
        val existing = states[mediaId]
        if (existing != null) existing.value = metadata
        else states[mediaId] = mutableStateOf(metadata)
    }

    fun detach(mediaId: String) {
        states.remove(mediaId)
    }
}

@Composable
internal fun ViewerHeader(item: GridMediaItem, metadata: ViewerMetadata?, modifier: Modifier = Modifier,
    onOptions: (() -> Unit)? = null, optionsEnabled: Boolean = true, metadataStore: ViewerMetadataStore? = null) {
    val colors = kliszaViewerColors()
    val density = LocalDensity.current
    val maxLines = if (density.fontScale > 1.3f) 2 else 1
    val sourceRowHeight = maxOf(16.dp, with(density) { MaterialTheme.typography.bodySmall.lineHeight.toDp() })
    // A solid band with a hard edge, like the status bar above it; it may cover the top of the photo.
    Box(modifier.fillMaxWidth().background(colors.background).testTag("viewer_header")) {
        Row(Modifier.windowInsetsPadding(viewerStableInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = KliszaSpacing.screen, end = KliszaSpacing.unit, top = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                val resolved = metadata ?: metadataStore?.stateFor(item.mediaId)?.value
                val datePattern = stringResource(R.string.viewer_date_pattern)
                val timePattern = stringResource(R.string.viewer_time_pattern)
                val zone = ZoneId.systemDefault()
                val timestamp = resolved?.takenAt ?: item.takenAt.takeIf { resolved == null }
                val parts = remember(timestamp, resolved?.takenAtHasTime, zone, datePattern, timePattern) {
                    timestamp?.let { viewerDate(it, resolved?.takenAtHasTime == true, zone, datePattern, timePattern) }
                }
                val time = parts?.second
                val date = when {
                    parts == null -> stringResource(R.string.date_header_undated)
                    time == null -> parts.first
                    else -> stringResource(R.string.viewer_date_time, parts.first, time)
                }
                Text(date, Modifier.semantics { heading() }, color = colors.content,
                    maxLines = maxLines, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium)
                val source = remember(item.path, item.displayName, resolved?.sourceApp, resolved?.sourceLabel) {
                    viewerSource(item.path, item.displayName, resolved?.sourceApp, resolved?.sourceLabel)
                }
                Box(Modifier.heightIn(min = sourceRowHeight), contentAlignment = Alignment.CenterStart) {
                    if (source != null) {
                        val label = if (source.appLabel == null) stringResource(source.resourceId)
                            else stringResource(source.resourceId, source.appLabel)
                        val icon = resolved?.sourceIcon.takeIf { source.appLabel != null || source.resourceId == R.string.viewer_source_camera }
                        Row(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (icon != null) {
                                val iconKey = resolved?.sourceApp ?: source.appLabel ?: "camera"
                                val bitmap = rememberDecodedIcon(iconKey, icon)
                                if (bitmap != null) Image(bitmap, null, Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)))
                            }
                            Text(label, color = colors.secondary, maxLines = maxLines,
                                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (onOptions != null) IconButton(onOptions, enabled = optionsEnabled,
                modifier = Modifier.padding(end = KliszaSpacing.unit).size(KliszaSpacing.touchTarget).testTag("viewer_options")) {
                Icon(KliszaIcons.EllipsisVertical, stringResource(R.string.viewer_options), Modifier.size(KliszaIconSizes.action),
                    tint = colors.content)
            }
        }
    }
}

internal fun viewerDate(timestamp: Long, hasTime: Boolean, zone: ZoneId, datePattern: String, timePattern: String): Pair<String, String?> {
    val date = Instant.ofEpochMilli(timestamp).atZone(zone)
    return PolishFormats.dateTitle(datePattern, date.toLocalDate()) to
        if (hasTime) PolishFormats.date(timePattern).format(date) else null
}

internal data class ViewerSource(val resourceId: Int, val appLabel: String? = null)

internal fun viewerSource(path: String, name: String, sourceApp: String?, sourceLabel: String?): ViewerSource? {
    val label = sourceLabel?.takeIf { it.isNotBlank() && it != sourceApp }
    val folder = path.substringBeforeLast('/', "")
    val parsed = FileNameParser.parse(name)
    return when {
        parsed.kind == FileNameKind.SCREENSHOT || folder.equals("DCIM/Screenshots", ignoreCase = true) ||
            folder.equals("Pictures/Screenshots", ignoreCase = true) -> {
            if (label == null || parsed.sourceApp == null || parsed.sourceApp != sourceApp) ViewerSource(R.string.viewer_source_screenshot)
            else ViewerSource(R.string.viewer_source_screenshot_app, label)
        }
        sourceApp in SourceAppPolicy.cameraApps ||
            (label == null && folder.equals("DCIM/Camera", ignoreCase = true)) -> ViewerSource(R.string.viewer_source_camera)
        label == null -> null
        else -> ViewerSource(R.string.viewer_source_download, label)
    }
}
