package pl.nightbosman.klisza.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

enum class KliszaHaptic { SELECTION_START, SELECTION_TICK, GRID_DENSITY, FAVORITE_ON, FAVORITE_OFF, FILMSTRIP_SECOND, CONFIRM, REJECT }

class KliszaHaptics(private val perform: (HapticFeedbackType) -> Unit) {
    fun play(event: KliszaHaptic) = perform(when (event) {
        KliszaHaptic.SELECTION_START -> HapticFeedbackType.LongPress
        KliszaHaptic.SELECTION_TICK, KliszaHaptic.FILMSTRIP_SECOND -> HapticFeedbackType.SegmentFrequentTick
        KliszaHaptic.GRID_DENSITY -> HapticFeedbackType.GestureThresholdActivate
        KliszaHaptic.FAVORITE_ON -> HapticFeedbackType.ToggleOn
        KliszaHaptic.FAVORITE_OFF -> HapticFeedbackType.ToggleOff
        KliszaHaptic.CONFIRM -> HapticFeedbackType.Confirm
        KliszaHaptic.REJECT -> HapticFeedbackType.Reject
    })
}

@Composable
fun rememberKliszaHaptics(): KliszaHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { KliszaHaptics(feedback::performHapticFeedback) }
}
