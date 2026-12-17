package pl.nightbosman.klisza.viewer

import android.content.ContentResolver
import android.graphics.RectF
import android.net.Uri
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.util.lerp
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

internal fun doubleTapZoomScale(fitted: Rect, viewport: Rect, zoomed: Boolean): Float {
    if (zoomed) return 1f
    if (fitted.width <= 0f || fitted.height <= 0f || viewport.width <= 0f || viewport.height <= 0f) return 2.5f
    val fillScale = maxOf(viewport.width / fitted.width, viewport.height / fitted.height)
    return maxOf(2.5f, fillScale).coerceIn(2.5f, 8f)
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
        if (width <= 0 || height <= 0 || viewport.width <= 0f || viewport.height <= 0f) return
        val next = fittedViewerImage(viewport, width, height)
        if (fitted != next) fitted = next
    }

    fun move(focus: Offset, factor: Float, pan: Offset) {
        val image = fitted ?: return
        animation?.cancel()
        transform = transform.around(image, viewport, focus, (transform.scale * factor).coerceIn(1f, 8f), pan)
    }

    fun fling(scope: CoroutineScope, velocity: Velocity) {
        val image = fitted ?: return
        if (!zoomed || velocity.x * velocity.x + velocity.y * velocity.y < 100f) return
        animation?.cancel()
        val decay = exponentialDecay<Offset>(frictionMultiplier = 2.2f)
        var previous = Offset.Zero
        animation = scope.launch {
            AnimationState(Offset.VectorConverter, Offset.Zero, Offset(velocity.x, velocity.y)).animateDecay(decay) {
                val delta = value - previous
                previous = value
                val before = transform
                val after = before.around(image, viewport, viewport.center, before.scale, delta)
                transform = after
                if (after.offset == before.offset && delta.getDistanceSquared() > 0.25f) cancelAnimation()
            }
        }
    }

    fun toggle(scope: CoroutineScope, focus: Offset, spec: AnimationSpec<Float>?) {
        val image = fitted ?: return
        animation?.cancel()
        val start = transform
        val target = doubleTapZoomScale(image, viewport, zoomed)
        if (spec == null) transform = start.around(image, viewport, focus, target, Offset.Zero)
        else if (target == 1f) {
            // Interpolate scale and offset together so zooming out from a corner does not kink on one axis.
            animation = scope.launch {
                val effective = spring(dampingRatio = 1.0f, stiffness = 1450f, visibilityThreshold = 0.002f)
                animate(0f, 1f, animationSpec = effective) { t, _ ->
                    val clamped = t.coerceIn(0f, 1f)
                    transform = ViewerTransform(lerp(start.scale, 1f, clamped).coerceIn(1f, 8f),
                        lerp(start.offset, Offset.Zero, clamped))
                }
                transform = ViewerTransform()
            }
        } else animation = scope.launch {
            val effective = spring(dampingRatio = 0.94f, stiffness = 1350f, visibilityThreshold = 0.002f)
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
internal fun viewerRegionState(resolver: ContentResolver, uri: Uri, zoom: ViewerZoom,
    baseWidth: Int = 0, baseHeight: Int = 0): State<CachedViewerRegion?> {
    val currentBase by rememberUpdatedState(baseWidth to baseHeight)
    return produceState<CachedViewerRegion?>(null, uri, zoom) {
        var previous: CachedViewerRegion? = null
        var decoder: ViewerRegions? = null
        var openFailed = false
        try {
            // Collect snapshotFlow on main so high-refresh pans do not wake the region I/O thread per frame.
            snapshotFlow { zoom.frame }.collectLatest { frame ->
                if (frame == null) {
                    previous = null
                    value = null
                    return@collectLatest
                }
                if (openFailed) return@collectLatest
                // Debounce even the first pinch frame so a 1.03x nudge does not decode a throwaway tile.
                delay(50)
                val visible = zoom.visibleRegion(frame)
                val (bw, bh) = currentBase
                val next = withContext(regionDecoders) {
                    val regions = decoder ?: ViewerRegions.open(resolver, uri)?.also { decoder = it }
                        ?: run { openFailed = true; return@withContext null }
                    if (bw > 0 && bh > 0 && regions.fitsWithin(bw, bh)) return@withContext null
                    val decoded = regions.decode(visible, frame.width, previous?.region)
                    when {
                        decoded == null -> null
                        decoded === previous?.region -> previous
                        else -> CachedViewerRegion(decoded, decoded.bitmap.asImageBitmap())
                    }
                }
                previous = next
                value = next
            }
        } catch (_: IOException) { }
        catch (_: SecurityException) { }
        catch (_: IllegalArgumentException) { }
        finally {
            val active = decoder
            decoder = null
            if (active != null) withContext(regionDecoders + kotlinx.coroutines.NonCancellable) { active.close() }
        }
    }
}

internal fun DrawScope.drawViewerRegion(cached: CachedViewerRegion, frame: Rect) {
    val bounds = cached.region.bounds
    drawCropped(cached.image, Rect(
        frame.left + bounds.left * frame.width, frame.top + bounds.top * frame.height,
        frame.left + bounds.right * frame.width, frame.top + bounds.bottom * frame.height))
}
