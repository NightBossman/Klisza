package pl.nightbosman.klisza.viewer

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToLong
import pl.nightbosman.klisza.BenchmarkMediaSetup
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.IndexedViewerDetails
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.media.CameraMetadata
import pl.nightbosman.klisza.core.media.MediaDetails
import pl.nightbosman.klisza.core.media.readMediaDetails
import pl.nightbosman.klisza.core.model.DatePolicy
import pl.nightbosman.klisza.core.model.DateSource
import pl.nightbosman.klisza.core.model.FileNameParser
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaDimensions
import pl.nightbosman.klisza.core.model.PolishFormats

@Composable
internal fun DetailsPanel(item: GridMediaItem, indexed: IndexedViewerDetails?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val content by produceState<MediaDetails?>(null, context, zone) {
        val uri = BenchmarkMediaSetup.thumbnailUri(context, item)
        val locationAllowed = context.checkSelfPermission(Manifest.permission.ACCESS_MEDIA_LOCATION) == PackageManager.PERMISSION_GRANTED
        value = readMediaDetails(context, uri, item.mediaType, locationAllowed, zone)
    }
    val record = indexed?.item?.takeIf {
        it.generationModified == item.generationModified && it.modifiedAtMs == item.modifiedAtMs &&
            it.sizeBytes == item.sizeBytes && it.path == item.path
    }
    val unknown = stringResource(R.string.details_unknown)
    val dimensions = content?.dimensions ?: record?.let { MediaDimensions(it.width, it.height, it.rotationDegrees) }
        ?: MediaDimensions(item.width, item.height)
    val name = remember(item.displayName) { FileNameParser.parse(item.displayName) }
    val dates = listOf(
        DetailsDate(DateSource.EXIF, content?.exifTakenAtMs ?: record?.exifTakenAtMs),
        DetailsDate(DateSource.MEDIA_STORE, record?.mediaStoreTakenAtMs),
        DetailsDate(DateSource.FILE_NAME, record?.fileNameTakenAtMs ?: DatePolicy(Instant.now(), zone).fileNameTakenAtMs(name), name.hasTime),
        DetailsDate(DateSource.MODIFIED, item.modifiedAtMs.takeIf { it > 0 }),
    )
    val hdr = content?.hdr == true || record?.isHdr == true || item.isHdr
    val number = remember { PolishFormats.number() }
    ViewerSheet(R.string.viewer_details, onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = KliszaSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.section)) {
            DetailsSection(R.string.details_file) {
                DetailValue(R.string.details_format, content?.format ?: record?.detectedFormat ?: item.detectedFormat ?: unknown)
                DetailValue(R.string.details_dimensions, if (dimensions.pixelArea > 0) stringResource(R.string.details_pixels,
                    number.format(dimensions.displayWidth), number.format(dimensions.displayHeight)) else unknown)
                DetailValue(R.string.details_size, stringResource(R.string.details_bytes, number.format(item.sizeBytes)))
                SelectionContainer { DetailValue(R.string.details_path, content?.fullPath ?: unknown) }
                DetailValue(R.string.details_source, indexed?.sourceLabel?.takeIf { record != null } ?: record?.sourceApp ?: unknown)
                DetailValue(R.string.details_on_pc, stringResource(if (item.isOnPc) R.string.details_yes else R.string.details_no))
            }
            DetailsSection(R.string.details_dates) {
                if (datesDisagree(dates, zone)) {
                    Text(stringResource(R.string.details_date_disagreement), color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium)
                }
                val datePattern = stringResource(R.string.viewer_date_pattern)
                val timePattern = stringResource(R.string.details_time_pattern)
                dates.forEach { date ->
                    val parts = date.millis?.let { viewerDate(it, date.hasTime, zone, datePattern, timePattern) }
                    val time = parts?.second
                    val text = if (time == null) parts?.first ?: unknown
                        else stringResource(R.string.viewer_date_time, parts.first, time)
                    DetailValue(date.source.label(), text)
                }
            }
            if (content?.camera != null || content?.coordinates != null) {
                DetailsSection(R.string.details_capture) {
                    content?.camera?.let { CameraDetails(it) }
                    content?.coordinates?.let {
                        val coordinate = remember { PolishFormats.number().apply { maximumFractionDigits = 6 } }
                        DetailValue(R.string.details_gps, stringResource(R.string.details_coordinates,
                            coordinate.format(it.latitude), coordinate.format(it.longitude)))
                    }
                }
            }
            DetailsSection(R.string.details_color) {
                DetailValue(R.string.details_color_space, content?.colorSpace ?: unknown)
                DetailValue(R.string.details_hdr, when {
                    hdr -> stringResource(R.string.details_yes)
                    content?.hdr == false -> stringResource(R.string.details_no)
                    else -> unknown
                })
            }
        }
    }
}

@Composable
private fun DetailsSection(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 2)) {
        Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun DetailValue(label: Int, value: String) {
    Column {
        Text(stringResource(label), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CameraDetails(camera: CameraMetadata) {
    val number = remember { PolishFormats.number() }
    val model = camera.model
    val make = camera.make?.takeUnless { model?.startsWith(it, ignoreCase = true) == true }
    if (make != null || model != null) DetailValue(R.string.details_camera, listOfNotNull(make, model).joinToString(" "))
    camera.lens?.let { DetailValue(R.string.details_lens, it) }
    camera.iso?.let { DetailValue(R.string.details_iso, number.format(it)) }
    camera.aperture?.let {
        DetailValue(R.string.details_aperture, stringResource(R.string.details_aperture_value, number.format(it)))
    }
    camera.exposureSeconds?.let {
        val inverse = 1 / it
        val denominator = inverse.roundToLong()
        val formatted = if (denominator > 1 && abs(inverse - denominator) / inverse < .01) {
            stringResource(R.string.details_exposure_fraction, number.format(denominator))
        } else {
            val decimal = remember { PolishFormats.number().apply { maximumFractionDigits = 8 } }
            stringResource(R.string.details_exposure_seconds, decimal.format(it))
        }
        DetailValue(R.string.details_exposure, formatted)
    }
    camera.focalLengthMm?.let {
        DetailValue(R.string.details_focal_length, stringResource(R.string.details_millimeters, number.format(it)))
    }
}

internal data class DetailsDate(val source: DateSource, val millis: Long?, val hasTime: Boolean = true)

internal fun datesDisagree(dates: List<DetailsDate>, zone: ZoneId): Boolean {
    val present = dates.filter { it.millis != null }
    val exact = present.filter { it.hasTime }.map { Instant.ofEpochMilli(requireNotNull(it.millis)) }
    if (exact.size > 1 && Duration.between(exact.min(), exact.max()) > Duration.ofMinutes(1)) return true
    if (present.all { it.hasTime }) return false
    return present.map { Instant.ofEpochMilli(requireNotNull(it.millis)).atZone(zone).toLocalDate() }.distinct().size > 1
}

private fun DateSource.label(): Int = when (this) {
    DateSource.EXIF -> R.string.details_date_exif
    DateSource.MEDIA_STORE -> R.string.details_date_media_store
    DateSource.FILE_NAME -> R.string.details_date_file_name
    DateSource.MODIFIED -> R.string.details_date_modified
}
