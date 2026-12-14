package pl.nightbosman.klisza.core.designsystem

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.FloatDecayAnimationSpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.generateDecayAnimationSpec
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.core.model.KliszaScrollPhysics
import kotlin.math.abs

/** Keeps fling momentum active even when system animator scale is set to zero. */
private object KliszaScrollMotionDurationScale : MotionDurationScale {
    override val scaleFactor: Float = 1f
}

internal class KliszaFloatDecaySpec(private val density: Float) : FloatDecayAnimationSpec {
    override val absVelocityThreshold: Float = KliszaScrollPhysics.stopVelocityPx(density)

    override fun getValueFromNanos(playTimeNanos: Long, initialValue: Float, initialVelocity: Float): Float =
        initialValue + KliszaScrollPhysics.displacementAt(playTimeNanos / 1_000_000_000.0, initialVelocity, density)

    override fun getDurationNanos(initialValue: Float, initialVelocity: Float): Long =
        KliszaScrollPhysics.durationNanos(initialVelocity, density)

    override fun getVelocityFromNanos(playTimeNanos: Long, initialValue: Float, initialVelocity: Float): Float =
        KliszaScrollPhysics.velocityAt(playTimeNanos / 1_000_000_000.0, initialVelocity, density)

    override fun getTargetValue(initialValue: Float, initialVelocity: Float): Float =
        initialValue + KliszaScrollPhysics.distancePx(initialVelocity, density)
}

/** MIUI-calibrated viscous exponential fling behavior shared across Klisza scrollable views. */
class KliszaFlingBehavior(private val density: Float) : FlingBehavior {
    private val decay: DecayAnimationSpec<Float> = KliszaFloatDecaySpec(density).generateDecayAnimationSpec()
    // Stop when movement drops below ~1 px/frame at 60 Hz so invisible sub-pixel tails do not block taps.
    private val settleVelocityPx: Float = SETTLE_VELOCITY_DP_PER_SECOND * density.coerceAtLeast(1f)
    var activeVelocityDpPerSec: Float = 0f
        private set

    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        val conditioned = KliszaScrollPhysics.conditionVelocity(initialVelocity, density)
        if (abs(conditioned) <= settleVelocityPx) return 0f
        val scale = density.coerceAtLeast(1f)
        return withContext(KliszaScrollMotionDurationScale) {
            var velocityLeft = conditioned
            var lastValue = 0f
            val state = AnimationState(initialValue = 0f, initialVelocity = conditioned)
            activeVelocityDpPerSec = conditioned / scale
            try {
                state.animateDecay(decay) {
                    val delta = value - lastValue
                    val consumed = scrollBy(delta)
                    lastValue = value
                    velocityLeft = this.velocity
                    activeVelocityDpPerSec = velocityLeft / scale
                    if (abs(delta - consumed) > 0.5f || abs(velocityLeft) <= settleVelocityPx) {
                        velocityLeft = 0f
                        cancelAnimation()
                    }
                }
            } catch (_: CancellationException) {
                velocityLeft = state.velocity
            } finally {
                activeVelocityDpPerSec = 0f
            }
            velocityLeft
        }
    }

    companion object {
        private const val SETTLE_VELOCITY_DP_PER_SECOND = 18f
    }
}

@Composable
fun rememberKliszaFlingBehavior(): FlingBehavior {
    val density = LocalDensity.current.density
    return remember(density) { KliszaFlingBehavior(density) }
}
