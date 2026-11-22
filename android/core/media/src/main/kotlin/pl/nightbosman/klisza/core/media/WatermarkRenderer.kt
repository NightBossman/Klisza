package pl.nightbosman.klisza.core.media

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.util.Size
import kotlin.math.ceil
import kotlin.math.roundToInt
import pl.nightbosman.klisza.core.model.Watermark
import pl.nightbosman.klisza.core.model.WatermarkColor
import pl.nightbosman.klisza.core.model.WatermarkMode

suspend fun loadWatermarkPreview(resolver: ContentResolver, uri: Uri): Bitmap? = decodeViewerMedia {
    ImageDecoder.decodeBitmap(imageSource(resolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
        decoder.fit(info, Size(1024, 1024))
    }
}

fun drawWatermark(canvas: Canvas, image: Bitmap, watermark: Watermark) {
    if (watermark.text.isBlank() || watermark.transparency == 100) return
    val width = image.width.toFloat()
    val height = image.height.toFloat()
    val shortSide = minOf(width, height)
    val margin = shortSide * .04f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        textSize = shortSide * watermark.sizePercent / 100
    }
    val maxWidth = if (watermark.mode == WatermarkMode.TILED) shortSide * .65f else width - 2 * margin
    val textWidth = paint.measureText(watermark.text)
    if (textWidth > maxWidth) paint.textScaleX = maxWidth / textWidth
    val halfWidth = minOf(textWidth, maxWidth) / 2
    val font = paint.fontMetrics
    val halfHeight = (font.descent - font.ascent) / 2
    val baseline = -(font.ascent + font.descent) / 2
    val alpha = ((100 - watermark.transparency) * 255 / 100f).roundToInt()
    fun draw(x: Float, y: Float, angle: Float) {
        val light = when (watermark.color) {
            WatermarkColor.AUTO -> backgroundIsDark(image, x, y, halfWidth, halfHeight, angle != 0f)
            WatermarkColor.LIGHT -> true
            WatermarkColor.DARK -> false
        }
        paint.color = if (light) Color.WHITE else Color.BLACK
        paint.alpha = alpha
        if (light) paint.setShadowLayer(paint.textSize * .1f, 0f, paint.textSize * .05f, Color.argb(alpha, 0, 0, 0))
        else paint.clearShadowLayer()
        canvas.save()
        canvas.rotate(angle, x, y)
        canvas.drawText(watermark.text, x, y + baseline, paint)
        canvas.restore()
    }
    if (watermark.mode == WatermarkMode.SINGLE) {
        val safeX = minOf(width / 2, margin + halfWidth)
        val safeY = minOf(height / 2, margin + halfHeight)
        draw(safeX + (width - 2 * safeX) * watermark.x, safeY + (height - 2 * safeY) * watermark.y, 0f)
    } else {
        val stepX = maxOf(2 * halfWidth + 3 * margin, width / 24)
        val stepY = maxOf(4 * halfHeight, height / 24)
        for (row in 0..ceil(height / stepY).toInt()) {
            val start = if (row % 2 == 0) 0f else stepX / 2
            for (column in 0..ceil(width / stepX).toInt()) {
                draw(start + column * stepX, row * stepY, TILE_ANGLE)
            }
        }
    }
}

private const val TILE_ANGLE = -30f

private fun backgroundIsDark(image: Bitmap, x: Float, y: Float, halfWidth: Float, halfHeight: Float,
    diagonal: Boolean): Boolean {
    var brightness = 0f
    var samples = 0
    val cosine = if (diagonal) .8660254f else 1f
    val sine = if (diagonal) -.5f else 0f
    for (column in -2..2) for (row in -1..1) {
        val dx = column * halfWidth / 2
        val dy = row * halfHeight / 2
        val sx = (x + dx * cosine - dy * sine).toInt()
        val sy = (y + dx * sine + dy * cosine).toInt()
        if (sx !in 0 until image.width || sy !in 0 until image.height) continue
        val pixel = image.getPixel(sx, sy)
        val alpha = Color.alpha(pixel) / 255f
        val luma = (.2126f * Color.red(pixel) + .7152f * Color.green(pixel) + .0722f * Color.blue(pixel)) / 255f
        brightness += luma * alpha + 1 - alpha
        samples++
    }
    return samples > 0 && brightness / samples < .55f
}
