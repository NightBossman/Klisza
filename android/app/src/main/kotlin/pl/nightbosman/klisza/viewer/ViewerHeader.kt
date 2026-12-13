package pl.nightbosman.klisza.viewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.rememberDecodedIcon
import pl.nightbosman.klisza.core.data.ViewerMetadata
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaSpecialColors
import pl.nightbosman.klisza.core.designsystem.icons.EllipsisVertical
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.FileNameKind
import pl.nightbosman.klisza.core.model.FileNameParser
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.PolishFormats

@Composable
internal fun ViewerHeader(item: GridMediaItem, metadata: ViewerMetadata?, modifier: Modifier = Modifier,
    onOptions: (() -> Unit)? = null, optionsEnabled: Boolean = true) {
    val fade = 32.dp
    Box(modifier.fillMaxWidth().heightIn(min = KliszaSpacing.viewerScrimTop).drawWithCache {
        val scrim = KliszaSpecialColors.viewerScrimTop
        val brush = Brush.verticalGradient(listOf(scrim.compositeOver(scrim), Color.Transparent),
            startY = size.height - fade.toPx(), endY = size.height)
        onDrawBehind { drawRect(brush) }
    }.testTag("viewer_header")) {
        Row(Modifier.windowInsetsPadding(viewerStableInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))) {
            Column(Modifier.weight(1f).padding(start = KliszaSpacing.screen, end = KliszaSpacing.unit, top = 8.dp, bottom = fade),
                verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                val datePattern = stringResource(R.string.viewer_date_pattern)
                val timePattern = stringResource(R.string.viewer_time_pattern)
                val zone = ZoneId.systemDefault()
                val timestamp = metadata?.takenAt ?: item.takenAt.takeIf { metadata == null }
                val parts = remember(timestamp, metadata?.takenAtHasTime, zone, datePattern, timePattern) {
                    timestamp?.let { viewerDate(it, metadata?.takenAtHasTime == true, zone, datePattern, timePattern) }
                }
                val time = parts?.second
                val date = when {
                    parts == null -> stringResource(R.string.date_header_undated)
                    time == null -> parts.first
                    else -> stringResource(R.string.viewer_date_time, parts.first, time)
                }
                Text(date, Modifier.semantics { heading() }, color = KliszaSpecialColors.viewerContent,
                    style = MaterialTheme.typography.titleMedium)
                val source = remember(item.path, item.displayName, metadata?.sourceApp, metadata?.sourceLabel) {
                    viewerSource(item.path, item.displayName, metadata?.sourceApp, metadata?.sourceLabel)
                }
                if (source != null) {
                    val label = if (source.appLabel == null) stringResource(source.resourceId)
                        else stringResource(source.resourceId, source.appLabel)
                    val icon = metadata?.sourceIcon.takeIf { source.appLabel != null || source.resourceId == R.string.viewer_source_camera }
                    Row(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) {
                            val iconKey = metadata?.sourceApp ?: source.appLabel ?: "camera"
                            val bitmap = rememberDecodedIcon(iconKey, icon)
                            if (bitmap != null) Image(bitmap, null, Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)))
                        }
                        Text(label, color = KliszaSpecialColors.viewerSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (onOptions != null) IconButton(onOptions, enabled = optionsEnabled,
                modifier = Modifier.padding(end = KliszaSpacing.unit).size(KliszaSpacing.touchTarget).testTag("viewer_options")) {
                Icon(KliszaIcons.EllipsisVertical, stringResource(R.string.viewer_options), Modifier.size(KliszaIconSizes.action),
                    tint = KliszaSpecialColors.viewerContent)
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
        sourceApp in CAMERA_APPS ||
            (label == null && folder.equals("DCIM/Camera", ignoreCase = true)) -> ViewerSource(R.string.viewer_source_camera)
        label == null -> null
        path.startsWith("Download/", ignoreCase = true) -> ViewerSource(R.string.viewer_source_download, label)
        else -> ViewerSource(R.string.viewer_source_app, label)
    }
}

private val CAMERA_APPS = setOf("com.android.camera", "com.google.android.GoogleCamera")
