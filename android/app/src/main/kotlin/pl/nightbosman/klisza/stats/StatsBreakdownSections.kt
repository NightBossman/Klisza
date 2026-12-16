package pl.nightbosman.klisza.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import java.time.format.TextStyle
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaTextButton
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.designsystem.rememberKliszaFlingBehavior
import pl.nightbosman.klisza.core.model.DetectedFormat
import pl.nightbosman.klisza.core.model.PolishFormats

@Composable
internal fun StatsFormatsSection(stats: StatsBreakdowns) = StatsSection(R.string.stats_formats_quality) {
    val unknown = stringResource(R.string.stats_unknown)
    StatsSubheading(R.string.stats_formats)
    StatsCounts(stats.formats) {
        when (it) {
            null -> unknown
            DetectedFormat.THREE_GP.name -> stringResource(R.string.stats_format_3gp)
            else -> it
        }
    }
    StatsSubheading(R.string.stats_video_resolutions)
    StatsCounts(stats.videoResolutions, limit = STATS_RESOLUTIONS_SHOWN, tag = "stats_resolutions") {
        it?.let { size -> stringResource(R.string.stats_dimensions, size.width, size.height) } ?: unknown
    }
    StatsSubheading(R.string.stats_frame_rate)
    StatsProgress(stats.frameRateAnalysis)
    StatsCounts(stats.frameRates, showEmpty = stats.frameRateAnalysis.completed == stats.frameRateAnalysis.total) {
        it?.let { fps -> stringResource(R.string.stats_frames_per_second, number(fps)) } ?: unknown
    }
}

@Composable
internal fun StatsCamerasSection(stats: StatsBreakdowns) = StatsSection(R.string.stats_cameras) {
    StatsProgress(stats.cameraAnalysis)
    StatsCounts(stats.cameras, showEmpty = stats.cameraAnalysis.completed == stats.cameraAnalysis.total) {
        it ?: stringResource(R.string.stats_unknown)
    }
}

@Composable
internal fun StatsFoldersSection(stats: StatsBreakdowns) = StatsSection(R.string.stats_folders) {
    if (stats.foldersByCount.isEmpty()) {
        StatsEmpty()
    } else {
        StatsSubheading(R.string.stats_folders_by_count)
        stats.foldersByCount.forEach { StatsFolderRow(it, number(it.count)) }
        StatsSubheading(R.string.stats_folders_by_size)
        stats.foldersBySize.forEach { StatsFolderRow(it, PolishFormats.bytes(it.sizeBytes)) }
    }
}

@Composable
private fun StatsFolderRow(folder: StatsFolder, value: String) {
    Column {
        StatsValue(folder.name.ifBlank { stringResource(R.string.stats_root_folder) }, value)
        val parent = folder.path.trimEnd('/').substringBeforeLast('/', "")
        if (parent.isNotEmpty()) Text(parent, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun StatsScreenshotsSection(sources: List<StatsCount<StatsSource?>>) = StatsSection(R.string.albums_screenshots) {
    StatsCounts(sources) { it?.let { source -> source.label ?: source.packageName } ?: stringResource(R.string.stats_unknown_source) }
}

@Composable
internal fun StatsTimeSection(time: StatsTime, openMonth: (YearMonth) -> Unit) = StatsSection(R.string.stats_time) {
    val latestYear = time.years.keys.maxOrNull()
    if (latestYear == null) {
        StatsEmpty()
    } else {
        StatsYearMonthCharts(time, latestYear, openMonth)
        time.mostActivePhotoDay?.let {
            StatsSubheading(R.string.stats_busiest_photo_day)
            StatsValue(PolishFormats.dateTitle(stringResource(R.string.tile_date_pattern), it.key), number(it.count))
        }
        StatsSubheading(R.string.stats_weekdays)
        StatsChart(time.weekdays.map {
            StatsBar(it.key.getDisplayName(TextStyle.SHORT, PolishFormats.locale),
                it.key.getDisplayName(TextStyle.FULL, PolishFormats.locale), it.count)
        })
        StatsSubheading(R.string.stats_hours)
        if (time.hours.none { it.count > 0 }) StatsEmpty() else StatsChart(time.hours.map {
            val hour = it.key.toString().padStart(2, '0')
            StatsBar(hour, stringResource(R.string.stats_hour_accessibility, hour), it.count)
        })
    }
}

@Composable
private fun StatsYearMonthCharts(time: StatsTime, latestYear: Int, openMonth: (YearMonth) -> Unit) {
    var selectedYear by rememberSaveable { mutableStateOf<Int?>(null) }
    val year = selectedYear?.takeIf { it in time.years } ?: latestYear
    val monthFormat = stringResource(R.string.date_header_month_pattern)
    StatsSubheading(R.string.stats_years)
    StatsChart(time.years.entries.sortedByDescending { it.key }.map { (value, count) ->
        StatsBar(value.toString(), value.toString(), count, selected = value == year, onClick = { selectedYear = value })
    })
    StatsSubheading(stringResource(R.string.stats_months, year))
    key(year) {
        StatsChart((1..12).map { monthNumber ->
            val month = YearMonth.of(year, monthNumber)
            val label = month.month.getDisplayName(TextStyle.SHORT_STANDALONE, PolishFormats.locale)
            val count = time.months[month] ?: 0
            StatsBar(label, PolishFormats.dateTitle(monthFormat, month.atDay(1)), count, tag = "stats_month_$month",
                onClick = if (count > 0) ({ openMonth(month) }) else null)
        })
    }
}

private data class StatsBar(val label: String, val description: String, val count: Int,
    val tag: String? = null, val selected: Boolean? = null, val onClick: (() -> Unit)? = null)

@Composable
private fun StatsChart(bars: List<StatsBar>) {
    val maximum = bars.maxOf { it.count }.coerceAtLeast(1)
    val color = MaterialTheme.colorScheme.primary
    val barShape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
    val format = remember { PolishFormats.number() }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior()),
        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        bars.forEach { bar ->
            val count = format.format(bar.count)
            val description = stringResource(R.string.stats_label_value, bar.description, count)
            val click = bar.onClick
            val modifier = Modifier.widthIn(min = 48.dp)
                .then(if (bar.tag == null) Modifier else Modifier.testTag(bar.tag))
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    if (bar.selected != null) selected = bar.selected
                }
                .then(if (click == null) Modifier else Modifier.clickable(role = Role.Button, onClick = click))
                .then(if (bar.selected == true) Modifier.border(1.dp, color, MaterialTheme.shapes.small) else Modifier)
                .padding(horizontal = 4.dp, vertical = KliszaSpacing.unit)
            Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(count, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall)
                Box(Modifier.width(28.dp).height(56.dp), contentAlignment = Alignment.BottomCenter) {
                    if (bar.count > 0) Box(Modifier.fillMaxWidth()
                        .height((56.dp * (bar.count.toFloat() / maximum)).coerceAtLeast(1.dp)).background(color, barShape))
                }
                Text(bar.label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun StatsProgress(analysis: StatsAnalysis) {
    if (analysis.completed < analysis.total) {
        val percent = (100L * analysis.completed / analysis.total).toInt()
        Text(stringResource(R.string.stats_analysis, percent), style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(progress = { analysis.fraction }, modifier = Modifier.fillMaxWidth())
    }
}

internal const val STATS_RESOLUTIONS_SHOWN = 10

@Composable
private fun <T> StatsCounts(rows: List<StatsCount<T>>, showEmpty: Boolean = true, limit: Int? = null, tag: String? = null,
    label: @Composable (T) -> String) {
    if (rows.isEmpty() && showEmpty) StatsEmpty()
    var expanded by rememberSaveable(tag) { mutableStateOf(false) }
    val folded = limit != null && rows.size > limit
    (if (folded && !expanded) rows.take(limit) else rows).forEach { StatsValue(label(it.key), number(it.count)) }
    if (folded) KliszaTextButton({ expanded = !expanded }, Modifier.then(if (tag == null) Modifier else Modifier.testTag("${tag}_toggle"))) {
        Text(if (expanded) stringResource(R.string.stats_collapse) else stringResource(R.string.stats_show_all, number(rows.size)))
    }
}

@Composable
private fun StatsSubheading(title: Int) = StatsSubheading(stringResource(title))

@Composable
private fun StatsSubheading(title: String) {
    Text(title, Modifier.padding(top = KliszaSpacing.unit).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun StatsEmpty() {
    Text(stringResource(R.string.stats_no_breakdown_data), style = MaterialTheme.typography.bodyMedium)
}

private fun number(value: Int) = PolishFormats.number().format(value)
