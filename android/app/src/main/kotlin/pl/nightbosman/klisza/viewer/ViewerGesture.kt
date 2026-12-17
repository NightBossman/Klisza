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
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min

@Composable
internal fun Modifier.viewerGesture(enabled: Boolean, zoom: ViewerZoom?, onDrag: (Float, Float) -> Unit,
    onRelease: (Boolean) -> Unit, onSwipeUp: () -> Unit = {}, onFling: (Velocity) -> Unit = {}): Modifier {
    val isEnabled by rememberUpdatedState(enabled)
    val currentZoom by rememberUpdatedState(zoom)
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    val swipeUp by rememberUpdatedState(onSwipeUp)
    val fling by rememberUpdatedState(onFling)
    return pointerInput(Unit) {
        val slop = viewConfiguration.touchSlop
        val maxDistance = 120.dp.toPx()
        val detailsThreshold = 48.dp.toPx()
        val minFlickPx = 24.dp.toPx()
        val minFlickVelocityPx = 1_100.dp.toPx()
        val velocityTracker = VelocityTracker()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!isEnabled) return@awaitEachGesture
            velocityTracker.resetTracking()
            velocityTracker.addPosition(down.uptimeMillis, down.position)
            val threshold = min(size.height * .20f, maxDistance)
            var distance = Offset.Zero
            var dragging = false
            var swipingUp = false
            var transforming = false
            var hadMultiTouch = false
            var singlePanAfterPinch = 0f
            var horizontalSwipe = false
            var dismiss = false
            var trackedId = down.id
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val changes = event.changes
                    val pressedCount = changes.count { it.pressed }
                    if (pressedCount == 0) {
                        val released = changes.firstOrNull { it.id == trackedId } ?: changes.firstOrNull { it.id == down.id }
                        if (released != null) {
                            distance += released.positionChange()
                            velocityTracker.addPosition(released.uptimeMillis, released.position)
                        }
                        val velocity = velocityTracker.calculateVelocity()
                        if (dragging) {
                            val dragY = distance.y - slop
                            dismiss = dragY >= threshold || (dragY >= minFlickPx && velocity.y >= minFlickVelocityPx)
                        } else if (swipingUp) {
                            val upY = -distance.y - slop
                            if (upY >= detailsThreshold || (upY >= minFlickPx && -velocity.y >= minFlickVelocityPx)) {
                                swipeUp()
                            }
                        } else if (transforming && currentZoom?.zoomed == true &&
                            (!hadMultiTouch || singlePanAfterPinch >= slop)) {
                            fling(velocity)
                        }
                        break
                    }
                    if (!isEnabled) break
                    val activeZoom = currentZoom
                    val multiple = pressedCount > 1
                    if (multiple && activeZoom?.ready != true) break
                    if (activeZoom != null && (multiple || transforming)) {
                        if (dragging) {
                            release(false)
                            dragging = false
                        }
                        swipingUp = false
                        transforming = true
                        if (multiple) {
                            hadMultiTouch = true
                            singlePanAfterPinch = 0f
                            velocityTracker.resetTracking()
                        } else {
                            val active = changes.first { it.pressed }
                            if (active.id != trackedId) {
                                trackedId = active.id
                                velocityTracker.resetTracking()
                            }
                            velocityTracker.addPosition(active.uptimeMillis, active.position)
                            if (hadMultiTouch) singlePanAfterPinch += active.positionChange().getDistance()
                        }
                        val centroid = event.calculateCentroid(useCurrent = false)
                        if (centroid.isSpecified) activeZoom.move(centroid, event.calculateZoom(), event.calculatePan())
                        changes.forEach { it.consume() }
                        continue
                    }
                    if (changes.any { it.isConsumed }) break
                    val change = changes.firstOrNull { it.id == down.id } ?: break
                    distance += change.positionChange()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    if (dragging || swipingUp) change.consume()
                    if (!dragging && !swipingUp) {
                        if (activeZoom?.zoomed == true) {
                            if (distance.getDistance() < slop * 0.5f) continue
                            activeZoom.move(change.previousPosition, 1f, distance)
                            change.consume()
                            transforming = true
                            continue
                        }
                        if (horizontalSwipe) continue
                        if (abs(distance.x) >= abs(distance.y)) {
                            if (abs(distance.x) >= slop) horizontalSwipe = true
                            continue
                        }
                        if (distance.y <= -slop) {
                            swipingUp = true
                            change.consume()
                            continue
                        }
                        if (distance.y < slop) continue
                        dragging = true
                        change.consume()
                    }
                    if (dragging) {
                        val fx = (distance.x / size.width.coerceAtLeast(1)).coerceIn(-1f, 1f)
                        val fy = ((distance.y - slop) / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        drag(fx, fy)
                    }
                }
            } finally {
                if (dragging) release(dismiss)
            }
        }
    }
}
