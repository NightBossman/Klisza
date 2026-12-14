package pl.nightbosman.klisza.photos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import java.time.LocalDate
import java.time.ZoneId
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*

internal val LocalPhotosCalendar = compositionLocalOf<Pair<LocalDate, ZoneId>?> { null }

@Composable
internal fun rememberPhotosCalendar(active: Boolean): Pair<LocalDate, ZoneId> {
    fun current(): Pair<LocalDate, ZoneId> = ZoneId.systemDefault().let { LocalDate.now(it) to it }
    var calendar by remember { mutableStateOf(current()) }
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = active && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    DisposableEffect(context, running) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { calendar = current() }
        }
        if (running) {
            calendar = current()
            context.registerReceiver(receiver, IntentFilter().apply {
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }, Context.RECEIVER_NOT_EXPORTED)
        }
        onDispose { if (running) context.unregisterReceiver(receiver) }
    }
    return calendar
}

@Composable
internal fun DateHeaderText(group: PhotosTimelineGroup, header: DateHeader, today: LocalDate,
    onSelect: (() -> Unit)? = null,
    onHeight: (Long, Int) -> Unit = { _, _ -> }) {
    val date = group.date
    val pattern = if (date == null || (header == DateHeader.DAY && (date == today || date == today.minusDays(1)))) null
        else stringResource(when {
            header == DateHeader.MONTH -> R.string.date_header_month_pattern
            date.year == today.year -> R.string.date_header_day_pattern
            else -> R.string.date_header_day_year_pattern
        })
    val label = when {
        date == null -> stringResource(R.string.date_header_undated)
        header == DateHeader.DAY && date == today -> stringResource(R.string.date_header_today)
        header == DateHeader.DAY && date == today.minusDays(1) -> stringResource(R.string.date_header_yesterday)
        else -> remember(pattern, date) { PolishFormats.dateTitle(requireNotNull(pattern), date) }
    }
    Text(label, Modifier.fillMaxWidth().onSizeChanged { onHeight(group.key, it.height) }
        .testTag("date_header_${group.key}").semantics { heading() }
        .then(if (onSelect == null) Modifier else Modifier.clickable(
            onClickLabel = stringResource(R.string.selection_group), onClick = onSelect))
        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        color = MaterialTheme.colorScheme.onSurface,
        style = if (header == DateHeader.DAY) MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            else MaterialTheme.typography.titleMedium)
}
