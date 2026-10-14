package pl.nightbosman.klisza.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SyntheticMediaSource private constructor(
    val items: SyntheticMediaCatalog,
    val root: File,
) {
    fun uri(item: SyntheticMediaRecord): Uri {
        require(item.id in 1..items.size.toLong() && items[(item.id - 1).toInt()] == item)
        return Uri.fromFile(File(root, item.assetName))
    }

    companion object {
        private val preparationLock = Mutex()

        suspend fun create(context: Context, itemCount: Int = 10_000): SyntheticMediaSource = withContext(Dispatchers.IO) {
            preparationLock.withLock { prepare(context, itemCount) }
        }

        private fun prepare(context: Context, itemCount: Int): SyntheticMediaSource {
            require(context.packageName in setOf("pl.nightbosman.klisza.debug", "pl.nightbosman.klisza.benchmark"))
            val catalog = SyntheticMediaCatalog(itemCount)
            val root = File(context.filesDir, "synthetic-media-v1")
            check(root.mkdirs() || root.isDirectory)
            require(root.canonicalFile.parentFile == context.filesDir.canonicalFile)
            val templates = File(root, "templates")
            check(templates.mkdirs() || templates.isDirectory)
            for (asset in 0 until SyntheticMediaCatalog.IMAGE_COUNT) {
                val target = File(templates, "image-$asset.png")
                if (target.isFile) continue
                val (width, height) = SyntheticMediaCatalog.imageDimensions(asset)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                try {
                    drawScene(Canvas(bitmap), width, height, asset)
                    publish(target) { output -> check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) }
                } finally {
                    bitmap.recycle()
                }
            }
            for (name in listOf("landscape.mp4", "portrait.webm")) {
                val target = File(templates, name)
                if (!target.isFile) publish(target) { output -> context.assets.open("demo-media/$name").use { it.copyTo(output) } }
            }
            for (item in catalog) {
                val target = File(root, item.assetName)
                if (!target.isFile) publish(target) { output -> File(templates, item.templateName).inputStream().use { it.copyTo(output) } }
            }
            return SyntheticMediaSource(catalog, root)
        }

        private fun publish(target: File, write: (java.io.OutputStream) -> Unit) {
            check(target.parentFile!!.mkdirs() || target.parentFile!!.isDirectory)
            val pending = File(target.parentFile, "${target.name}.pending")
            pending.outputStream().use(write)
            if (!pending.renameTo(target)) throw IOException("Cannot publish synthetic media")
        }

        private fun drawScene(canvas: Canvas, width: Int, height: Int, asset: Int) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawColor(Color.rgb(130 + asset % 35, 175, 200))
            paint.color = Color.rgb(252, 213, 130)
            canvas.drawCircle(width * 0.73f, height * 0.22f, minOf(width, height) * 0.1f, paint)
            paint.color = Color.rgb(106, 127, 157)
            val mountain = Path().apply {
                moveTo(0f, height * 0.75f)
                lineTo(width * (0.2f + asset % 5 * 0.03f), height * 0.35f)
                lineTo(width.toFloat(), height * 0.8f)
                lineTo(width.toFloat(), height.toFloat())
                lineTo(0f, height.toFloat())
                close()
            }
            canvas.drawPath(mountain, paint)
            paint.color = Color.rgb(38 + asset % 40, 93, 99)
            canvas.drawRect(0f, height * 0.8f, width.toFloat(), height.toFloat(), paint)
        }
    }
}
