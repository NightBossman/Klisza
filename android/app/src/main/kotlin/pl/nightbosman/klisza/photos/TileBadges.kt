package pl.nightbosman.klisza.photos

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.util.LruCache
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
            measurer, style, labels, primary, onPrimary, halo, scale)
    }
}

/** Blur radius of the dark halo that follows the outline of white badges. */
private fun badgeHalo(density: GridDensity) = when (density) {
    GridDensity.COLS_4 -> 3.dp
    GridDensity.COLS_8 -> 2.dp
    GridDensity.COLS_12 -> 1.5.dp
}

private data class SpriteKey(val index: Int, val length: Int, val haloBits: Int, val tintArgb: Int)
private data class BadgeSprite(val bitmap: ImageBitmap, val pad: Float)

// Shared across tabs, albums, and selection transitions so BlurMaskFilter runs only once per glyph size.
private val SharedBadgeSprites = LruCache<SpriteKey, BadgeSprite>(64)

@Stable
internal class TileBadges(val density: GridDensity, private val icons: List<Painter>,
    private val measurer: TextMeasurer, private val style: TextStyle, private val labels: List<String>,
    private val primary: Color, private val onPrimary: Color, private val halo: Float, scale: Density) {
    private val edgePx = with(scale) {
        when (this@TileBadges.density) { GridDensity.COLS_4 -> 16.dp; GridDensity.COLS_8 -> 12.dp; GridDensity.COLS_12 -> 8.dp }.toPx()
    }
    private val insetPx = with(scale) {
        when (this@TileBadges.density) { GridDensity.COLS_4 -> 6.dp; GridDensity.COLS_8 -> 4.dp; GridDensity.COLS_12 -> 3.dp }.toPx()
    }
    private val gapPx = with(scale) { 3.dp.toPx() }
    private val selectionLengthPx = with(scale) {
        when (this@TileBadges.density) { GridDensity.COLS_4 -> 22.dp; GridDensity.COLS_8 -> 18.dp; GridDensity.COLS_12 -> 14.dp }.toPx()
    }
    private val haloBits = halo.toRawBits()
    private val defaultEdgeInt = edgePx.roundToInt()
    private val selectionLengthInt = selectionLengthPx.roundToInt()
    private val defaultContentArgb = KliszaSpecialColors.badgeContent.toArgb()
    private val primaryArgb = primary.toArgb()
    private val localSprites = arrayOfNulls<BadgeSprite>(7)
    private var localPrimaryCheck: BadgeSprite? = null
    private var localDot: BadgeSprite? = null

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
        val combined = when {
            label == null && duration == null -> return null
            label != null && duration != null -> "$label $duration"
            else -> label ?: duration!!
        }
        return measurer.measure(combined, style, maxLines = 1, softWrap = false)
    }

    fun draw(scope: DrawScope, item: GridMediaItem, sparse: Boolean, text: TextLayoutResult?,
        selectionMode: Boolean, selected: Float, favoriteScale: Float) = with(scope) {
        val edge = edgePx
        val inset = insetPx
        fun icon(index: Int, x: Float, y: Float, length: Float = edge, tint: Color = KliszaSpecialColors.badgeContent) {
            val left = x.roundToInt().toFloat()
            val top = y.roundToInt().toFloat()
            val sprite = iconSprite(index, length.roundToInt(), tint)
            drawImage(sprite.bitmap, Offset(left - sprite.pad, top - sprite.pad))
        }
        val badge = item.typeBadge(sparse)
        if (badge != null) {
            val specialText = badge == TileBadge.ANIMATION || badge == TileBadge.HDR || badge == TileBadge.RAW
            val hasIcon = !specialText
            val rightReserve = if (this@TileBadges.density == GridDensity.COLS_4 && item.isFavorite) edge + gapPx else 0f
            val available = (size.width - inset * 2 - rightReserve - if (hasIcon && text != null) edge + gapPx else 0f).coerceAtLeast(1f)
            val factor = if (text == null) 1f else minOf(1f, available / text.size.width.coerceAtLeast(1))
            if (hasIcon) {
                val y = size.height - inset - edge
                if (this@TileBadges.density == GridDensity.COLS_12 && badge == TileBadge.IMAGE) {
                    val dot = dotSprite(edge.roundToInt())
                    drawImage(dot.bitmap, Offset(inset.roundToInt() - dot.pad, y.roundToInt() - dot.pad))
                } else icon(when (badge) { TileBadge.VIDEO -> 1; TileBadge.MOTION_PHOTO -> 2; else -> 0 }, inset, y)
            }
            if (text != null) {
                val x = inset + if (hasIcon) edge + gapPx else 0f
                val y = size.height - inset - (if (hasIcon) (edge + text.size.height * factor) / 2 else text.size.height * factor)
                translate(x.roundToInt().toFloat(), y.roundToInt().toFloat()) { scale(factor, pivot = Offset.Zero) { drawText(text) } }
            }
        }
        if (item.isFavorite) {
            val x = size.width - inset - edge
            val y = size.height - inset - edge
            if (favoriteScale == 1f) icon(3, x, y)
            else scale(favoriteScale, pivot = Offset(x + edge / 2, y + edge / 2)) { icon(3, x, y) }
        }
        if (item.isOnPc) icon(4, inset, inset)
        if (selectionMode) {
            val length = selectionLengthPx
            val x = size.width - inset - length
            if (selected > 0f) {
                scale(selected, pivot = Offset(x + length / 2, inset + length / 2)) {
                    drawCircle(onPrimary, length * .43f, Offset(x + length / 2, inset + length / 2))
                    icon(5, x, inset, length, primary)
                }
            } else icon(6, x, inset, length)
        }
    }

    // Composites blurred outline halo and tinted vector once so every tile draws a single texture quad.
    private fun DrawScope.iconSprite(index: Int, length: Int, tint: Color): BadgeSprite {
        val tintArgb = tint.toArgb()
        if (index == 5 && length == selectionLengthInt && tintArgb == primaryArgb) {
            localPrimaryCheck?.let { return it }
        } else if (tintArgb == defaultContentArgb &&
            ((index < 5 && length == defaultEdgeInt) || (index == 6 && length == selectionLengthInt))) {
            localSprites[index]?.let { return it }
        }
        val key = SpriteKey(index, length, haloBits, tintArgb)
        val sprite = SharedBadgeSprites.get(key) ?: run {
            val pad = ceil(halo * 2).toInt()
            val side = length + pad * 2
            val glyph = ImageBitmap(side, side)
            CanvasDrawScope().draw(this, layoutDirection, Canvas(glyph), Size(side.toFloat(), side.toFloat())) {
                translate(pad.toFloat(), pad.toFloat()) { with(icons[index]) { draw(Size(length.toFloat(), length.toFloat())) } }
            }
            val mask = glyph.asAndroidBitmap().extractAlpha()
            val combined = android.graphics.Bitmap.createBitmap(side, side, android.graphics.Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(combined).drawBitmap(mask, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = KliszaSpecialColors.badgeHalo.toArgb()
                maskFilter = BlurMaskFilter(halo, BlurMaskFilter.Blur.NORMAL)
            })
            mask.recycle()
            val combinedImage = combined.asImageBitmap()
            CanvasDrawScope().draw(this, layoutDirection, Canvas(combinedImage), Size(side.toFloat(), side.toFloat())) {
                translate(pad.toFloat(), pad.toFloat()) {
                    with(icons[index]) { draw(Size(length.toFloat(), length.toFloat()), colorFilter = ColorFilter.tint(tint)) }
                }
            }
            BadgeSprite(combinedImage, pad.toFloat()).also { SharedBadgeSprites.put(key, it) }
        }
        if (index == 5 && length == selectionLengthInt && tintArgb == primaryArgb) localPrimaryCheck = sprite
        else if (tintArgb == defaultContentArgb &&
            ((index < 5 && length == defaultEdgeInt) || (index == 6 && length == selectionLengthInt))) {
            localSprites[index] = sprite
        }
        return sprite
    }

    // Pre-renders the 12-column dot and radial halo to eliminate 300 RadialGradient shader switches per frame.
    private fun DrawScope.dotSprite(length: Int): BadgeSprite {
        if (length == defaultEdgeInt) localDot?.let { return it }
        val key = SpriteKey(-1, length, haloBits, defaultContentArgb)
        val sprite = SharedBadgeSprites.get(key) ?: run {
            val pad = ceil(halo + 1f).toInt()
            val side = length + pad * 2
            val bitmap = ImageBitmap(side, side)
            val center = Offset(side / 2f, side / 2f)
            val radius = length / 2f
            CanvasDrawScope().draw(this, layoutDirection, Canvas(bitmap), Size(side.toFloat(), side.toFloat())) {
                drawCircle(Brush.radialGradient(listOf(KliszaSpecialColors.badgeHalo, Color.Transparent),
                    center, radius + halo), radius + halo, center)
                drawCircle(KliszaSpecialColors.badgeContent, radius, center)
            }
            BadgeSprite(bitmap, pad.toFloat()).also { SharedBadgeSprites.put(key, it) }
        }
        if (length == defaultEdgeInt) localDot = sprite
        return sprite
    }
}
