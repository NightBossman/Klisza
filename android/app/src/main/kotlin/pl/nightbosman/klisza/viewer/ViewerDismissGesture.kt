package pl.nightbosman.klisza.viewer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min

@Composable
internal fun Modifier.viewerGesture(enabled: Boolean, zoom: ViewerZoom?, onDrag: (Float) -> Unit,
    onRelease: (Boolean) -> Unit): Modifier {
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    if (!enabled) return this
    return pointerInput(zoom) {
        val slop = viewConfiguration.touchSlop
        val maxDistance = 120.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val threshold = min(size.height * .20f, maxDistance)
            var distance = Offset.Zero
            var dragging = false
            var transforming = false
            var dismiss = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val changes = event.changes
                    if (changes.any { it.isConsumed }) break
                    val multiple = changes.count { it.pressed } > 1
                    if (multiple && zoom?.ready != true) break
                    if (zoom != null && (multiple || transforming)) {
                        if (dragging) {
                            drag(0f)
                            dragging = false
                        }
                        transforming = true
                        val centroid = event.calculateCentroid(useCurrent = false)
                        if (centroid.isSpecified) zoom.move(centroid, event.calculateZoom(), event.calculatePan())
                        changes.forEach { it.consume() }
                        if (changes.none { it.pressed }) break
                        continue
                    }
                    val change = changes.firstOrNull { it.id == down.id } ?: break
                    distance += change.positionChange()
                    if (dragging) change.consume()
                    if (!change.pressed) {
                        dismiss = dragging && distance.y - slop >= threshold
                        break
                    }
                    if (!dragging) {
                        if (zoom?.zoomed == true) {
                            if (distance.getDistance() < slop) continue
                            zoom.move(change.previousPosition, 1f, change.positionChange())
                            change.consume()
                            transforming = true
                            continue
                        }
                        if (abs(distance.x) >= abs(distance.y)) {
                            if (abs(distance.x) >= slop) break
                            continue
                        }
                        if (distance.y <= -slop) break
                        if (distance.y < slop) continue
                        dragging = true
                        change.consume()
                    }
                    drag(((distance.y - slop) / size.height.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            } finally {
                if (dragging) release(dismiss)
            }
        }
    }
}
