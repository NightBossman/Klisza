package pl.nightbosman.klisza.photos

import androidx.compose.foundation.gestures.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*

internal suspend fun PointerInputScope.detectGridPinch(onPinching: (Boolean) -> Unit,
    onScale: (Float, Offset) -> Boolean) {
    try {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var claimed = false
            var changed = false
            var scale = 1f
            var count = 0
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.count { it.pressed }
                if (pressed >= 2) {
                    if (!claimed) { claimed = true; onPinching(true) }
                    if (pressed == count && !changed) {
                        scale *= event.calculateZoom()
                        changed = onScale(scale, event.calculateCentroid())
                    } else if (pressed != count) scale = 1f
                }
                if (claimed) event.changes.forEach { it.consume() }
                count = pressed
            } while (event.changes.any { it.pressed })
            onPinching(false)
        }
    } finally { onPinching(false) }
}
