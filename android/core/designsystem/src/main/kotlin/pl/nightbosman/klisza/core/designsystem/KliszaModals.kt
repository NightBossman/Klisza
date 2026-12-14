package pl.nightbosman.klisza.core.designsystem

import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.CancellationException

/** Sheet-scoped springs with 1 px visibility thresholds eliminate Material 3's ~900 ms sub-pixel open tail. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val SheetHostMotionScheme = object : MotionScheme {
    @Suppress("UNCHECKED_CAST")
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> =
        spring<Float>(dampingRatio = 0.95f, stiffness = 1500f, visibilityThreshold = 1f) as FiniteAnimationSpec<T>

    @Suppress("UNCHECKED_CAST")
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> =
        spring<Float>(dampingRatio = 0.92f, stiffness = 2400f, visibilityThreshold = 1f) as FiniteAnimationSpec<T>

    @Suppress("UNCHECKED_CAST")
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> =
        spring<Float>(dampingRatio = 0.95f, stiffness = 900f, visibilityThreshold = 1f) as FiniteAnimationSpec<T>

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 1.0f, stiffness = 3600f)

    @Suppress("UNCHECKED_CAST")
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> =
        spring<Float>(dampingRatio = 1.0f, stiffness = 3200f, visibilityThreshold = 1f) as FiniteAnimationSpec<T>

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 1.0f, stiffness = 1800f)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val InstantMotionScheme = object : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
}

/** Modal bottom sheet with crisp open/close springs, touch pass-through on exit, and stable content slot. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KliszaBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetGesturesEnabled: Boolean = true,
    dismissOnBackPress: Boolean = true,
    onExited: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val animations = LocalKliszaAnimationsEnabled.current
    val parentScheme = MaterialTheme.motionScheme
    val currentExited by rememberUpdatedState(onExited)
    var mounted by remember { mutableStateOf(visible) }
    if (visible) mounted = true
    if (!mounted) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(visible, animations, sheetState.currentValue) {
        if (!visible) {
            if (animations && sheetState.isVisible) {
                try { sheetState.hide() } catch (_: CancellationException) { return@LaunchedEffect }
            }
            mounted = false
            currentExited()
        } else if (!sheetState.isVisible && sheetState.currentValue == SheetValue.Hidden) {
            try { sheetState.show() } catch (_: CancellationException) { return@LaunchedEffect }
        }
    }
    MaterialExpressiveTheme(motionScheme = if (animations) SheetHostMotionScheme else InstantMotionScheme) {
        ModalBottomSheet(
            onDismissRequest = { if (visible) onDismissRequest() },
            modifier = modifier,
            sheetState = sheetState,
            sheetGesturesEnabled = sheetGesturesEnabled && visible,
            shape = KliszaShapes.sheet,
            properties = ModalBottomSheetProperties(shouldDismissOnBackPress = dismissOnBackPress && visible),
        ) {
            val window = findDialogWindow(LocalView.current)
            DisposableEffect(window, visible) {
                window?.let { w ->
                    val flags = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    if (visible) w.clearFlags(flags) else w.addFlags(flags)
                }
                onDispose {}
            }
            MaterialExpressiveTheme(motionScheme = parentScheme) {
                // Keep a single unconditional Column slot so dismissing never tears down and cold-recomposes sheet state.
                Column(if (visible) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().blockExitingLayer(), content = content)
            }
        }
    }
}

/** Keeps the last non-null sheet payload alive while [KliszaBottomSheet] slides out smoothly. */
@Composable
fun <T> KliszaBottomSheetPresence(
    target: T?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetGesturesEnabled: Boolean = true,
    dismissOnBackPress: Boolean = true,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    var retained by remember { mutableStateOf(target) }
    if (target != null) retained = target
    val current = target ?: retained ?: return
    KliszaBottomSheet(
        visible = target != null,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetGesturesEnabled = sheetGesturesEnabled,
        dismissOnBackPress = dismissOnBackPress,
        onExited = { if (target == null) retained = null },
    ) {
        content(current)
    }
}

/** AlertDialog with GPU-driven spring scale/fade enter and smooth animated exit instead of abrupt dismissal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KliszaAlertDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = KliszaShapes.dialog,
    properties: DialogProperties = DialogProperties(),
    onExited: () -> Unit = {},
) {
    val animations = LocalKliszaAnimationsEnabled.current
    val currentExited by rememberUpdatedState(onExited)
    var mounted by remember { mutableStateOf(visible) }
    val progress = remember { Animatable(if (visible && !animations) 1f else 0f) }
    if (visible) mounted = true
    LaunchedEffect(visible, animations) {
        if (visible) {
            if (!animations) progress.snapTo(1f)
            else progress.animateTo(1f, KliszaMotion.dialogEnterSpatial())
        } else if (mounted) {
            if (!animations) progress.snapTo(0f)
            else progress.animateTo(0f, KliszaMotion.dialogExitSpatial())
            mounted = false
            currentExited()
        }
    }
    if (!mounted) return
    val context = LocalContext.current
    val baseDim = remember(context) {
        context.obtainStyledAttributes(intArrayOf(android.R.attr.backgroundDimAmount)).use { it.getFloat(0, 0.6f) }
    }
    BasicAlertDialog(
        onDismissRequest = { if (visible) onDismissRequest() },
        properties = DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = false,
            securePolicy = properties.securePolicy,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = findDialogWindow(LocalView.current)
        DisposableEffect(window) {
            window?.let {
                it.setWindowAnimations(0)
                it.setDimAmount(0f)
                it.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                it.setDecorFitsSystemWindows(false)
            }
            onDispose {}
        }
        DisposableEffect(window, visible) {
            window?.let { w ->
                val flags = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                if (visible) w.clearFlags(flags) else w.addFlags(flags)
            }
            onDispose {}
        }
        Box(Modifier.fillMaxSize()
            .drawBehind {
                val p = progress.value.coerceIn(0f, 1f)
                if (p > 0.002f) drawRect(Color.Black, alpha = baseDim * p)
            }
            .pointerInput(visible, properties.dismissOnClickOutside) {
                detectTapGestures { if (visible && properties.dismissOnClickOutside) onDismissRequest() }
            }
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center) {
            val cardModifier = modifier
                .widthIn(min = 280.dp, max = 560.dp)
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    alpha = p
                    val s = 0.93f + 0.07f * p
                    scaleX = s
                    scaleY = s
                }
                .pointerInput(Unit) { detectTapGestures {} }
                .then(if (!visible) Modifier.blockExitingLayer() else Modifier)
            Surface(
                modifier = cardModifier,
                shape = shape,
                color = AlertDialogDefaults.containerColor,
                tonalElevation = AlertDialogDefaults.TonalElevation,
            ) {
                Column(Modifier.padding(24.dp)) {
                    icon?.let {
                        CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.iconContentColor) {
                            Box(Modifier.padding(bottom = 16.dp).align(Alignment.CenterHorizontally)) { it() }
                        }
                    }
                    title?.let {
                        CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.titleContentColor) {
                            ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                                Box(Modifier.padding(bottom = 16.dp)
                                    .align(if (icon == null) Alignment.Start else Alignment.CenterHorizontally)) { it() }
                            }
                        }
                    }
                    text?.let {
                        CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.textContentColor) {
                            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                                Box(Modifier.weight(1f, fill = false).padding(bottom = 24.dp).align(Alignment.Start)) { it() }
                            }
                        }
                    }
                    Box(Modifier.align(Alignment.End)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            dismissButton?.invoke()
                            confirmButton()
                        }
                    }
                }
            }
        }
    }
}

/** Keeps the last non-null dialog payload alive while [KliszaAlertDialog] fades out smoothly. */
@Composable
fun <T> KliszaDialogPresence(
    target: T?,
    content: @Composable (value: T, visible: Boolean, onExited: () -> Unit) -> Unit,
) {
    var retained by remember { mutableStateOf(target) }
    val animations = LocalKliszaAnimationsEnabled.current
    if (target != null) retained = target
    else if (!animations) retained = null
    val current = target ?: retained ?: return
    content(current, target != null) { if (target == null) retained = null }
}

/** Keeps a boolean-gated dialog or sheet mounted until its exit animation finishes, then disposes state. */
@Composable
fun KliszaModalSlot(
    visible: Boolean,
    content: @Composable (visible: Boolean, onExited: () -> Unit) -> Unit,
) {
    var mounted by remember { mutableStateOf(visible) }
    val animations = LocalKliszaAnimationsEnabled.current
    if (visible) mounted = true
    else if (!animations) mounted = false
    if (!mounted) return
    content(visible) { if (!visible) mounted = false }
}

private fun findDialogWindow(view: View): Window? =
    generateSequence(view.parent) { it.parent }.filterIsInstance<DialogWindowProvider>().firstOrNull()?.window
