package pl.nightbosman.klisza.core.designsystem

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import org.junit.Assert.assertTrue
import org.junit.Test

class KliszaMotionTest {
    private fun durationMs(spec: FiniteAnimationSpec<Float>, target: Float = 1f): Long {
        val vectorized = spec.vectorize(Float.VectorConverter)
        val nanos = vectorized.getDurationNanos(AnimationVector1D(0f), AnimationVector1D(target), AnimationVector1D(0f))
        return nanos / 1_000_000L
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Test fun motionSchemeSpringsAreFasterAndBetterDampedThanSlowExpressiveDefaults() {
        val defaultSpatial = KliszaMotionScheme.defaultSpatialSpec<Float>() as SpringSpec<Float>
        val fastSpatial = KliszaMotionScheme.fastSpatialSpec<Float>() as SpringSpec<Float>
        val defaultEffects = KliszaMotionScheme.defaultEffectsSpec<Float>() as SpringSpec<Float>
        val fastEffects = KliszaMotionScheme.fastEffectsSpec<Float>() as SpringSpec<Float>

        assertTrue(defaultSpatial.stiffness >= 1000f)
        assertTrue(defaultSpatial.dampingRatio >= 0.9f)
        assertTrue(fastSpatial.stiffness >= 2000f)
        assertTrue(fastSpatial.dampingRatio >= 0.85f)
        assertTrue(defaultEffects.dampingRatio == 1.0f)
        assertTrue(fastEffects.dampingRatio == 1.0f)

        assertTrue("defaultSpatial=${durationMs(defaultSpatial)}", durationMs(defaultSpatial) in 120L..250L)
        assertTrue("fastSpatial=${durationMs(fastSpatial)}", durationMs(fastSpatial) in 80L..175L)
        assertTrue("defaultEffects=${durationMs(defaultEffects)}", durationMs(defaultEffects) in 90L..190L)
        assertTrue("fastEffects=${durationMs(fastEffects)}", durationMs(fastEffects) in 65L..150L)
    }

    @Test fun transitionSpecsSettleSmoothlyWithinSnappyBoundsWithoutHardCutting() {
        assertTrue(durationMs(KliszaMotion.viewerOpenSpatial()) in 130L..240L)
        assertTrue(durationMs(KliszaMotion.viewerCloseSpatial()) in 110L..220L)
        assertTrue(durationMs(KliszaMotion.viewerEffects()) in 70L..150L)
        assertTrue(durationMs(KliszaMotion.pagerSpec(), target = 1080f) in 150L..270L)
        assertTrue(durationMs(KliszaMotion.tabIndicatorSpec()) in 130L..240L)
        assertTrue(durationMs(KliszaMotion.screenEnterSpatial()) in 130L..240L)
        assertTrue(durationMs(KliszaMotion.screenExitSpatial()) in 100L..200L)
        assertTrue(durationMs(KliszaMotion.screenEnterEffects()) in 80L..170L)
        assertTrue(durationMs(KliszaMotion.screenExitEffects()) in 70L..150L)
        assertTrue(durationMs(KliszaMotion.dialogEnterSpatial()) in 95L..185L)
        assertTrue(durationMs(KliszaMotion.dialogExitSpatial()) in 80L..165L)
        assertTrue(durationMs(KliszaMotion.barEnter()) in 100L..200L)
        assertTrue(durationMs(KliszaMotion.barExit()) in 80L..165L)
    }
}
