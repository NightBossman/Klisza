package pl.nightbosman.klisza.stats

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import pl.nightbosman.klisza.BackButton
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.VisibilitySwitch
import pl.nightbosman.klisza.albums.CoverImage
import pl.nightbosman.klisza.core.data.StatsMedia
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*
import pl.nightbosman.klisza.navigation.NavigationViewModel
import pl.nightbosman.klisza.navigation.ViewerState
import pl.nightbosman.klisza.photos.LocalPhotosCalendar
import pl.nightbosman.klisza.photos.PhotosEmptyState
import pl.nightbosman.klisza.photos.PhotosViewModel
import pl.nightbosman.klisza.photos.rememberPhotosCalendar
import pl.nightbosman.klisza.viewer.Viewer
import java.time.Instant
import java.time.ZoneId

private sealed interface StatsRead {
    data object Loading : StatsRead
    data object NoAccess : StatsRead
    data object Failed : StatsRead
    data class Ready(val snapshot: StatsSnapshot) : StatsRead
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatsRoute(repository: StatsRepository, settings: AppSettings, allFiles: Boolean, canReadMedia: Boolean, onGrantMedia: () -> Unit,
    saving: Boolean, writeFailed: Boolean, setIncludeHidden: (Boolean) -> Unit,
    navigation: NavigationViewModel, viewer: ViewerState?, photos: PhotosViewModel?,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, setVideoMuted: ((Boolean) -> Unit)?,
    followSystemBars: Boolean = false) {
    var attempt by rememberSaveable { mutableIntStateOf(0) }
    val (_, zone) = LocalPhotosCalendar.current ?: rememberPhotosCalendar(active = true)
    val resultFlow = remember(repository, settings.includeHiddenInStats, allFiles, settings.trashRetention, zone, attempt) {
        repository.observeResult(settings.includeHiddenInStats, allFiles, settings.trashRetention, zone, attempt)
    }
    var lastReady by remember { mutableStateOf<StatsSnapshot?>(null) }
    val read = if (!canReadMedia) StatsRead.NoAccess else key(resultFlow) {
        val initial = (resultFlow as? SharedFlow<Result<StatsSnapshot>>)?.replayCache?.lastOrNull()
        val latest = resultFlow.collectAsStateWithLifecycle(initialValue = initial).value
        when {
            latest == null -> lastReady?.let(StatsRead::Ready) ?: StatsRead.Loading
            latest.isSuccess -> StatsRead.Ready(latest.getOrThrow().also { lastReady = it })
            else -> StatsRead.Failed
        }
    }
    val onBack: () -> Unit = { navigation.back() }
    androidx.activity.compose.BackHandler(enabled = LocalOverlayActive.current, onBack = onBack)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility))
            .then(if (viewer == null) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() }).testTag("stats_screen")) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = KliszaSpacing.unit, end = KliszaSpacing.screen),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                BackButton(onBack)
                Text(stringResource(R.string.stats_title), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall)
            }
            val scroll = androidx.compose.foundation.lazy.rememberLazyListState()
            KliszaSectionTransition(read, Modifier.weight(1f).fillMaxWidth(), contentKey = { it::class }) { currentRead ->
                when (currentRead) {
                    StatsRead.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        KliszaLoadingIndicator(Modifier.size(48.dp))
                    }
                    StatsRead.NoAccess -> PhotosEmptyState(KliszaIcons.Lock, stringResource(R.string.onboarding_media_description),
                        stringResource(R.string.onboarding_grant), onAction = onGrantMedia)
                    StatsRead.Failed -> PhotosEmptyState(KliszaIcons.TriangleAlert, stringResource(R.string.stats_read_failed),
                        stringResource(R.string.onboarding_retry), onAction = { attempt++ }, error = true)
                    is StatsRead.Ready -> Box(Modifier.fillMaxSize()) {
                        LazyColumn(state = scroll, modifier = Modifier.fillMaxSize().testTag("stats_scroll"),
                            flingBehavior = rememberKliszaFlingBehavior(),
                            contentPadding = PaddingValues(KliszaSpacing.screen),
                            verticalArrangement = Arrangement.spacedBy(KliszaSpacing.section)) {
                        item {
                            VisibilitySwitch(settings.includeHiddenInStats, saving, R.string.stats_include_hidden, setIncludeHidden)
                            if (writeFailed) Text(stringResource(R.string.onboarding_write_failed), color = MaterialTheme.colorScheme.error)
                            if (settings.includeHiddenInStats && !allFiles) Text(stringResource(R.string.stats_system_hidden_access),
                                style = MaterialTheme.typography.bodySmall)
                        }
                        val snapshot = currentRead.snapshot
                        val gallery = snapshot.gallery
                        item { StatsSummary(gallery) }
                        item {
                            StatsRecordSection(R.string.stats_photo_records, gallery.photoRecords, snapshot, loadThumbnail,
                                onOpen = { navigation.openViewer(it.item.mediaId, settings.viewerChrome) },
                                onGrid = { navigation.revealInGrid(it.item.mediaId, it.albumId, it.hidden) })
                        }
                        item {
                            StatsRecordSection(R.string.stats_video_records, gallery.videoRecords, snapshot, loadThumbnail,
                                onOpen = { navigation.openViewer(it.item.mediaId, settings.viewerChrome) },
                                onGrid = { navigation.revealInGrid(it.item.mediaId, it.albumId, it.hidden) },
                                totalDuration = gallery.videoDurationMs)
                        }
                        val breakdowns = snapshot.breakdowns
                        item { StatsFormatsSection(breakdowns) }
                        item { StatsCamerasSection(breakdowns) }
                        item { StatsTimeSection(breakdowns.time, navigation::openStatsMonth) }
                        item { StatsFoldersSection(breakdowns) }
                        item { StatsScreenshotsSection(breakdowns.screenshotSources) }
                        item { StatsBackupSection(snapshot.backup) }
                        item { StatsTrashSection(snapshot.trash) }
                        item {
                            StatsSection(R.string.stats_data_quality) {
                                StatsValue(R.string.stats_suspicious_dates, PolishFormats.number().format(gallery.suspiciousDates))
                            }
                        }
                        }
                        KliszaVerticalScrollbar(scroll)
                    }
                }
            }
        }
        if (viewer != null) {
            val entry = key(viewer.mediaId, settings.includeHiddenInStats, allFiles) {
                val flow = remember(repository) {
                    repository.observeItem(viewer.mediaId, settings.includeHiddenInStats, allFiles)
                        .map { listOfNotNull(it) }
                        .catch { if (it !is android.database.sqlite.SQLiteException) throw it else emit(emptyList()) }
                }
                flow.collectAsStateWithLifecycle(initialValue = null).value
            }
            LaunchedEffect(entry?.isEmpty()) { if (entry?.isEmpty() == true) navigation.back() }
            entry?.singleOrNull()?.let { opened ->
                val mediaId = opened.media.item.mediaId
                Viewer(listOf(opened.media.item), viewer, null, { null }, onBack, navigation::viewMedia,
                    navigation::toggleViewerChrome, observeMetadata = photos?.let { it::viewerMetadata },
                    observeDetails = photos?.let { it::viewerDetails }, videoMuted = settings.videoMuted, onVideoMuted = setVideoMuted,
                    loadVideoPosition = photos?.let { it::videoPosition }, saveVideoPosition = photos?.let { it::saveVideoPosition },
                    onOpen = photos?.let { it::recordOpen },
                    localUris = opened.localUri?.let { mapOf(mediaId to it) }.orEmpty(),
                    followSystemBars = followSystemBars)
            }
        }
    }
}

@Composable
private fun StatsSummary(stats: Stats) {
    val number = remember { PolishFormats.number() }
    StatsSection(R.string.stats_summary) {
        StatsValue(R.string.stats_all_items, number.format(stats.photos + stats.videos))
        StatsValue(R.string.photos_title, number.format(stats.photos))
        StatsValue(R.string.albums_videos, number.format(stats.videos))
        StatsValue(R.string.stats_storage, PolishFormats.bytes(stats.sizeBytes))
        StatsValue(R.string.stats_average_size, PolishFormats.bytes(stats.averageBytes))
    }
}

@Composable
private fun StatsBackupSection(backup: StatsBackup) {
    val number = remember { PolishFormats.number() }
    val percentage = remember { java.text.NumberFormat.getPercentInstance(PolishFormats.locale) }
    StatsSection(R.string.stats_backup) {
        StatsValue(R.string.stats_archived_albums, number.format(backup.albumCount))
        StatsValue(R.string.stats_archived_on_pc, percentage.format(backup.onPcFraction))
        StatsValue(R.string.stats_archived_waiting, number.format(backup.waiting))
        StatsValue(R.string.stats_last_archive, backup.lastArchiveAt?.let { statsDate(it, showTime = true) }
            ?: stringResource(R.string.stats_archive_no_date))
    }
}

@Composable
private fun StatsTrashSection(trash: StatsTrash) {
    StatsSection(R.string.albums_trash) {
        StatsValue(R.string.stats_all_items, PolishFormats.number().format(trash.count))
        StatsValue(R.string.stats_storage, PolishFormats.bytes(trash.sizeBytes))
        StatsValue(R.string.stats_next_deletion, trash.nextDeletionMs?.let { statsDate(it, showTime = true) }
            ?: stringResource(R.string.stats_no_deletion))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatsRecordSection(title: Int, records: List<StatsRecord>, snapshot: StatsSnapshot,
    loadThumbnail: suspend (ThumbnailRequest) -> Bitmap?, onOpen: (StatsMedia) -> Unit, onGrid: (StatsMedia) -> Unit,
    totalDuration: Long? = null) {
    StatsSection(title) {
        if (totalDuration != null) StatsValue(R.string.stats_total_duration, statsDuration(totalDuration))
        if (records.isEmpty()) Text(stringResource(R.string.stats_no_records), style = MaterialTheme.typography.bodyMedium)
        records.forEachIndexed { index, record ->
            if (index > 0) HorizontalDivider()
            val item = record.media.item
            val label = stringResource(record.kind.label(item.mediaType))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                val recordEdgePx = with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.roundToPx() }
                Row(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit * 1.5f), verticalAlignment = Alignment.CenterVertically) {
                    CoverImage(item, Modifier.size(56.dp), RoundedCornerShape(12.dp),
                        if (item.mediaType == MediaType.IMAGE) KliszaIcons.Image else KliszaIcons.Clapperboard,
                        loadThumbnail, uri = snapshot.localUris[item.mediaId], knownEdgePx = recordEdgePx)
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(record.value(), style = MaterialTheme.typography.titleMedium)
                    }
                }
                val tag = "stats_" + item.mediaType.name + "_" + record.kind.name
                FlowRow(horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
                    KliszaTextButton({ onOpen(record.media) }, Modifier.testTag(tag + "_open")) {
                        Text(stringResource(R.string.stats_open))
                    }
                    KliszaTextButton({ onGrid(record.media) }, Modifier.testTag(tag + "_reveal")) {
                        Text(stringResource(R.string.show_in_grid))
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatsSection(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(KliszaSpacing.screen), verticalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
            Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
internal fun StatsValue(label: Int, value: String) = StatsValue(stringResource(label), value)

@Composable
internal fun StatsValue(label: String, value: String) {
    Text(stringResource(R.string.stats_label_value, label, value), style = MaterialTheme.typography.bodyLarge)
}

private fun StatsRecordKind.label(type: MediaType): Int {
    val photo = type == MediaType.IMAGE
    return when (this) {
        StatsRecordKind.OLDEST -> if (photo) R.string.stats_oldest_photo else R.string.stats_oldest_video
        StatsRecordKind.NEWEST -> if (photo) R.string.stats_newest_photo else R.string.stats_newest_video
        StatsRecordKind.LARGEST -> if (photo) R.string.stats_largest_photo else R.string.stats_largest_video
        StatsRecordKind.SMALLEST -> if (photo) R.string.stats_smallest_photo else R.string.stats_smallest_video
        StatsRecordKind.HIGHEST_RESOLUTION -> R.string.stats_highest_resolution
        StatsRecordKind.LOWEST_RESOLUTION -> R.string.stats_lowest_resolution
        StatsRecordKind.LONGEST -> R.string.stats_longest_video
        StatsRecordKind.SHORTEST -> R.string.stats_shortest_video
    }
}

@Composable
private fun StatsRecord.value(): String {
    val item = media.item
    val width = if (media.rotationDegrees % 180 == 0) item.width else item.height
    val height = if (media.rotationDegrees % 180 == 0) item.height else item.width
    val dimensions = if (width > 0 && height > 0) stringResource(R.string.stats_dimensions, width, height) else null
    return when (kind) {
        StatsRecordKind.OLDEST, StatsRecordKind.NEWEST -> statsDate(requireNotNull(item.takenAt))
        StatsRecordKind.LARGEST, StatsRecordKind.SMALLEST -> {
            val size = PolishFormats.bytes(item.sizeBytes)
            if (dimensions == null) size else stringResource(R.string.stats_label_value, size, dimensions)
        }
        StatsRecordKind.HIGHEST_RESOLUTION, StatsRecordKind.LOWEST_RESOLUTION -> requireNotNull(dimensions)
        StatsRecordKind.LONGEST, StatsRecordKind.SHORTEST -> statsDuration(requireNotNull(item.durationMs))
    }
}

@Composable
private fun statsDate(timeMs: Long, showTime: Boolean = false) =
    PolishFormats.text(PolishFormats.date(stringResource(if (showTime) R.string.stats_deadline_pattern else R.string.tile_date_pattern))
        .format(Instant.ofEpochMilli(timeMs).atZone(ZoneId.systemDefault())))

private fun statsDuration(timeMs: Long) =
    if (timeMs in 1L..999L) PolishFormats.quantity(timeMs, "ms", 0) else mediaDuration(timeMs)
