package pl.nightbosman.klisza.viewer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min

@Composable
internal fun Modifier.viewerDismissGesture(enabled: Boolean, onDrag: (Float) -> Unit,
    onRelease: (Boolean) -> Unit): Modifier {
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    if (!enabled) return this
    return pointerInput(Unit) {
        val slop = viewConfiguration.touchSlop
        val maxDistance = 120.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val threshold = min(size.height * .20f, maxDistance)
            var distance = Offset.Zero
            var dragging = false
            var dismiss = false
            try {
                while (true) {
                    val changes = awaitPointerEvent(PointerEventPass.Initial).changes
                    if (changes.any { it.id != down.id && it.pressed }) break
                    val change = changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    distance += change.positionChange()
                    if (dragging) change.consume()
                    if (!change.pressed) {
                        dismiss = dragging && distance.y - slop >= threshold
                        break
                    }
                    if (!dragging) {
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
