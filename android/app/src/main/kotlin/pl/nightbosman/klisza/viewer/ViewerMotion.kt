package pl.nightbosman.klisza.viewer

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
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

    val interactive: Boolean get() = !entering && exit == null
    val opacity: Float get() = effects.value.coerceIn(0f, 1f)
    val activeTile: ViewerTile?
        get() = if (exit != null) exit?.tile else opening?.tile?.takeIf { entering }
    fun showsPreview(mediaId: String) = entering && opening?.mediaId == mediaId

    suspend fun animate(animations: Boolean, scheme: MotionScheme) {
        val target = if (exit == null) 1f else 0f
        if (animations) coroutineScope {
            launch { spatial.animateTo(target, scheme.defaultSpatialSpec()) }
            launch { effects.animateTo(target, scheme.fastEffectsSpec()) }
        } else {
            spatial.snapTo(target)
            effects.snapTo(target)
        }
        entering = false
    }

    fun drawImage(scope: DrawScope, mediaId: String, image: ImageBitmap) = with(scope) {
        val fitted = fittedViewerImage(Rect(Offset.Zero, size), image.width, image.height)
        val media = if (exit == null || entering) opening?.mediaId else exit?.mediaId
        val tile = activeTile?.takeIf { mediaId == media }
        if (tile != null) {
            val progress = spatial.value.coerceIn(0f, 1f)
            val frame = lerp(tile.frame.translate(-origin), fitted, progress)
            val clip = lerp(tile.visible.translate(-origin), fitted, progress)
            clipRect(clip.left, clip.top, clip.right, clip.bottom) { drawCropped(image, frame) }
        } else {
            drawCropped(image, fitted, if (exit != null) opacity else 1f)
        }
    }
}

internal fun fittedViewerImage(viewport: Rect, width: Int, height: Int): Rect {
    val scale = min(viewport.width / width, viewport.height / height)
    val half = Offset(width * scale / 2f, height * scale / 2f)
    return Rect(viewport.center - half, viewport.center + half)
}

private fun DrawScope.drawCropped(image: ImageBitmap, frame: Rect, alpha: Float = 1f) {
    val width = frame.width.roundToInt()
    val height = frame.height.roundToInt()
    if (width <= 0 || height <= 0 || alpha <= 0f) return
    val scale = max(frame.width / image.width, frame.height / image.height)
    val source = IntSize((frame.width / scale).roundToInt().coerceIn(1, image.width),
        (frame.height / scale).roundToInt().coerceIn(1, image.height))
    drawImage(image, IntOffset((image.width - source.width) / 2, (image.height - source.height) / 2), source,
        dstOffset = IntOffset(frame.left.roundToInt(), frame.top.roundToInt()), dstSize = IntSize(width, height), alpha = alpha)
}
