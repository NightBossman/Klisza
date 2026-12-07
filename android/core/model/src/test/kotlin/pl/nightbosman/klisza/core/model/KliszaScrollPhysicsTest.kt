package pl.nightbosman.klisza.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class KliszaScrollPhysicsTest {
    private val pocoDensity = 3f

    @Test fun velocityConditioningIsMonotonicSymmetricAndSoftCapped() {
        assertEquals(0f, KliszaScrollPhysics.conditionVelocity(0f, pocoDensity), 0f)
        assertEquals(0f, KliszaScrollPhysics.conditionVelocity(Float.NaN, pocoDensity), 0f)
        assertEquals(0f, KliszaScrollPhysics.conditionVelocity(Float.POSITIVE_INFINITY, pocoDensity), 0f)
        assertEquals(0f, KliszaScrollPhysics.conditionVelocity(30f, pocoDensity), 0f)
        val speeds = listOf(500f, 1000f, 2000f, 4000f, 6250f, 10_000f, 16_000f, 24_000f, 50_000f)
        val conditioned = speeds.map { KliszaScrollPhysics.conditionVelocity(it, pocoDensity) }
        conditioned.zipWithNext().forEach { (a, b) -> assertTrue("$a < $b", a < b) }
        val cap = KliszaScrollPhysics.SOFT_VELOCITY_CAP_DP_PER_SECOND * pocoDensity
        assertTrue(conditioned.last() <= cap)
        for (speed in speeds) {
            assertEquals(
                -KliszaScrollPhysics.conditionVelocity(speed, pocoDensity),
                KliszaScrollPhysics.conditionVelocity(-speed, pocoDensity),
                1e-4f,
            )
        }
    }

    @Test fun exponentialDecayMatchesExactDerivativeAndBoundaryConditions() {
        val v0 = KliszaScrollPhysics.conditionVelocity(6_000f, pocoDensity)
        val duration = KliszaScrollPhysics.durationSeconds(v0, pocoDensity)
        val distance = KliszaScrollPhysics.distancePx(v0, pocoDensity)
        assertTrue(duration in 2.2..3.2)
        assertEquals(0f, KliszaScrollPhysics.displacementAt(0.0, v0, pocoDensity), 0f)
        assertEquals(v0, KliszaScrollPhysics.velocityAt(0.0, v0, pocoDensity), 0f)
        assertEquals(distance, KliszaScrollPhysics.displacementAt(duration, v0, pocoDensity), 1e-2f)
        assertEquals(distance, KliszaScrollPhysics.displacementAt(duration + 1.0, v0, pocoDensity), 1e-2f)
        assertEquals(0f, KliszaScrollPhysics.velocityAt(duration, v0, pocoDensity), 0f)
        val eps = 1e-4
        for (fraction in listOf(0.1, 0.35, 0.65, 0.9)) {
            val t = duration * fraction
            val numericV = (KliszaScrollPhysics.displacementAt(t + eps, v0, pocoDensity) -
                KliszaScrollPhysics.displacementAt(t - eps, v0, pocoDensity)) / (2.0 * eps)
            val analyticV = KliszaScrollPhysics.velocityAt(t, v0, pocoDensity).toDouble()
            assertEquals(analyticV, numericV, analyticV * 0.01)
        }
    }

    @Test fun negativeDirectionMirrorsPositiveDirectionExactly() {
        val posV = KliszaScrollPhysics.conditionVelocity(8_000f, pocoDensity)
        val negV = KliszaScrollPhysics.conditionVelocity(-8_000f, pocoDensity)
        assertEquals(KliszaScrollPhysics.durationNanos(posV, pocoDensity), KliszaScrollPhysics.durationNanos(negV, pocoDensity))
        assertEquals(-KliszaScrollPhysics.distancePx(posV, pocoDensity), KliszaScrollPhysics.distancePx(negV, pocoDensity), 1e-3f)
        assertEquals(
            -KliszaScrollPhysics.displacementAt(0.5, posV, pocoDensity),
            KliszaScrollPhysics.displacementAt(0.5, negV, pocoDensity),
            1e-3f,
        )
        assertEquals(
            -KliszaScrollPhysics.velocityAt(0.5, posV, pocoDensity),
            KliszaScrollPhysics.velocityAt(0.5, negV, pocoDensity),
            1e-3f,
        )
    }

    @Test fun calibrationTracksMiuiGalleryDistancesAndSmoothIdleGlide() {
        val gentle = KliszaScrollPhysics.conditionVelocity(2_000f, pocoDensity)
        assertTrue(KliszaScrollPhysics.distancePx(gentle, pocoDensity) in 750f..1000f)
        assertTrue(KliszaScrollPhysics.durationSeconds(gentle, pocoDensity) in 2.0..2.5)

        val thumb = KliszaScrollPhysics.conditionVelocity(6_250f, pocoDensity)
        assertTrue(KliszaScrollPhysics.distancePx(thumb, pocoDensity) in 2_400f..3_100f)
        assertTrue(KliszaScrollPhysics.durationSeconds(thumb, pocoDensity) in 2.5..3.1)

        val maxFlick = KliszaScrollPhysics.conditionVelocity(24_000f, pocoDensity)
        assertTrue(abs(KliszaScrollPhysics.distancePx(maxFlick, pocoDensity)) < 9_500f)
    }

    @Test fun densityScalingKeepsPhysicalDpDistanceConsistentAcrossScreens() {
        val vDp = 2_000f
        val d2 = KliszaScrollPhysics.distancePx(KliszaScrollPhysics.conditionVelocity(vDp * 2f, 2f), 2f) / 2f
        val d3 = KliszaScrollPhysics.distancePx(KliszaScrollPhysics.conditionVelocity(vDp * 3f, 3f), 3f) / 3f
        assertEquals(d2, d3, 0.5f)
    }
}
