package pl.nightbosman.klisza.viewer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val VIEWER_COPY_HOLD_MS = 1_500L
internal const val VIEWER_PRESS_SCALE = .04f
internal const val VIEWER_FLASH_ALPHA = .6f

/** A tap or the start of a swipe ends before this, so only a deliberate hold moves the photo. */
private const val PRESS_DELAY_MS = 250L
private const val DOUBLE_TAP_WINDOW_MS = 180L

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

/** Unified tap, double-tap zoom, motion-photo hold, and 1.5 s hold-to-copy detector keyed on Unit. */
@Composable
internal fun Modifier.viewerSurfaceGestures(
    interactive: Boolean,
    canZoom: Boolean,
    canPlayMotion: Boolean,
    canCopy: Boolean,
    suppressCopy: Boolean = false,
    animations: Boolean,
    effect: ViewerCopyEffect,
    scope: CoroutineScope,
    onTap: () -> Unit,
    onDoubleTap: (Offset) -> Unit,
    onPlayMotion: () -> Unit,
    onCopy: ((Boolean) -> Unit) -> Unit,
): Modifier {
    val isInteractive by rememberUpdatedState(interactive)
    val zoomable by rememberUpdatedState(canZoom)
    val playable by rememberUpdatedState(canPlayMotion)
    val copyable by rememberUpdatedState(canCopy)
    val copySuppressed by rememberUpdatedState(suppressCopy)
    val animate by rememberUpdatedState(animations)
    val tapCallback by rememberUpdatedState(onTap)
    val doubleTapCallback by rememberUpdatedState(onDoubleTap)
    val playCallback by rememberUpdatedState(onPlayMotion)
    val copyCallback by rememberUpdatedState(onCopy)
    return pointerInput(Unit) {
        val slop = viewConfiguration.touchSlop
        val doubleTapSlop = slop * 3f
        val longPressMs = viewConfiguration.longPressTimeoutMillis
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (!isInteractive || down.isConsumed) return@awaitEachGesture
            val allowMotion = playable
            val allowCopy = copyable && !allowMotion && !copySuppressed
            var pressing: Job? = null
            if (allowCopy) {
                pressing = scope.launch {
                    delay(PRESS_DELAY_MS)
                    if (animate) effect.pressIn()
                }
            }
            var movedOrMulti = false
            var liftedAt = -1L
            val holdLimit = when {
                allowMotion -> longPressMs
                allowCopy -> VIEWER_COPY_HOLD_MS
                else -> longPressMs
            }
            val finishedBeforeHold = withTimeoutOrNull(holdLimit) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || change.isConsumed || event.changes.count { it.pressed } > 1 ||
                        (change.position - down.position).getDistance() > slop) {
                        movedOrMulti = true
                        return@withTimeoutOrNull true
                    }
                    if (!change.pressed) {
                        liftedAt = change.uptimeMillis
                        return@withTimeoutOrNull true
                    }
                }
            } == true
            pressing?.cancel()
            if (!finishedBeforeHold) {
                if (allowMotion) {
                    playCallback()
                    while (currentEvent.changes.any { it.pressed }) awaitPointerEvent(PointerEventPass.Final)
                    return@awaitEachGesture
                }
                if (allowCopy) {
                    copyCallback { copied ->
                        if (animate && copied) scope.launch { effect.flash() }
                    }
                    if (animate) scope.launch { effect.release() }
                    else if (effect.press.value > 0f) scope.launch { effect.press.snapTo(0f) }
                    while (currentEvent.changes.any { it.pressed }) awaitPointerEvent(PointerEventPass.Final)
                    return@awaitEachGesture
                }
                // Non-copyable / non-motion item held past longPressTimeout: wait for release without toggling chrome.
                while (currentEvent.changes.any { it.pressed }) awaitPointerEvent(PointerEventPass.Final)
                return@awaitEachGesture
            }
            if (effect.press.value > 0f) scope.launch {
                if (animate) effect.release() else effect.press.snapTo(0f)
            }
            if (movedOrMulti || liftedAt < 0L) return@awaitEachGesture
            val pressDuration = liftedAt - down.uptimeMillis
            // Abort tap once the copy press-in animation has started or longPressTimeout has elapsed.
            if (pressDuration >= longPressMs || (allowCopy && pressDuration >= PRESS_DELAY_MS)) return@awaitEachGesture
            if (!zoomable || pressDuration >= DOUBLE_TAP_WINDOW_MS) {
                tapCallback()
                return@awaitEachGesture
            }
            val secondDown = withTimeoutOrNull(DOUBLE_TAP_WINDOW_MS) {
                val next = awaitFirstDown(requireUnconsumed = false)
                if (!next.isConsumed && (next.position - down.position).getDistance() <= doubleTapSlop) next else null
            }
            if (secondDown == null) {
                tapCallback()
                return@awaitEachGesture
            }
            val secondUp = withTimeoutOrNull(longPressMs) { waitForUpOrCancellation() }
            if (secondUp != null && !secondUp.isConsumed &&
                (secondUp.position - secondDown.position).getDistance() <= slop) {
                doubleTapCallback(secondUp.position)
            }
        }
    }
}
