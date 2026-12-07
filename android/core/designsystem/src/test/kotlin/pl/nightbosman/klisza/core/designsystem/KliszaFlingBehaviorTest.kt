package pl.nightbosman.klisza.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.nightbosman.klisza.core.model.KliszaScrollPhysics

class KliszaFlingBehaviorTest {
    @Test fun floatDecaySpecDelegatesExactValuesDurationsAndTargets() {
        val density = 3f
        val spec = KliszaFloatDecaySpec(density)
        val initial = 120f
        val velocity = 4_500f
        val duration = spec.getDurationNanos(initial, velocity)
        val target = spec.getTargetValue(initial, velocity)
        assertEquals(KliszaScrollPhysics.stopVelocityPx(density), spec.absVelocityThreshold, 0f)
        assertEquals(KliszaScrollPhysics.durationNanos(velocity, density), duration)
        assertEquals(initial + KliszaScrollPhysics.distancePx(velocity, density), target, 1e-3f)
        assertEquals(initial, spec.getValueFromNanos(0L, initial, velocity), 0f)
        assertEquals(velocity, spec.getVelocityFromNanos(0L, initial, velocity), 0f)
        assertEquals(target, spec.getValueFromNanos(duration, initial, velocity), 1e-2f)
        assertEquals(0f, spec.getVelocityFromNanos(duration, initial, velocity), 0f)
        val mid = spec.getValueFromNanos(duration / 2L, initial, velocity)
        assertTrue(mid > initial && mid < target)
    }
}
