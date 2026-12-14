package pl.nightbosman.klisza.core.designsystem

import android.animation.ValueAnimator
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

val LocalKliszaAnimationsEnabled = staticCompositionLocalOf { true }
val LocalOverlayActive = compositionLocalOf { true }

/** Snappier expressive springs tuned to eliminate sluggish overshoot tails while staying fluid. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object KliszaMotionScheme : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.92f, stiffness = 1100f)

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.90f, stiffness = 2200f)

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.94f, stiffness = 600f)

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 1.0f, stiffness = 2600f)

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 1.0f, stiffness = 5200f)

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 1.0f, stiffness = 1400f)
}

/** Explicit thresholds prevent Compose springs from burning frames on invisible sub-pixel tails. */
object KliszaMotion {
    fun viewerOpenSpatial(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 0.96f, stiffness = 1350f, visibilityThreshold = 0.005f)

    fun viewerCloseSpatial(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 1.0f, stiffness = 1800f, visibilityThreshold = 0.005f)

    fun viewerEffects(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 1.0f, stiffness = 4800f, visibilityThreshold = 0.005f)

    fun pagerSpec(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 0.96f, stiffness = 1450f, visibilityThreshold = 0.5f)

    fun tabIndicatorSpec(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 0.95f, stiffness = 1450f, visibilityThreshold = 0.004f)

    fun screenEnterSpatial(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 1.0f, stiffness = 1650f, visibilityThreshold = 0.004f)

    fun screenExitSpatial(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 1.0f, stiffness = 2400f, visibilityThreshold = 0.005f)

    fun screenEnterEffects(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 1.0f, stiffness = 3600f, visibilityThreshold = 0.005f)

    fun screenExitEffects(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 1.0f, stiffness = 4600f, visibilityThreshold = 0.005f)

    fun dialogEnterSpatial(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 0.92f, stiffness = 2000f, visibilityThreshold = 0.004f)

    fun dialogExitSpatial(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 1.0f, stiffness = 3200f, visibilityThreshold = 0.005f)

    fun barEnter(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 0.96f, stiffness = 2000f, visibilityThreshold = 0.004f)

    fun barExit(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 1.0f, stiffness = 3200f, visibilityThreshold = 0.005f)
}

/** Smoothly cross-transitions peer sections without keeping exiting layers interactive or focusable. */
@Composable
fun <T> KliszaSectionTransition(
    targetState: T,
    modifier: Modifier = Modifier,
    contentKey: (T) -> Any? = { it },
    content: @Composable (T) -> Unit,
) {
    val animations = LocalKliszaAnimationsEnabled.current
    if (!animations) {
        Box(modifier) { content(targetState) }
        return
    }
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(KliszaMotion.screenEnterEffects()) +
                scaleIn(KliszaMotion.screenEnterSpatial(), initialScale = 0.975f))
                .togetherWith(fadeOut(KliszaMotion.screenExitEffects()))
        },
        contentKey = contentKey,
        label = "sectionTransition",
    ) { state ->
        val exiting = transition.targetState == EnterExitState.PostExit
        val active = LocalOverlayActive.current && !exiting
        CompositionLocalProvider(LocalOverlayActive provides active) {
            Box(if (exiting) Modifier.blockExitingLayer() else Modifier) {
                content(state)
            }
        }
    }
}

private class SnapshotTracker {
    var recorded = false
    var size = IntSize.Zero
}

/** Smoothly slides and fades a transient overlay bar while letting touches pass through during exit. */
@Composable
fun <T> KliszaOverlayBarTransition(
    target: T?,
    modifier: Modifier = Modifier,
    slideDirection: Float = 1f,
    slideDistance: Dp = 24.dp,
    content: @Composable (T) -> Unit,
) {
    val animations = LocalKliszaAnimationsEnabled.current
    var retained by remember { mutableStateOf(target) }
    val progress = remember { Animatable(if (target != null) 1f else 0f) }
    val layer = rememberGraphicsLayer()
    val snapshot = remember { SnapshotTracker() }
    if (target != null) retained = target
    LaunchedEffect(target != null, animations) {
        val goal = if (target != null) 1f else 0f
        if (!animations || (target == null && !snapshot.recorded)) {
            progress.snapTo(goal)
        } else {
            progress.animateTo(goal, if (target != null) KliszaMotion.barEnter() else KliszaMotion.barExit())
        }
        if (target == null) {
            retained = null
            snapshot.recorded = false
        }
    }
    if (target == null && retained == null) return
    val density = LocalDensity.current
    val slidePx = with(density) { slideDistance.toPx() }
    val animModifier = Modifier.graphicsLayer {
        val p = progress.value.coerceIn(0f, 1f)
        alpha = p
        translationY = slideDirection * (1f - p) * slidePx
        val scale = 0.96f + 0.04f * p
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin(0.5f, if (slideDirection >= 0f) 1f else 0f)
    }
    if (target != null) {
        Box(modifier.then(animModifier).onSizeChanged { snapshot.size = it }.drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            snapshot.recorded = true
            drawLayer(layer)
        }) { content(target) }
    } else if (snapshot.recorded && snapshot.size.width > 0 && snapshot.size.height > 0) {
        val w = with(density) { snapshot.size.width.toDp() }
        val h = with(density) { snapshot.size.height.toDp() }
        Spacer(modifier.size(w, h).then(animModifier).clearAndSetSemantics { hideFromAccessibility() }
            .drawBehind { drawLayer(layer) })
    }
}

/** Smoothly opens and closes a full-screen overlay; GPU snapshot exit lets touches hit underlying gallery immediately. */
@Composable
fun <T> KliszaScreenOverlay(
    target: T?,
    routeKey: (T) -> Any?,
    modifier: Modifier = Modifier,
    privateShield: (T) -> Boolean = { false },
    onCoverProgress: ((() -> Float) -> Unit)? = null,
    onExited: () -> Unit = {},
    content: @Composable (T) -> Unit,
) {
    val animations = LocalKliszaAnimationsEnabled.current
    val currentExited by rememberUpdatedState(onExited)
    var retained by remember { mutableStateOf(target) }
    val spatial = remember { Animatable(if (target != null) 1f else 0f) }
    val effects = remember { Animatable(if (target != null) 1f else 0f) }
    val layer = rememberGraphicsLayer()
    val snapshot = remember { SnapshotTracker() }
    if (target != null) {
        retained = target
    } else if (retained != null && !animations) {
        retained = null
    }
    val readCover = remember(effects) { { effects.value.coerceIn(0f, 1f) } }
    SideEffect { onCoverProgress?.invoke(readCover) }
    LaunchedEffect(target != null, animations) {
        if (target != null) {
            if (!animations) {
                spatial.snapTo(1f)
                effects.snapTo(1f)
            } else {
                coroutineScope {
                    launch { spatial.animateTo(1f, KliszaMotion.screenEnterSpatial()) }
                    launch { effects.animateTo(1f, KliszaMotion.screenEnterEffects()) }
                }
            }
        } else {
            val canAnimateExit = animations && retained != null && (snapshot.recorded || privateShield(retained!!))
            if (!canAnimateExit) {
                spatial.snapTo(0f)
                effects.snapTo(0f)
            } else {
                coroutineScope {
                    launch { spatial.animateTo(0f, KliszaMotion.screenExitSpatial()) }
                    launch { effects.animateTo(0f, KliszaMotion.screenExitEffects()) }
                }
            }
            retained = null
            snapshot.recorded = false
            currentExited()
        }
    }
    val shown = target ?: retained ?: return
    val slidePx = with(LocalDensity.current) { 18.dp.toPx() }
    val animModifier = modifier.fillMaxSize().graphicsLayer {
        val s = spatial.value.coerceIn(0f, 1f)
        val e = effects.value.coerceIn(0f, 1f)
        alpha = e
        val scale = 0.965f + 0.035f * s
        scaleX = scale
        scaleY = scale
        translationY = (1f - s) * slidePx
    }
    if (target != null) {
        val shield = privateShield(target)
        CompositionLocalProvider(LocalOverlayActive provides true) {
            Surface(animModifier.drawWithContent {
                if (!shield) {
                    layer.record { this@drawWithContent.drawContent() }
                    snapshot.recorded = true
                    drawLayer(layer)
                } else {
                    snapshot.recorded = false
                    drawContent()
                }
            }) {
                KliszaSectionTransition(target, Modifier.fillMaxSize(), contentKey = routeKey) { route ->
                    content(route)
                }
            }
        }
    } else {
        // Non-touchable GPU replay unmounts the live overlay immediately so taps reach GalleryShell on frame 0.
        val surfaceColor = MaterialTheme.colorScheme.surface
        val shield = privateShield(shown)
        Spacer(animModifier.clearAndSetSemantics { hideFromAccessibility() }.drawBehind {
            if (shield || !snapshot.recorded) drawRect(surfaceColor) else drawLayer(layer)
        })
    }
}

/** Prevents exiting layers from receiving touches or exposing duplicate semantic nodes to tests/TalkBack. */
internal fun Modifier.blockExitingLayer(): Modifier = this
    .clearAndSetSemantics { hideFromAccessibility() }
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    }

@Composable
internal fun systemAnimationsEnabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    var enabled by remember { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { enabled = ValueAnimator.areAnimatorsEnabled() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        enabled = ValueAnimator.areAnimatorsEnabled()
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return enabled
}
