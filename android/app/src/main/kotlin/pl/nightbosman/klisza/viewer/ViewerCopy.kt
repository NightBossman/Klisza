package pl.nightbosman.klisza.viewer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val VIEWER_COPY_HOLD_MS = 1_500L
internal const val VIEWER_PRESS_SCALE = .04f
internal const val VIEWER_FLASH_ALPHA = .6f

/** A tap or the start of a swipe ends before this, so only a deliberate hold moves the photo. */
private const val PRESS_DELAY_MS = 250L

/** Press-in while the finger rests on the photo, and the flash when it is copied. */
@Stable
internal class ViewerCopyEffect {
    val press = Animatable(0f)
    val flash = Animatable(0f)

    suspend fun pressIn() = press.animateTo(1f,
        tween((VIEWER_COPY_HOLD_MS - PRESS_DELAY_MS).toInt(), easing = LinearOutSlowInEasing))

    suspend fun release() = press.animateTo(0f, spring(dampingRatio = .72f, stiffness = Spring.StiffnessMedium))

    suspend fun flash() {
        flash.animateTo(1f, tween(90, easing = LinearOutSlowInEasing))
        flash.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
    }
}

/** One finger held still for 1.5 s copies; a move past touch slop, a second finger or lifting early cancels. */
internal fun Modifier.holdToCopy(effect: ViewerCopyEffect, animations: Boolean, scope: CoroutineScope,
    onCopy: () -> Unit): Modifier = pointerInput(effect, animations) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val pressing = scope.launch {
            delay(PRESS_DELAY_MS)
            if (animations) effect.pressIn()
        }
        val cancelled = withTimeoutOrNull(VIEWER_COPY_HOLD_MS) {
            var stopped = false
            while (!stopped) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.firstOrNull { it.id == down.id }
                stopped = change == null || !change.pressed || event.changes.count { it.pressed } > 1 ||
                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop
            }
            true
        } == true
        pressing.cancel()
        if (cancelled) {
            if (animations && effect.press.value > 0f) scope.launch { effect.release() }
            return@awaitEachGesture
        }
        onCopy()
        if (animations) {
            scope.launch { effect.release() }
            scope.launch { effect.flash() }
        }
        while (currentEvent.changes.any { it.pressed }) awaitPointerEvent(PointerEventPass.Final)
    }
}
