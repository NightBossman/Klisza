package pl.nightbosman.klisza.photos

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
    val style = MaterialTheme.typography.labelSmall.copy(color = Color.White,
        shadow = Shadow(KliszaSpecialColors.badgeShadow, Offset(0f, 1f), 2f))
    val labels = listOf(stringResource(R.string.badge_animation), stringResource(R.string.badge_hdr), stringResource(R.string.badge_raw))
    val scale = LocalDensity.current
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    return remember(density, measurer, style, labels, scale, primary, onPrimary) {
        TileBadges(density, listOf(image, video, motion, heart, pc, check, circle),
            measurer, style, labels, primary, onPrimary)
    }
}

internal class TileBadges(val density: GridDensity, private val icons: List<Painter>,
    private val measurer: TextMeasurer, private val style: TextStyle, private val labels: List<String>,
    private val primary: Color, private val onPrimary: Color) {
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
        fun scrim(right: Boolean, bottom: Boolean) {
            val center = Offset(if (right) size.width else 0f, if (bottom) size.height else 0f)
            drawRect(Brush.radialGradient(listOf(KliszaSpecialColors.badgeScrim, Color.Transparent), center, size.minDimension * .4f))
        }
        fun icon(index: Int, x: Float, y: Float, length: Float = edge, tint: Color = Color.White) {
            translate(x - .5.dp.toPx(), y - .5.dp.toPx()) { with(icons[index]) {
                draw(Size(length + 1.dp.toPx(), length + 1.dp.toPx()), colorFilter = ColorFilter.tint(KliszaSpecialColors.badgeShadow))
            } }
            translate(x, y + 1.dp.toPx()) { with(icons[index]) { draw(Size(length, length), colorFilter = ColorFilter.tint(KliszaSpecialColors.badgeShadow)) } }
            translate(x, y) { with(icons[index]) { draw(Size(length, length), colorFilter = ColorFilter.tint(tint)) } }
        }
        val badge = item.typeBadge(sparse)
        if (badge != null) {
            scrim(true, true)
            val specialText = badge in listOf(TileBadge.ANIMATION, TileBadge.HDR, TileBadge.RAW)
            val hasIcon = !specialText
            val available = (size.width - inset * 2 - if (hasIcon && text != null) edge + 3.dp.toPx() else 0f).coerceAtLeast(1f)
            val factor = if (text == null) 1f else minOf(1f, available / text.size.width.coerceAtLeast(1))
            val textWidth = (text?.size?.width ?: 0) * factor
            if (text != null) {
                val x = size.width - inset - textWidth
                val y = size.height - inset - text.size.height * factor
                translate(x, y) { scale(factor, pivot = Offset.Zero) {
                    drawText(text, color = KliszaSpecialColors.badgeShadow, drawStyle = Stroke(2.dp.toPx()))
                    drawText(text)
                } }
            }
            if (hasIcon) {
                val x = size.width - inset - edge - if (text == null) 0f else textWidth + 3.dp.toPx()
                val y = size.height - inset - edge
                if (this@TileBadges.density == GridDensity.COLS_12 && badge == TileBadge.IMAGE) {
                    drawCircle(KliszaSpecialColors.badgeShadow, edge / 2 + 1.dp.toPx(), Offset(x + edge / 2, y + edge / 2))
                    drawCircle(Color.White, edge / 2, Offset(x + edge / 2, y + edge / 2))
                }
                else icon(when (badge) { TileBadge.VIDEO -> 1; TileBadge.MOTION_PHOTO -> 2; else -> 0 }, x, y)
            }
        }
        if (item.isFavorite) {
            scrim(false, true)
            scale(favoriteScale, pivot = Offset(inset + edge / 2, size.height - inset - edge / 2)) {
                icon(3, inset, size.height - inset - edge)
            }
        }
        if (item.isOnPc) { scrim(false, false); icon(4, inset, inset) }
        if (selectionMode) {
            scrim(true, false)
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
}
