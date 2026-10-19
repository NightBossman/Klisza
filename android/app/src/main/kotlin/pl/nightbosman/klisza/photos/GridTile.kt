package pl.nightbosman.klisza.photos

import android.content.res.Resources
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.media.ThumbHashPreview
import pl.nightbosman.klisza.core.model.*
import kotlin.math.max
import kotlin.math.roundToInt

internal val TileImage = SemanticsPropertyKey<String>("TileImage")
private var SemanticsPropertyReceiver.tileImage by TileImage

// Each tile observes only its own slot, so one finished image does not recompose the whole viewport.
internal class TileImages(private val scope: CoroutineScope) {
    private val slots = HashMap<String, TileSlot>()
    private var wanted: List<GridMediaItem> = emptyList()
    private var previews: Job? = null
    var thumbnails: GridThumbnails? = null

    fun thumbnail(mediaId: String): Bitmap? = slots[mediaId]?.thumbnail?.asAndroidBitmap()

    fun publish(request: ThumbnailRequest, bitmap: Bitmap?) {
        val slot = slots[request.mediaId] ?: return
        if (bitmap != null && request.matches(slot.item)) slot.thumbnail = bitmap.asImageBitmap()
    }

    fun requestPreviews(items: List<GridMediaItem>) {
        wanted = items
        if (previews?.isActive == true) return
        previews = scope.launch {
            while (true) {
                val (slot, hash) = wanted.firstNotNullOfOrNull { item ->
                    val hash = item.thumbHash
                    slots[item.mediaId]?.takeIf { hash != null && it.needs(hash) }?.let { it to requireNotNull(hash) }
                } ?: break
                slot.offerPreview(hash, ThumbHashPreview.load(hash))
            }
        }
    }

    fun close() {
        previews?.cancel(); previews = null; wanted = emptyList()
    }

    fun register(slot: TileSlot) { slots[slot.item.mediaId] = slot }
    fun unregister(slot: TileSlot) { if (slots[slot.item.mediaId] === slot) slots.remove(slot.item.mediaId) }
}

internal class TileSlot(private val images: TileImages, val item: GridMediaItem) : RememberObserver {
    var thumbnail by mutableStateOf(images.thumbnails?.loaded(item)?.asImageBitmap())
    private var preview by mutableStateOf<Pair<ByteArray, ImageBitmap?>?>(item.thumbHash?.let { hash ->
        ThumbHashPreview.cached(hash)?.let { hash to it.asImageBitmap() }
    })

    fun needs(hash: ByteArray) = preview?.first?.contentEquals(hash) != true

    fun preview(hash: ByteArray?): ImageBitmap? {
        if (hash == null) return null
        val current = preview
        return if (current != null && current.first.contentEquals(hash)) current.second
            else ThumbHashPreview.cached(hash)?.asImageBitmap()
    }

    fun offerPreview(hash: ByteArray, bitmap: Bitmap?) { preview = hash to bitmap?.asImageBitmap() }

    override fun onRemembered() = images.register(this)
    // Deactivated items wait in reuse pools; they must not keep bitmaps alive there.
    override fun onForgotten() {
        images.unregister(this); thumbnail = null; preview = null
    }
    override fun onAbandoned() = Unit
}

// Compose reads tile semantics when a node attaches, so the description avoids String.format.
internal class TileLabels(resources: Resources) {
    private val image = resources.getString(R.string.media_type_image)
    private val video = resources.getString(R.string.media_type_video)
    private val template = resources.getString(R.string.media_tile_description)

    fun describe(item: GridMediaItem) = template.replace("%1\$s", if (item.mediaType == MediaType.VIDEO) video else image)
        .replace("%2\$s", item.displayName)
}

@Composable
internal fun GridTile(item: GridMediaItem, images: TileImages, paused: Boolean, background: Color, labels: TileLabels) {
    val slot = remember(item.mediaId, item.volumeName, item.mediaStoreId, item.path, item.generationModified,
        item.modifiedAtMs, item.sizeBytes, item.mediaType) { TileSlot(images, item) }
    val thumbnail = if (paused) null else slot.thumbnail
    val image = thumbnail ?: slot.preview(item.thumbHash)
    val kind = when { image == null -> null; image === thumbnail -> "thumbnail"; else -> "thumbhash" }
    Spacer(Modifier.fillMaxWidth().aspectRatio(1f).then(TileElement(item, image, kind, background, labels)))
}

private class TileElement(val item: GridMediaItem, val image: ImageBitmap?, val kind: String?,
    val background: Color, val labels: TileLabels) : ModifierNodeElement<TileNode>() {
    override fun create() = TileNode(item, image, kind, background, labels)
    override fun update(node: TileNode) = node.update(item, image, kind, background, labels)
    override fun equals(other: Any?) = other is TileElement && item === other.item && image === other.image &&
        kind == other.kind && background == other.background && labels === other.labels
    override fun hashCode() = (System.identityHashCode(item) * 31 + System.identityHashCode(image)) * 31 + background.hashCode()
}

private class TileNode(var item: GridMediaItem, var image: ImageBitmap?, var kind: String?,
    var background: Color, var labels: TileLabels) : Modifier.Node(), DrawModifierNode, SemanticsModifierNode {
    private var description: String? = null

    fun update(item: GridMediaItem, image: ImageBitmap?, kind: String?, background: Color, labels: TileLabels) {
        val described = this.item.mediaId != item.mediaId || this.item.displayName != item.displayName ||
            this.item.mediaType != item.mediaType || this.labels !== labels
        if (described) description = null
        val semantic = described || this.kind != kind
        this.item = item; this.image = image; this.kind = kind; this.background = background; this.labels = labels
        if (semantic) invalidateSemantics()
        invalidateDraw()
    }

    override fun SemanticsPropertyReceiver.applySemantics() {
        testTag = "tile_${item.mediaId}"
        contentDescription = description ?: labels.describe(item).also { description = it }
        kind?.let { tileImage = it }
    }

    override fun ContentDrawScope.draw() {
        drawRect(background)
        image?.let { bitmap ->
            val scale = max(size.width / bitmap.width, size.height / bitmap.height)
            val source = IntSize((size.width / scale).roundToInt().coerceIn(1, bitmap.width),
                (size.height / scale).roundToInt().coerceIn(1, bitmap.height))
            drawImage(bitmap, IntOffset((bitmap.width - source.width) / 2, (bitmap.height - source.height) / 2), source,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        }
        drawContent()
    }
}
