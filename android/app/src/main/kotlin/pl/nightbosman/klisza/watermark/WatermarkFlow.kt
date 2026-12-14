package pl.nightbosman.klisza.watermark

import android.content.res.Resources
import android.database.sqlite.SQLiteException
import android.graphics.Bitmap
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.data.WatermarkPresets
import pl.nightbosman.klisza.core.designsystem.KliszaDialogPresence
import pl.nightbosman.klisza.core.designsystem.KliszaHaptic
import pl.nightbosman.klisza.core.designsystem.rememberKliszaHaptics
import pl.nightbosman.klisza.core.designsystem.polishStringResource
import pl.nightbosman.klisza.core.files.WatermarkExporter
import pl.nightbosman.klisza.core.files.WatermarkResult
import pl.nightbosman.klisza.core.files.WatermarkSource
import pl.nightbosman.klisza.core.media.loadWatermarkPreview
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.Watermark
import pl.nightbosman.klisza.core.model.WatermarkPreset

internal data class WatermarkRequest(val photos: List<WatermarkSource>, val skippedVideos: Int = 0)

@Composable
internal fun rememberWatermarkFlow(notice: SnackbarHostState): (WatermarkRequest) -> Unit {
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val noPhotos = polishStringResource(R.string.watermark_no_photos)
    val haptics = rememberKliszaHaptics()
    var request by remember { mutableStateOf<WatermarkRequest?>(null) }
    KliszaDialogPresence(request) { current, visible, onExited ->
        WatermarkFlow(current, { request = null }, visible = visible, onExited = onExited) { result ->
            request = null
            if (result.saved > 0) haptics.play(KliszaHaptic.CONFIRM)
            else if (result.hasFailures) haptics.play(KliszaHaptic.REJECT)
            scope.launch { notice.showSnackbar(result.message(resources, current.skippedVideos)) }
        }
    }
    return { next ->
        if (next.photos.isEmpty()) scope.launch {
            notice.showSnackbar(noPhotos)
        } else if (request == null) request = next
    }
}

@Composable
private fun WatermarkFlow(request: WatermarkRequest, onDismiss: () -> Unit,
    visible: Boolean = true, onExited: () -> Unit = {}, onFinished: (BatchResult) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val presetsStore = remember { WatermarkPresets((context.applicationContext as KliszaApplication).mediaIndex.metadata()) }
    val exporter = remember { WatermarkExporter(context) }
    val first = request.photos.first()
    val preview by produceState(Preview(), first) {
        value = Preview(loadWatermarkPreview(context.contentResolver, first.uri), loaded = true)
    }
    var presets by remember { mutableStateOf<List<WatermarkPreset>>(emptyList()) }
    var draft by remember { mutableStateOf(Watermark()) }
    var presetsBusy by remember { mutableStateOf(true) }
    var presetsFailed by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Int?>(null) }
    var stopping by remember { mutableStateOf(false) }
    val stop = remember { AtomicBoolean() }
    LaunchedEffect(presetsStore) {
        try {
            presets = presetsStore.load()
            presets.firstOrNull()?.let { draft = it.watermark }
        } catch (_: SQLiteException) {
            presetsFailed = true
        } finally {
            presetsBusy = false
        }
    }
    fun updatePresets(change: suspend () -> Unit) {
        if (presetsBusy) return
        presetsBusy = true
        presetsFailed = false
        scope.launch {
            try {
                change()
                presets = presetsStore.load()
            } catch (_: SQLiteException) {
                presetsFailed = true
            } finally {
                presetsBusy = false
            }
        }
    }
    fun selectPreset(preset: WatermarkPreset) {
        draft = preset.watermark
        presetsFailed = false
        scope.launch {
            try {
                presetsStore.use(preset)
                presets = presetsStore.load()
            } catch (_: SQLiteException) {
                presetsFailed = true
            }
        }
    }
    fun saveCopies() {
        if (progress != null || presetsBusy || draft.text.isBlank()) return
        val watermark = draft
        progress = 0
        scope.launch {
            val result = BatchResult()
            for ((index, photo) in request.photos.withIndex()) {
                val status = exporter.save(photo, watermark, stop::get)
                result.record(status)
                if (status == WatermarkResult.STOPPED) break
                progress = index + 1
            }
            onFinished(result)
        }
    }

    WatermarkEditor(
        draft = draft, onEdit = { draft = it }, preview = preview, presets = presets, presetsBusy = presetsBusy,
        presetsFailed = presetsFailed, skippedVideos = request.skippedVideos, photoCount = request.photos.size,
        progress = progress, stopping = stopping, onDismiss = onDismiss, onSaveCopies = ::saveCopies,
        onStop = { stop.set(true); stopping = true },
        onSavePreset = { name -> val value = draft; updatePresets { presetsStore.save(name, value) } },
        onSelectPreset = ::selectPreset,
        visible = visible, onExited = onExited,
    )
}

internal data class Preview(val bitmap: Bitmap? = null, val loaded: Boolean = false)

private class BatchResult {
    var saved = 0
        private set
    private var identical = 0
    private var unavailable = 0
    private var failed = 0
    private var stopped = false
    val hasFailures: Boolean get() = failed > 0 || unavailable > 0

    fun record(result: WatermarkResult) {
        when (result) {
            WatermarkResult.SAVED -> saved++
            WatermarkResult.ALREADY_EXISTS -> identical++
            WatermarkResult.UNAVAILABLE -> unavailable++
            WatermarkResult.FAILED -> failed++
            WatermarkResult.STOPPED -> stopped = true
        }
    }

    fun message(resources: Resources, videos: Int): String = PolishFormats.text(buildList {
        fun count(id: Int, value: Int) {
            if (value > 0) add(resources.getQuantityString(id, value, value))
        }
        if (stopped) add(resources.getString(R.string.watermark_stopped))
        count(R.plurals.watermark_saved, saved)
        count(R.plurals.watermark_identical, identical)
        count(R.plurals.watermark_unavailable, unavailable)
        count(R.plurals.watermark_failed, failed)
        count(R.plurals.watermark_skipped_videos, videos)
    }.joinToString(" "))
}
