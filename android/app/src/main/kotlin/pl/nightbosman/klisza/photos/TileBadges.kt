package pl.nightbosman.klisza.photos

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.unit.*
import kotlin.math.ceil
import kotlin.math.roundToInt
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.*
import pl.nightbosman.klisza.core.designsystem.icons.*
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.*

@Composable
internal fun rememberTileBadges(density: GridDensity): TileBadges {
    val image = rememberVectorPainter(KliszaBadgeIcons.Image)
    val video = rememberVectorPainter(KliszaBadgeIcons.PlayFilled)
    val motion = rememberVectorPainter(KliszaBadgeIcons.CirclePlay)
    val heart = rememberVectorPainter(KliszaBadgeIcons.HeartFilled)
    val pc = rememberVectorPainter(KliszaBadgeIcons.MonitorCheck)
    val check = rememberVectorPainter(KliszaBadgeIcons.CircleCheckFilled)
    val circle = rememberVectorPainter(KliszaBadgeIcons.Circle)
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val scale = LocalDensity.current
    val halo = with(scale) { badgeHalo(density).toPx() }
    val style = MaterialTheme.typography.labelSmall.copy(color = KliszaSpecialColors.badgeContent,
        shadow = Shadow(KliszaSpecialColors.badgeHalo, Offset.Zero, halo))
    val labels = listOf(stringResource(R.string.badge_animation), stringResource(R.string.badge_hdr), stringResource(R.string.badge_raw))
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    return remember(density, measurer, style, labels, scale, primary, onPrimary) {
        TileBadges(density, listOf(image, video, motion, heart, pc, check, circle),
            measurer, style, labels, primary, onPrimary, halo)
    }
}

/** Blur radius of the dark halo that follows the outline of white badges. */
private fun badgeHalo(density: GridDensity) = when (density) {
    GridDensity.COLS_4 -> 3.dp
    GridDensity.COLS_8 -> 2.dp
    GridDensity.COLS_12 -> 1.5.dp
}

internal class TileBadges(val density: GridDensity, private val icons: List<Painter>,
    private val measurer: TextMeasurer, private val style: TextStyle, private val labels: List<String>,
    private val primary: Color, private val onPrimary: Color, private val halo: Float) {
    private val halos = HashMap<Long, Pair<ImageBitmap, Float>>()

    fun text(item: GridMediaItem): TextLayoutResult? {
        val badge = item.typeBadge()
        val label = when (badge) {
            TileBadge.ANIMATION -> labels[0]
            TileBadge.HDR -> labels[1]
            TileBadge.RAW -> labels[2]
            else -> null
        }
        val duration = if (density == GridDensity.COLS_4 && item.mediaType == MediaType.VIDEO)
            item.durationMs?.let(::mediaDuration) else null
        return (listOfNotNull(label, duration).takeIf { it.isNotEmpty() }?.joinToString(" "))?.let {
            measurer.measure(it, style, maxLines = 1, softWrap = false)
        }
    }

    fun draw(scope: DrawScope, item: GridMediaItem, sparse: Boolean, text: TextLayoutResult?,
        selectionMode: Boolean, selected: Float, favoriteScale: Float) = with(scope) {
        val edge = when (this@TileBadges.density) { GridDensity.COLS_4 -> 16.dp; GridDensity.COLS_8 -> 12.dp; GridDensity.COLS_12 -> 8.dp }.toPx()
        val inset = when (this@TileBadges.density) { GridDensity.COLS_4 -> 6.dp; GridDensity.COLS_8 -> 4.dp; GridDensity.COLS_12 -> 3.dp }.toPx()
        fun icon(index: Int, x: Float, y: Float, length: Float = edge, tint: Color = KliszaSpecialColors.badgeContent) {
            val left = x.roundToInt().toFloat()
            val top = y.roundToInt().toFloat()
            val (shadow, pad) = halo(index, length.roundToInt())
            drawImage(shadow, Offset(left - pad, top - pad))
            translate(left, top) { with(icons[index]) { draw(Size(length, length), colorFilter = ColorFilter.tint(tint)) } }
        }
        val badge = item.typeBadge(sparse)
        if (badge != null) {
            val specialText = badge in listOf(TileBadge.ANIMATION, TileBadge.HDR, TileBadge.RAW)
            val hasIcon = !specialText
            val gap = 3.dp.toPx()
            val available = (size.width - inset * 2 - if (hasIcon && text != null) edge + gap else 0f).coerceAtLeast(1f)
            val factor = if (text == null) 1f else minOf(1f, available / text.size.width.coerceAtLeast(1))
            if (hasIcon) {
                val y = size.height - inset - edge
                if (this@TileBadges.density == GridDensity.COLS_12 && badge == TileBadge.IMAGE) {
                    val center = Offset(inset + edge / 2, y + edge / 2)
                    drawCircle(Brush.radialGradient(listOf(KliszaSpecialColors.badgeHalo, Color.Transparent), center,
                        edge / 2 + halo), edge / 2 + halo, center)
                    drawCircle(KliszaSpecialColors.badgeContent, edge / 2, center)
                }
                else icon(when (badge) { TileBadge.VIDEO -> 1; TileBadge.MOTION_PHOTO -> 2; else -> 0 }, inset, y)
            }
            if (text != null) {
                val x = inset + if (hasIcon) edge + gap else 0f
                val y = size.height - inset - (if (hasIcon) (edge + text.size.height * factor) / 2 else text.size.height * factor)
                translate(x.roundToInt().toFloat(), y.roundToInt().toFloat()) { scale(factor, pivot = Offset.Zero) { drawText(text) } }
            }
        }
        if (item.isFavorite) {
            val x = size.width - inset - edge
            scale(favoriteScale, pivot = Offset(x + edge / 2, size.height - inset - edge / 2)) {
                icon(3, x, size.height - inset - edge)
            }
        }
        if (item.isOnPc) icon(4, inset, inset)
        if (selectionMode) {
            val length = 22.dp.toPx()
            val x = size.width - inset - length
            if (selected > 0f) {
                scale(selected, pivot = Offset(x + length / 2, inset + length / 2)) {
                    drawCircle(onPrimary, length * .43f, Offset(x + length / 2, inset + length / 2))
                    icon(5, x, inset, length, primary)
                }
            } else icon(6, x, inset, length)
        }
    }

    /** The glyph's own alpha, blurred once per icon and size, so the halo hugs the outline instead of a corner. */
    private fun DrawScope.halo(index: Int, length: Int): Pair<ImageBitmap, Float> = halos.getOrPut(index.toLong() shl 32 or length.toLong()) {
        val pad = ceil(halo * 2).toInt()
        val side = length + pad * 2
        val glyph = ImageBitmap(side, side)
        CanvasDrawScope().draw(this, layoutDirection, Canvas(glyph), Size(side.toFloat(), side.toFloat())) {
            translate(pad.toFloat(), pad.toFloat()) { with(icons[index]) { draw(Size(length.toFloat(), length.toFloat())) } }
        }
        val mask = glyph.asAndroidBitmap().extractAlpha()
        val shadow = android.graphics.Bitmap.createBitmap(side, side, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(shadow).drawBitmap(mask, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = KliszaSpecialColors.badgeHalo.toArgb()
            maskFilter = BlurMaskFilter(halo, BlurMaskFilter.Blur.NORMAL)
        })
        mask.recycle()
        shadow.asImageBitmap() to pad.toFloat()
    }
}
