package pl.nightbosman.klisza.core.designsystem

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

enum class KliszaHaptic { SELECTION_START, SELECTION_TICK, GRID_DENSITY, FAVORITE_ON, FAVORITE_OFF, FILMSTRIP_SECOND, CONFIRM, REJECT }

class KliszaHaptics(private val richFeedback: Boolean = true, private val perform: (HapticFeedbackType) -> Unit) {
    fun play(event: KliszaHaptic) = perform(when (event) {
        KliszaHaptic.SELECTION_START -> HapticFeedbackType.LongPress
        KliszaHaptic.SELECTION_TICK, KliszaHaptic.FILMSTRIP_SECOND ->
            if (richFeedback) HapticFeedbackType.SegmentFrequentTick else HapticFeedbackType.TextHandleMove
        KliszaHaptic.GRID_DENSITY -> if (richFeedback) HapticFeedbackType.GestureThresholdActivate else HapticFeedbackType.LongPress
        KliszaHaptic.FAVORITE_ON -> if (richFeedback) HapticFeedbackType.ToggleOn else HapticFeedbackType.ContextClick
        KliszaHaptic.FAVORITE_OFF -> if (richFeedback) HapticFeedbackType.ToggleOff else HapticFeedbackType.TextHandleMove
        KliszaHaptic.CONFIRM -> HapticFeedbackType.Confirm
        KliszaHaptic.REJECT -> HapticFeedbackType.Reject
    })
}

@Composable
fun rememberKliszaHaptics(): KliszaHaptics {
    val feedback = LocalHapticFeedback.current
    val richFeedback = Build.VERSION.SDK_INT >= 34
    return remember(feedback, richFeedback) { KliszaHaptics(richFeedback, feedback::performHapticFeedback) }
}
