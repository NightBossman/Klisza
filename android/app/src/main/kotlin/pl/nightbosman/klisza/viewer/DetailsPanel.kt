package pl.nightbosman.klisza.viewer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.LruCache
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
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.coroutines.CompletableDeferred
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.albums.inPrivateAlbum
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
import pl.nightbosman.klisza.core.model.MediaType
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.mediaDuration

private data class DetailsCacheKey(
    val uri: Uri,
    val generation: Long,
    val modifiedAtMs: Long,
    val sizeBytes: Long,
    val locationAllowed: Boolean,
    val zone: ZoneId,
    val isPrivate: Boolean,
)

private val detailsCache = LruCache<DetailsCacheKey, MediaDetails>(16)
private val detailsInFlight = ConcurrentHashMap<DetailsCacheKey, CompletableDeferred<MediaDetails>>()

internal fun clearPrivateMediaDetails() = synchronized(detailsCache) {
    for (key in detailsCache.snapshot().keys) {
        if (key.isPrivate) detailsCache.remove(key)
    }
}

private fun detailsCacheKey(context: Context, item: GridMediaItem, uri: Uri, zone: ZoneId): DetailsCacheKey {
    val locationAllowed = context.checkSelfPermission(Manifest.permission.ACCESS_MEDIA_LOCATION) == PackageManager.PERMISSION_GRANTED
    return DetailsCacheKey(uri, item.generationModified, item.modifiedAtMs, item.sizeBytes, locationAllowed, zone, item.inPrivateAlbum)
}

internal fun peekMediaDetails(context: Context, item: GridMediaItem, uri: Uri, zone: ZoneId): MediaDetails? {
    val key = detailsCacheKey(context, item, uri, zone)
    return synchronized(detailsCache) { detailsCache.get(key) }
}

internal suspend fun prefetchMediaDetails(context: Context, item: GridMediaItem, uri: Uri, zone: ZoneId): MediaDetails {
    val key = detailsCacheKey(context, item, uri, zone)
    synchronized(detailsCache) { detailsCache.get(key) }?.let { return it }
    val created = CompletableDeferred<MediaDetails>()
    val existing = detailsInFlight.putIfAbsent(key, created)
    if (existing != null) return existing.await()
    return try {
        val loaded = readMediaDetails(context, uri, item.mediaType, key.locationAllowed, zone)
        synchronized(detailsCache) { detailsCache.put(key, loaded) }
        created.complete(loaded)
        loaded
    } catch (error: Throwable) {
        created.completeExceptionally(error)
        throw error
    } finally {
        detailsInFlight.remove(key, created)
    }
}

@Composable
internal fun DetailsPanelContent(item: GridMediaItem, uri: Uri, indexed: IndexedViewerDetails?) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val cached = remember(context, uri, item.generationModified, item.modifiedAtMs, item.sizeBytes, zone) {
        peekMediaDetails(context, item, uri, zone)
    }
    val content by produceState(cached, context, uri, item.generationModified, item.modifiedAtMs, item.sizeBytes, zone) {
        if (value == null) value = prefetchMediaDetails(context, item, uri, zone)
    }
    val record = indexed?.item?.takeIf {
        it.generationModified == item.generationModified && it.modifiedAtMs == item.modifiedAtMs &&
            it.sizeBytes == item.sizeBytes && it.path == item.path
    }
    val unknown = stringResource(R.string.details_unknown)
    val loading = content == null
    val placeholder = if (loading) stringResource(R.string.details_loading) else unknown
    val dimensions = content?.dimensions ?: record?.let { MediaDimensions(it.width, it.height, it.rotationDegrees) }
        ?: MediaDimensions(item.width, item.height)
    val name = remember(item.displayName) { FileNameParser.parse(item.displayName) }
    val dates = remember(content?.exifTakenAtMs, record?.exifTakenAtMs, record?.mediaStoreTakenAtMs,
        record?.fileNameTakenAtMs, record?.addedAtMs, record?.ownerPackageName, item.modifiedAtMs, name, zone) {
        val downloaded = record?.let {
            DatePolicy.downloadedAtMs(it.path, it.displayName, it.ownerPackageName, it.addedAtMs, it.modifiedAtMs)
        }
        listOfNotNull(
            downloaded?.let { DetailsDate(DateSource.DOWNLOADED, it) },
            DetailsDate(DateSource.EXIF, content?.exifTakenAtMs ?: record?.exifTakenAtMs),
            DetailsDate(DateSource.MEDIA_STORE, record?.mediaStoreTakenAtMs),
            DetailsDate(DateSource.FILE_NAME, record?.fileNameTakenAtMs ?: DatePolicy(Instant.now(), zone).fileNameTakenAtMs(name), name.hasTime),
            DetailsDate(DateSource.MODIFIED, item.modifiedAtMs.takeIf { it > 0 }),
        )
    }
    val hdr = content?.hdr == true || record?.isHdr == true || item.isHdr
    val number = remember { PolishFormats.number() }
    ViewerSheetBody(R.string.viewer_details) {
        Column(Modifier.fillMaxWidth().padding(horizontal = KliszaSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.section)) {
            DetailsSection(R.string.details_file) {
                DetailValue(R.string.details_format, content?.format ?: record?.detectedFormat ?: item.detectedFormat ?: placeholder)
                DetailValue(R.string.details_dimensions, if (dimensions.pixelArea > 0) stringResource(R.string.details_pixels,
                    number.format(dimensions.displayWidth), number.format(dimensions.displayHeight)) else placeholder)
                if (item.mediaType == MediaType.VIDEO) {
                    val durationMs = content?.durationMs ?: item.durationMs?.takeIf { it > 0L }
                    if (durationMs != null) DetailValue(R.string.details_duration, mediaDuration(durationMs))
                    val fps = content?.frameRate ?: record?.videoFrameRate?.toDouble()?.takeIf { it > 0.0 }
                    if (fps != null) DetailValue(R.string.details_frame_rate,
                        stringResource(R.string.stats_frames_per_second, formatDetailsFrameRate(fps)))
                    content?.bitrateBps?.let { DetailValue(R.string.details_bitrate, formatDetailsBitrate(it)) }
                }
                val sizeText = when {
                    item.sizeBytes < 0 -> unknown
                    item.sizeBytes >= 1_000 -> stringResource(R.string.details_size_with_bytes,
                        PolishFormats.bytes(item.sizeBytes), number.format(item.sizeBytes))
                    else -> stringResource(R.string.details_bytes, number.format(item.sizeBytes))
                }
                DetailValue(R.string.details_size, sizeText)
                SelectionContainer {
                    DetailValue(R.string.details_path, content?.fullPath ?: item.path.takeIf { loading && it.isNotBlank() } ?: placeholder)
                }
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
                    val missing = if (loading && date.source == DateSource.EXIF) placeholder else unknown
                    val text = if (time == null) parts?.first ?: missing
                        else stringResource(R.string.viewer_date_time, parts.first, time)
                    DetailValue(date.source.label(), text)
                }
            }
            if (content?.camera != null || content?.coordinates != null) {
                DetailsSection(R.string.details_capture) {
                    content?.camera?.let { CameraDetails(it) }
                    content?.coordinates?.let {
                        val coordinate = remember { PolishFormats.number(6) }
                        SelectionContainer {
                            DetailValue(R.string.details_gps, stringResource(R.string.details_coordinates,
                                coordinate.format(it.latitude), coordinate.format(it.longitude)))
                        }
                    }
                }
            }
            DetailsSection(R.string.details_color) {
                DetailValue(R.string.details_color_space, content?.colorSpace ?: placeholder)
                DetailValue(R.string.details_hdr, when {
                    hdr -> stringResource(R.string.details_yes)
                    content?.hdr == false -> stringResource(R.string.details_no)
                    else -> placeholder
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
    camera.exposureSeconds?.takeIf { it.isFinite() && it > 0.0 }?.let {
        val inverse = 1 / it
        val denominator = inverse.roundToLong()
        val formatted = if (denominator > 1 && abs(inverse - denominator) / inverse < .01) {
            stringResource(R.string.details_exposure_fraction, number.format(denominator))
        } else {
            val decimal = remember { PolishFormats.number(8) }
            stringResource(R.string.details_exposure_seconds, decimal.format(it))
        }
        DetailValue(R.string.details_exposure, formatted)
    }
    camera.focalLengthMm?.let {
        DetailValue(R.string.details_focal_length, stringResource(R.string.details_millimeters, number.format(it)))
    }
}

internal fun formatDetailsFrameRate(fps: Double): String {
    val rounded = fps.roundToLong()
    return if (abs(fps - rounded) < 0.01) PolishFormats.number(0).format(rounded)
    else PolishFormats.number(2).format(fps)
}

internal fun formatDetailsBitrate(bps: Long): String = when {
    bps >= 1_000_000 -> PolishFormats.quantity(bps / 1_000_000.0, "Mb/s")
    bps >= 1_000 -> PolishFormats.quantity(bps / 1_000.0, "kb/s", 0)
    else -> PolishFormats.quantity(bps, "b/s", 0)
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
    DateSource.DOWNLOADED -> R.string.details_date_downloaded
    DateSource.EXIF -> R.string.details_date_exif
    DateSource.MEDIA_STORE -> R.string.details_date_media_store
    DateSource.FILE_NAME -> R.string.details_date_file_name
    DateSource.MODIFIED -> R.string.details_date_modified
}
