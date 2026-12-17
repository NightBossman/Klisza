package pl.nightbosman.klisza.viewer

import android.graphics.Bitmap
import android.os.Trace
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.BenchmarkMediaSetup
import pl.nightbosman.klisza.core.designsystem.KliszaMotion
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal data class ViewerTile(val frame: Rect, val visible: Rect)
internal data class ViewerOpening(val mediaId: String, val bitmap: Bitmap?, val tile: ViewerTile?)
internal data class ViewerExit(val mediaId: String?, val tile: ViewerTile?)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal class ViewerMotion(val opening: ViewerOpening?, animations: Boolean) {
    private var entering by mutableStateOf(animations && opening?.tile != null && opening.bitmap != null)
    private val spatial = Animatable(if (entering) 0f else 1f)
    private val effects = Animatable(spatial.value)
    var exit by mutableStateOf<ViewerExit?>(null)
    var origin by mutableStateOf(Offset.Zero)
    private var dragOffsetX by mutableFloatStateOf(0f)
    private var dragFraction by mutableFloatStateOf(0f)
    private var dragReturn: Job? = null
    private var closeJob: Job? = null
    private var drawnClosing: Boolean? = null
    private var movedClosing: Boolean? = null

    val interactive: Boolean get() = !entering && exit == null
    private val controlsReadyState = derivedStateOf { exit == null && (!entering || spatial.value >= 0.65f) }
    val controlsReady: Boolean get() = controlsReadyState.value
    private val visibility: Float get() = effects.value.coerceIn(0f, 1f)
    private val dragProgress: Float get() = (dragFraction / .45f).coerceIn(0f, 1f)
    val opacity: Float get() = visibility * (1f - .75f * dragProgress)
    val imageScale: Float get() = 1f - .32f * dragProgress
    val imageAlpha: Float get() = 1f - .36f * dragProgress
    fun imageHorizontalOffset(viewportWidth: Float) = viewportWidth * dragOffsetX
    fun imageVerticalOffset(viewportHeight: Float) = viewportHeight * dragFraction
    val activeTile: ViewerTile?
        get() = if (exit != null) exit?.tile else opening?.tile?.takeIf { entering }

    fun dragTo(fractionX: Float, fractionY: Float) {
        dragReturn?.cancel()
        dragOffsetX = fractionX
        dragFraction = fractionY
    }

    fun restoreDrag(scope: CoroutineScope, animations: Boolean, scheme: MotionScheme) {
        if (exit != null) return
        if (!animations) dragTo(0f, 0f)
        else {
            val startX = dragOffsetX
            val startY = dragFraction
            dragReturn = scope.launch {
                animate(0f, 1f, animationSpec = spring(dampingRatio = 0.92f, stiffness = 1100f, visibilityThreshold = 0.0004f)) { t, _ ->
                    val clamped = t.coerceIn(0f, 1f)
                    dragOffsetX = startX * (1f - clamped)
                    dragFraction = (startY * (1f - clamped)).coerceAtLeast(0f)
                }
                dragOffsetX = 0f
                dragFraction = 0f
            }
        }
    }

    fun startClose(exitTarget: ViewerExit, scope: CoroutineScope, animations: Boolean, onDone: () -> Unit) {
        if (exit != null) return
        dragReturn?.cancel()
        exit = exitTarget
        closeJob?.cancel()
        closeJob = scope.launch {
            animate(animations, null)
            onDone()
        }
    }

    suspend fun animate(animations: Boolean, scheme: MotionScheme?) {
        val closing = exit != null
        val target = if (closing) 0f else 1f
        if (animations) coroutineScope {
            if (closing && exit?.tile == null) {
                spatial.snapTo(0f)
                effects.animateTo(0f, KliszaMotion.viewerEffects())
            } else {
                val spatialSpec = if (closing) KliszaMotion.viewerCloseSpatial() else KliszaMotion.viewerOpenSpatial()
                launch { spatial.animateTo(target, spatialSpec) }
                launch { effects.animateTo(target, KliszaMotion.viewerEffects()) }
            }
        } else {
            spatial.snapTo(target)
            effects.snapTo(target)
        }
        entering = false
        if (BenchmarkMediaSetup.isolated) markViewerFrame(if (closing) "ViewerCloseSettled" else "ViewerOpenSettled")
    }

    fun drawImage(scope: DrawScope, mediaId: String, image: ImageBitmap, zoomedFrame: Rect? = null) = with(scope) {
        val center = Offset(size.width / 2f + imageHorizontalOffset(size.width), size.height / 2f + imageVerticalOffset(size.height))
        val halfSize = Offset(size.width, size.height) * (imageScale / 2f)
        val fitted = zoomedFrame ?: fittedViewerImage(Rect(center - halfSize, center + halfSize), image.width, image.height)
        val media = if (exit == null || entering) opening?.mediaId else exit?.mediaId
        val tile = activeTile?.takeIf { mediaId == media }
        if (tile != null) {
            val progress = spatial.value.coerceIn(0f, 1f)
            val frame = lerp(tile.frame.translate(-origin), fitted, progress)
            val clip = lerp(tile.visible.translate(-origin), fitted, progress)
            val alpha = 1f - (1f - imageAlpha) * progress
            clipRect(clip.left, clip.top, clip.right, clip.bottom) { drawCropped(image, frame, alpha) }
            if (BenchmarkMediaSetup.isolated) recordTransitionDraw(progress)
        } else {
            drawCropped(image, fitted, imageAlpha * if (exit != null) visibility else 1f)
        }
    }

    private fun recordTransitionDraw(progress: Float) {
        val closing = exit != null
        if (drawnClosing != closing) {
            drawnClosing = closing
            markViewerFrame(if (closing) "ViewerCloseDraw" else "ViewerOpenDraw")
        }
        val moving = if (closing) progress < 1f else progress > 0f
        if (movedClosing != closing && moving) {
            movedClosing = closing
            markViewerFrame(if (closing) "ViewerCloseMotion" else "ViewerOpenMotion")
        }
    }
}

internal fun markViewerFrame(name: String) {
    Trace.beginSection(name)
    Trace.endSection()
}

internal fun fittedViewerImage(viewport: Rect, width: Int, height: Int): Rect {
    if (width <= 0 || height <= 0 || viewport.width <= 0f || viewport.height <= 0f) return viewport
    val scale = min(viewport.width / width, viewport.height / height)
    val half = Offset(width * scale / 2f, height * scale / 2f)
    return Rect(viewport.center - half, viewport.center + half)
}

internal fun DrawScope.drawCropped(image: ImageBitmap, frame: Rect, alpha: Float = 1f) {
    val width = frame.width.roundToInt()
    val height = frame.height.roundToInt()
    if (width <= 0 || height <= 0 || alpha <= 0f) return
    val scale = max(frame.width / image.width, frame.height / image.height)
    val source = IntSize((frame.width / scale).roundToInt().coerceIn(1, image.width),
        (frame.height / scale).roundToInt().coerceIn(1, image.height))
    drawImage(image, IntOffset((image.width - source.width) / 2, (image.height - source.height) / 2), source,
        dstOffset = IntOffset(frame.left.roundToInt(), frame.top.roundToInt()), dstSize = IntSize(width, height), alpha = alpha)
}
