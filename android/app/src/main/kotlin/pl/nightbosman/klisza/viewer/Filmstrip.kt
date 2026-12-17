package pl.nightbosman.klisza.viewer

import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.KliszaApplication
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.albums.inPrivateAlbum
import pl.nightbosman.klisza.core.designsystem.KliszaHaptic
import pl.nightbosman.klisza.core.designsystem.KliszaHaptics
import pl.nightbosman.klisza.core.designsystem.KliszaMotion
import pl.nightbosman.klisza.core.designsystem.KliszaShapes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.KliszaSpecialColors
import pl.nightbosman.klisza.core.designsystem.LocalKliszaAnimationsEnabled
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.designsystem.rememberKliszaHaptics
import pl.nightbosman.klisza.core.media.FILMSTRIP_FRAME_COUNT
import pl.nightbosman.klisza.core.media.FILMSTRIP_FRAME_EDGE
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.PolishFormats
import pl.nightbosman.klisza.core.model.ThumbnailRequest
import pl.nightbosman.klisza.core.model.mediaDuration

private val playheadRadius = 6.dp

@Composable
internal fun Filmstrip(playback: ViewerVideoPlayback, uri: Uri, item: GridMediaItem) {
    val loader = (LocalContext.current.applicationContext as KliszaApplication).filmstrips
    val isPrivate = item.inPrivateAlbum
    val cacheKey = remember(uri, item.mediaId, item.mediaStoreId, isPrivate, item.generationModified, item.modifiedAtMs, item.sizeBytes) {
        if (isPrivate || item.mediaStoreId != null) {
            ThumbnailRequest(uri.toString(), item.mediaId, item.generationModified,
                item.modifiedAtMs, item.sizeBytes, mediaType = item.mediaType).cacheKey
        } else null
    }
    val initialFrames = remember(uri, cacheKey, isPrivate, loader) {
        when {
            cacheKey == null -> null
            isPrivate -> loader.peekPrivate(cacheKey)
            else -> loader.peek(cacheKey)
        }
    }
    val frames = key(uri, cacheKey, isPrivate) {
        val bitmap by produceState(initialFrames) {
            if (value != null) return@produceState
            value = if (isPrivate && cacheKey != null) loader.loadPrivate(uri, cacheKey)
            else loader.load(uri, cacheKey) { ready -> launch { value = ready } }
        }
        bitmap
    }
    val duration = playback.durationMs.takeIf { it > 0 } ?: item.durationMs?.coerceAtLeast(0L) ?: 0L
    val total = remember(duration) { mediaDuration(duration) }
    val label = stringResource(R.string.viewer_filmstrip)
    val resources = LocalResources.current
    val haptics = rememberKliszaHaptics()
    // Sync playhead before the first draw when returning from immersive mode.
    DisposableEffect(playback) {
        playback.updatePlayhead()
        onDispose { }
    }
    LaunchedEffect(playback, playback.playing) {
        playback.updatePlayhead()
        while (playback.playing) {
            playback.updatePlayhead()
            withFrameNanos { }
        }
    }
    val semanticPositionMs = remember(playback, duration) {
        derivedStateOf {
            val clamped = playback.playheadMs.coerceIn(0L, duration)
            if (playback.playing) (clamped / 1_000L) * 1_000L else clamped
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(KliszaSpacing.touchTarget)
            .testTag("viewer_filmstrip")
            .semantics {
                val position = semanticPositionMs.value
                contentDescription = label
                stateDescription = PolishFormats.text(
                    resources.getString(R.string.viewer_filmstrip_position, mediaDuration(position), total))
                if (playback.canSeek) {
                    progressBarRangeInfo = ProgressBarRangeInfo(position.toFloat(), 0f..duration.toFloat())
                    setProgress { value -> value.isFinite() && playback.seekPaused(value.roundToLong()) }
                }
            }.filmstripGestures(playback, haptics)) {
            FilmstripFrames(frames, Modifier.matchParentSize())
            Canvas(Modifier.matchParentSize()) {
                val position = playback.playheadMs.coerceIn(0L, duration)
                val radius = playheadRadius.toPx().coerceAtMost(size.width / 2)
                val fraction = if (duration > 0) (position.toDouble() / duration).toFloat() else 0f
                val x = radius + (size.width - 2 * radius) * fraction
                val start = Offset(x, 0f)
                val end = Offset(x, size.height)
                val handle = Offset(x, size.height / 2)
                drawLine(Color.Black, start, end, 5.dp.toPx())
                drawCircle(Color.Black, radius, handle)
                drawLine(KliszaSpecialColors.viewerContent, start, end, 3.dp.toPx())
                drawCircle(KliszaSpecialColors.viewerContent, (radius - 1.dp.toPx()).coerceAtLeast(0f), handle)
            }
        }
        Row(Modifier.fillMaxWidth().background(KliszaSpecialColors.viewerScrimBottom, KliszaShapes.chip)
            .clearAndSetSemantics { }.padding(horizontal = KliszaSpacing.unit),
            horizontalArrangement = Arrangement.SpaceBetween) {
            FilmstripElapsed(playback, duration)
            Text(total, color = KliszaSpecialColors.viewerContent, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun FilmstripElapsed(playback: ViewerVideoPlayback, duration: Long) {
    val elapsed by remember(playback, duration) {
        derivedStateOf { mediaDuration(playback.playheadMs.coerceIn(0L, duration)) }
    }
    Text(elapsed, color = KliszaSpecialColors.viewerContent, style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun FilmstripFrames(frames: Bitmap?, modifier: Modifier) {
    val image = remember(frames) { frames?.asImageBitmap() }
    val animations = LocalKliszaAnimationsEnabled.current
    val alpha = remember { Animatable(if (frames != null || !animations) 1f else 0f) }
    LaunchedEffect(image != null, animations) {
        when {
            !animations -> alpha.snapTo(1f)
            image == null -> alpha.snapTo(0f)
            alpha.value < 1f -> alpha.animateTo(1f, KliszaMotion.viewerEffects())
        }
    }
    Canvas(modifier.clip(KliszaShapes.chip).background(KliszaSpecialColors.viewerScrimBottom)) {
        if (image == null || size.height < 1f) return@Canvas
        val frameAlpha = alpha.value.coerceIn(0f, 1f)
        if (frameAlpha <= 0f) return@Canvas
        val frameHeight = size.height.roundToInt()
        val cellWidth = size.width / FILMSTRIP_FRAME_COUNT
        for (index in 0 until FILMSTRIP_FRAME_COUNT) {
            val left = (index * cellWidth).roundToInt()
            val width = ((index + 1) * cellWidth).roundToInt() - left
            if (width < 1) continue
            val aspect = width.toDouble() / frameHeight
            val sourceWidth = (FILMSTRIP_FRAME_EDGE * minOf(1.0, aspect)).roundToInt().coerceAtLeast(1)
            val sourceHeight = (FILMSTRIP_FRAME_EDGE / maxOf(1.0, aspect)).roundToInt().coerceAtLeast(1)
            drawImage(image, srcOffset = IntOffset(index * FILMSTRIP_FRAME_EDGE + (FILMSTRIP_FRAME_EDGE - sourceWidth) / 2,
                (FILMSTRIP_FRAME_EDGE - sourceHeight) / 2), srcSize = IntSize(sourceWidth, sourceHeight),
                dstOffset = IntOffset(left, 0), dstSize = IntSize(width, frameHeight), alpha = frameAlpha)
            if (index > 0) drawLine(Color.Black.copy(alpha = .35f * frameAlpha), Offset(left.toFloat(), 0f),
                Offset(left.toFloat(), size.height), 1.dp.toPx())
        }
    }
}

private fun Modifier.filmstripGestures(playback: ViewerVideoPlayback, haptics: KliszaHaptics) =
    pointerInput(playback, haptics) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            if (!playback.canSeek) return@awaitEachGesture
            val inset = playheadRadius.toPx().coerceAtMost(size.width / 2f)
            val span = (size.width - 2 * inset).coerceAtLeast(1f)
            var dragging = false
            var lastTarget = positionAt(down.position.x, inset, span, playback.durationMs)
            var previousSecond = lastTarget / 1_000
            var lastHapticMs = 0L
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    change.consume()
                    val target = positionAt(change.position.x, inset, span, playback.durationMs)
                    lastTarget = target
                    if (!change.pressed) {
                        if (dragging) playback.finishScrub(target) else playback.seekPaused(target)
                        dragging = false
                        break
                    }
                    if (!dragging && abs(change.position.x - down.position.x) >= slop) dragging = playback.beginScrub()
                    if (!dragging) continue
                    playback.previewScrub(target)
                    val second = target / 1_000
                    if (second != previousSecond) {
                        val now = SystemClock.uptimeMillis()
                        if (now - lastHapticMs >= FILMSTRIP_HAPTIC_COOLDOWN_MS) {
                            lastHapticMs = now
                            haptics.play(KliszaHaptic.FILMSTRIP_SECOND)
                        }
                        previousSecond = second
                    }
                }
            } finally {
                if (dragging) playback.finishScrub(lastTarget)
            }
        }
    }

private const val FILMSTRIP_HAPTIC_COOLDOWN_MS = 45L

private fun positionAt(x: Float, inset: Float, span: Float, durationMs: Long): Long =
    (((x - inset) / span).coerceIn(0f, 1f).toDouble() * durationMs).roundToLong()
