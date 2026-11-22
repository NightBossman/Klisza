package pl.nightbosman.klisza.watermark

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.KliszaLoadingIndicator
import pl.nightbosman.klisza.core.designsystem.KliszaShapes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.media.drawWatermark
import pl.nightbosman.klisza.core.model.Watermark
import pl.nightbosman.klisza.core.model.WatermarkColor
import pl.nightbosman.klisza.core.model.WatermarkMode

@Composable
internal fun WatermarkPreview(preview: Preview, draft: Watermark, height: Dp, enabled: Boolean, onEdit: (Watermark) -> Unit) {
    val image = preview.bitmap
    BoxWithConstraints(Modifier.fillMaxWidth().height(height).clip(KliszaShapes.card)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        if (image == null) {
            if (preview.loaded) {
                Text(stringResource(R.string.watermark_preview_failed), Modifier.padding(KliszaSpacing.unit),
                    textAlign = TextAlign.Center)
            } else KliszaLoadingIndicator(Modifier.size(48.dp))
        } else {
            val currentDraft by rememberUpdatedState(draft)
            val edit by rememberUpdatedState(onEdit)
            val ratio = image.width.toFloat() / image.height
            val width = minOf(maxWidth, maxHeight * ratio)
            val label = stringResource(R.string.watermark_preview)
            Canvas(Modifier.size(width, width / ratio).clipToBounds().background(Color.White)
                .semantics { contentDescription = label }
                .pointerInput(image, enabled, draft.mode) {
                    if (enabled && draft.mode == WatermarkMode.SINGLE) {
                        fun move(position: Offset) {
                            edit(currentDraft.copy(x = (position.x / size.width).coerceIn(0f, 1f),
                                y = (position.y / size.height).coerceIn(0f, 1f)))
                        }
                        detectDragGestures(onDragStart = ::move) { change, _ ->
                            change.consume()
                            move(change.position)
                        }
                    }
                }) {
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    native.save()
                    native.scale(size.width / image.width, size.height / image.height)
                    native.drawBitmap(image, null, RectF(0f, 0f, image.width.toFloat(), image.height.toFloat()), null)
                    drawWatermark(native, image, draft)
                    native.restore()
                }
            }
        }
    }
}

@Composable
internal fun WatermarkControls(draft: Watermark, onEdit: (Watermark) -> Unit, enabled: Boolean) {
    OutlinedTextField(draft.text, { value ->
        onEdit(draft.copy(text = value.replace('\n', ' ').replace('\r', ' ').take(Watermark.MAX_TEXT_LENGTH)
            .dropLastWhile(Char::isHighSurrogate)))
    }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.watermark_text)) },
        enabled = enabled, singleLine = true)
    WatermarkSlider(R.string.watermark_size, draft.sizePercent, Watermark.SIZE_RANGE, enabled) {
        onEdit(draft.copy(sizePercent = it))
    }
    WatermarkSlider(R.string.watermark_transparency, draft.transparency, 0..100, enabled) {
        onEdit(draft.copy(transparency = it))
    }
    WatermarkChoices(R.string.watermark_color, draft.color, enabled, listOf(
        WatermarkColor.AUTO to R.string.watermark_automatic,
        WatermarkColor.LIGHT to R.string.settings_theme_light,
        WatermarkColor.DARK to R.string.settings_theme_dark,
    )) { onEdit(draft.copy(color = it)) }
    WatermarkChoices(R.string.watermark_mode, draft.mode, enabled, listOf(
        WatermarkMode.SINGLE to R.string.watermark_single,
        WatermarkMode.TILED to R.string.watermark_tiled,
    )) { onEdit(draft.copy(mode = it)) }
    if (draft.mode == WatermarkMode.SINGLE) {
        WatermarkPosition(draft, enabled) { x, y -> onEdit(draft.copy(x = x, y = y)) }
    }
}

@Composable
private fun WatermarkSlider(id: Int, value: Int, range: IntRange, enabled: Boolean, onChange: (Int) -> Unit) {
    val label = stringResource(id)
    Text(stringResource(R.string.watermark_percentage, label, value), style = MaterialTheme.typography.labelLarge)
    Slider(value = value.toFloat(), onValueChange = { onChange(it.roundToInt()) }, enabled = enabled,
        valueRange = range.first.toFloat()..range.last.toFloat(),
        modifier = Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget).semantics { contentDescription = label })
}

@Composable
private fun <T> WatermarkChoices(id: Int, value: T, enabled: Boolean, choices: List<Pair<T, Int>>, onSelect: (T) -> Unit) {
    Text(stringResource(id), style = MaterialTheme.typography.labelLarge)
    FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.unit)) {
        for ((choice, label) in choices) {
            FilterChip(selected = value == choice, onClick = { onSelect(choice) }, enabled = enabled,
                modifier = Modifier.heightIn(min = KliszaSpacing.touchTarget),
                label = { Text(stringResource(label)) })
        }
    }
}

@Composable
private fun WatermarkPosition(draft: Watermark, enabled: Boolean, onSelect: (Float, Float) -> Unit) {
    Text(stringResource(R.string.watermark_position), style = MaterialTheme.typography.labelLarge)
    Column(Modifier.selectableGroup()) {
        for ((row, labels) in positionLabels.withIndex()) {
            Row {
                for ((column, id) in labels.withIndex()) {
                    val x = column / 2f
                    val y = row / 2f
                    val selected = x == draft.x && y == draft.y
                    val label = stringResource(id)
                    Box(Modifier.size(KliszaSpacing.touchTarget)
                        .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(x, y) })
                        .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                        RadioButton(selected = selected, onClick = null, enabled = enabled)
                    }
                }
            }
        }
    }
}

private val positionLabels = listOf(
    listOf(R.string.watermark_top_left, R.string.watermark_top_center, R.string.watermark_top_right),
    listOf(R.string.watermark_center_left, R.string.watermark_center, R.string.watermark_center_right),
    listOf(R.string.watermark_bottom_left, R.string.watermark_bottom_center, R.string.watermark_bottom_right),
)
