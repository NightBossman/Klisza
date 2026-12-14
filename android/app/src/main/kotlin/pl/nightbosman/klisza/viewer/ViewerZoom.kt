package pl.nightbosman.klisza.viewer

import android.content.ContentResolver
import android.graphics.RectF
import android.net.Uri
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.media.ViewerRegion
import pl.nightbosman.klisza.core.media.ViewerRegions

internal data class ViewerTransform(val scale: Float = 1f, val offset: Offset = Offset.Zero) {
    fun around(fitted: Rect, viewport: Rect, focus: Offset, nextScale: Float, pan: Offset): ViewerTransform {
        if (nextScale == 1f) return ViewerTransform()
        val relative = focus - fitted.center
        val target = relative + (offset - relative) * (nextScale / scale) + pan
        val xLimit = ((fitted.width * nextScale - viewport.width) / 2f).coerceAtLeast(0f)
        val yLimit = ((fitted.height * nextScale - viewport.height) / 2f).coerceAtLeast(0f)
        return ViewerTransform(nextScale, Offset(target.x.coerceIn(-xLimit, xLimit), target.y.coerceIn(-yLimit, yLimit)))
    }

    fun frame(fitted: Rect): Rect {
        val center = fitted.center + offset
        val half = Offset(fitted.width, fitted.height) * (scale / 2f)
        return Rect(center - half, center + half)
    }
}

internal class ViewerZoom(private val viewport: Rect) {
    private var fitted by mutableStateOf<Rect?>(null)
    private var transform by mutableStateOf(ViewerTransform())
    private var animation: Job? = null
    // derivedStateOf isolates boolean readers from 120 Hz scale/offset mutations during pinch and pan.
    private val readyState = derivedStateOf { fitted != null }
    private val zoomedState = derivedStateOf { transform.scale > 1f }
    val ready: Boolean get() = readyState.value
    val zoomed: Boolean get() = zoomedState.value
    val scale get() = transform.scale
    val offset get() = transform.offset
    val center get() = viewport.center
    val frame get() = fitted?.takeIf { transform.scale > 1f }?.let(transform::frame)

    fun setImageSize(width: Int, height: Int) {
        val next = fittedViewerImage(viewport, width, height)
        if (fitted != next) fitted = next
    }

    fun move(focus: Offset, factor: Float, pan: Offset) {
        val image = fitted ?: return
        animation?.cancel()
        transform = transform.around(image, viewport, focus, (transform.scale * factor).coerceIn(1f, 8f), pan)
    }

    fun toggle(scope: CoroutineScope, focus: Offset, spec: AnimationSpec<Float>?) {
        val image = fitted ?: return
        animation?.cancel()
        val start = transform
        val target = if (zoomed) 1f else 2.5f
        if (spec == null) transform = start.around(image, viewport, focus, target, Offset.Zero)
        else animation = scope.launch {
            val effective = if (target == 1f) spring(dampingRatio = 1.0f, stiffness = 1450f, visibilityThreshold = 0.002f)
                else spring(dampingRatio = 0.94f, stiffness = 1350f, visibilityThreshold = 0.002f)
            animate(start.scale, target, animationSpec = effective) { scale, _ ->
                transform = start.around(image, viewport, focus, scale.coerceIn(1f, 8f), Offset.Zero)
            }
            transform = start.around(image, viewport, focus, target, Offset.Zero)
        }
    }

    fun visibleRegion(frame: Rect): RectF {
        val visible = frame.intersect(viewport)
        return RectF((visible.left - frame.left) / frame.width, (visible.top - frame.top) / frame.height,
            (visible.right - frame.left) / frame.width, (visible.bottom - frame.top) / frame.height)
    }
}

private val regionDecoders = Dispatchers.IO.limitedParallelism(1)

internal class CachedViewerRegion(val region: ViewerRegion, val image: ImageBitmap)

@Composable
internal fun viewerRegionState(resolver: ContentResolver, uri: Uri, zoom: ViewerZoom): State<CachedViewerRegion?> =
    produceState<CachedViewerRegion?>(null, uri, zoom) {
        var previous: CachedViewerRegion? = null
        try {
            withContext(regionDecoders) {
                var decoder: ViewerRegions? = null
                try {
                    snapshotFlow { zoom.frame }.collectLatest { frame ->
                        if (frame == null) {
                            previous = null
                            withContext(Dispatchers.Main.immediate) { value = null }
                            decoder?.close()
                            decoder = null
                            return@collectLatest
                        }
                        // Debounce even the first pinch frame so a 1.03x nudge does not decode a throwaway tile.
                        delay(50)
                        val regions = decoder ?: ViewerRegions.open(resolver, uri)?.also { decoder = it }
                        val decoded = regions?.decode(zoom.visibleRegion(frame), frame.width, previous?.region)
                        val next = when {
                            decoded == null -> null
                            decoded === previous?.region -> previous
                            else -> CachedViewerRegion(decoded, decoded.bitmap.asImageBitmap())
                        }
                        previous = next
                        withContext(Dispatchers.Main.immediate) { value = next }
                    }
                } finally {
                    decoder?.close()
                }
            }
        } catch (_: IOException) { }
        catch (_: SecurityException) { }
        catch (_: IllegalArgumentException) { }
    }

internal fun DrawScope.drawViewerRegion(cached: CachedViewerRegion, frame: Rect) {
    val bounds = cached.region.bounds
    drawCropped(cached.image, Rect(
        frame.left + bounds.left * frame.width, frame.top + bounds.top * frame.height,
        frame.left + bounds.right * frame.width, frame.top + bounds.bottom * frame.height))
}
