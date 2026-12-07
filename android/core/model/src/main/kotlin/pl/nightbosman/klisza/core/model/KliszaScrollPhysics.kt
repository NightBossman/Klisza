package pl.nightbosman.klisza.core.model

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sign
import kotlin.math.tanh

/** Viscous exponential fling model calibrated against stock MIUI Gallery on the reference phone. */
object KliszaScrollPhysics {
    const val DECAY_RATE_PER_SECOND: Float = 2.05f
    const val VELOCITY_GAIN: Float = 0.90f
    const val SOFT_VELOCITY_CAP_DP_PER_SECOND: Float = 7_000f
    const val STOP_VELOCITY_DP_PER_SECOND: Float = 5.5f
    const val MIN_FLING_VELOCITY_DP_PER_SECOND: Float = 18f

    fun stopVelocityPx(density: Float): Float = STOP_VELOCITY_DP_PER_SECOND * density.coerceAtLeast(1f)

    fun minFlingVelocityPx(density: Float): Float = MIN_FLING_VELOCITY_DP_PER_SECOND * density.coerceAtLeast(1f)

    /** Compensates Compose Impulse velocity overshoot and smoothly compresses extreme flick spikes. */
    fun conditionVelocity(initialVelocityPx: Float, density: Float): Float {
        if (!initialVelocityPx.isFinite()) return 0f
        val scale = density.coerceAtLeast(1f)
        val speed = abs(initialVelocityPx)
        if (speed < minFlingVelocityPx(scale)) return 0f
        val cap = SOFT_VELOCITY_CAP_DP_PER_SECOND * scale
        val scaled = speed * VELOCITY_GAIN
        val effective = (cap * tanh((scaled / cap).toDouble())).toFloat()
        return if (effective <= stopVelocityPx(scale)) 0f else sign(initialVelocityPx) * effective
    }

    fun durationSeconds(initialVelocityPx: Float, density: Float): Double {
        val speed = abs(initialVelocityPx)
        val stop = stopVelocityPx(density)
        if (!initialVelocityPx.isFinite() || speed <= stop) return 0.0
        return ln((speed / stop).toDouble()) / DECAY_RATE_PER_SECOND
    }

    fun durationNanos(initialVelocityPx: Float, density: Float): Long =
        ceil(durationSeconds(initialVelocityPx, density) * 1_000_000_000.0).toLong().coerceAtLeast(0L)

    fun distancePx(initialVelocityPx: Float, density: Float): Float {
        val speed = abs(initialVelocityPx)
        val stop = stopVelocityPx(density)
        if (!initialVelocityPx.isFinite() || speed <= stop) return 0f
        return sign(initialVelocityPx) * ((speed - stop) / DECAY_RATE_PER_SECOND)
    }

    fun displacementAt(elapsedSeconds: Double, initialVelocityPx: Float, density: Float): Float {
        val duration = durationSeconds(initialVelocityPx, density)
        if (duration <= 0.0 || elapsedSeconds <= 0.0) return 0f
        if (elapsedSeconds >= duration) return distancePx(initialVelocityPx, density)
        return (initialVelocityPx / DECAY_RATE_PER_SECOND * (1.0 - exp(-DECAY_RATE_PER_SECOND * elapsedSeconds))).toFloat()
    }

    fun velocityAt(elapsedSeconds: Double, initialVelocityPx: Float, density: Float): Float {
        val duration = durationSeconds(initialVelocityPx, density)
        if (duration <= 0.0) return 0f
        if (elapsedSeconds <= 0.0) return initialVelocityPx
        if (elapsedSeconds >= duration) return 0f
        return (initialVelocityPx * exp(-DECAY_RATE_PER_SECOND * elapsedSeconds)).toFloat()
    }
}
