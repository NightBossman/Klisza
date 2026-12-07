package pl.nightbosman.klisza.photos

import android.content.res.Resources
import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import pl.nightbosman.klisza.core.designsystem.LocalKliszaAnimationsEnabled
import java.time.Instant
import java.time.ZoneId
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
internal val TileBadgeDescription = SemanticsPropertyKey<String>("TileBadges")
private var SemanticsPropertyReceiver.tileBadges by TileBadgeDescription

// Each tile observes only its own slot, so one finished image does not recompose the whole viewport.
internal class TileImages(private val scope: CoroutineScope) {
    private val slots = HashMap<String, TileSlot>()
    private var wanted: List<GridMediaItem> = emptyList()
    private var previews: Job? = null
    var thumbnails: GridThumbnails? = null
    var peek: ((GridMediaItem) -> Bitmap?)? = null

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
                    slots[item.mediaId]?.takeIf { it.thumbnail == null && hash != null && it.needs(hash) }
                        ?.let { it to requireNotNull(hash) }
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
    var thumbnail by mutableStateOf((images.thumbnails?.loaded(item) ?: images.peek?.invoke(item))?.asImageBitmap())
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
    private val favorite = resources.getString(R.string.tile_favorite)
    private val pc = resources.getString(R.string.tile_on_pc)
    private val undated = resources.getString(R.string.date_header_undated)
    private val date = PolishFormats.date(resources.getString(R.string.tile_date_pattern))
    private val special = mapOf(TileBadge.ANIMATION to resources.getString(R.string.tile_animation),
        TileBadge.MOTION_PHOTO to resources.getString(R.string.tile_motion_photo),
        TileBadge.HDR to resources.getString(R.string.badge_hdr), TileBadge.RAW to resources.getString(R.string.badge_raw))
    val select = resources.getString(R.string.tile_select)

    fun describe(item: GridMediaItem): String = listOfNotNull(
        template.replace("%1\$s", if (item.mediaType == MediaType.VIDEO) video else image).replace("%2\$s", item.displayName),
        item.durationMs?.takeIf { item.mediaType == MediaType.VIDEO }?.let(::mediaDuration),
        item.takenAt?.let { date.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) } ?: undated,
        special[item.typeBadge()], favorite.takeIf { item.isFavorite }, pc.takeIf { item.isOnPc }
    ).joinToString(", ")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GridTile(item: GridMediaItem, images: TileImages, paused: Boolean, background: Color, labels: TileLabels,
    badges: TileBadges, sparse: Boolean = false, selectionMode: Boolean = false, selected: Boolean = false,
    onSelect: ((String) -> Unit)? = null, onOpen: ((GridMediaItem, Bitmap?) -> Unit)? = null,
    highlighted: Boolean = false) {
    val slot = remember(item.mediaId, item.volumeName, item.mediaStoreId, item.path, item.generationModified,
        item.modifiedAtMs, item.sizeBytes, item.mediaType) { TileSlot(images, item) }
    val thumbnail = if (paused) null else slot.thumbnail
    val image = thumbnail ?: slot.preview(item.thumbHash)
    val kind = when { image == null -> null; image === thumbnail -> "thumbnail"; else -> "thumbhash" }
    val animations = LocalKliszaAnimationsEnabled.current
    val motion = MaterialTheme.motionScheme
    val initialSelection = remember(item.mediaId) { selected }
    var hasAnimatedSelection by remember(item.mediaId) { mutableStateOf(false) }
    val progress = if (hasAnimatedSelection || selected != initialSelection) {
        val selection = remember(item.mediaId) { Animatable(if (initialSelection) 1f else 0f) }
        LaunchedEffect(selected, animations) {
            hasAnimatedSelection = true
            val target = if (selected) 1f else 0f
            if (animations) selection.animateTo(target, motion.defaultSpatialSpec()) else selection.snapTo(target)
        }
        selection.value.coerceIn(0f, 1f)
    } else if (selected) 1f else 0f
    var wasFavorite by remember(item.mediaId) { mutableStateOf(item.isFavorite) }
    val heartScale = if (item.isFavorite) {
        val heart = remember(item.mediaId) { Animatable(1f) }
        if (!wasFavorite) LaunchedEffect(animations) {
            if (animations) {
                heart.animateTo(1.2f, motion.fastSpatialSpec())
                heart.animateTo(1f, motion.fastSpatialSpec())
            } else heart.snapTo(1f)
            wasFavorite = true
        }
        heart.value
    } else {
        if (wasFavorite) SideEffect { wasFavorite = false }
        1f
    }
    val text = remember(badges, item.typeBadge(), item.durationMs, item.mediaType) { badges.text(item) }
    val appearance = TileAppearance(badges, text, sparse, selectionMode, selected, progress, heartScale)
    val selectionLayer = if (progress > 0f) Modifier.graphicsLayer {
        scaleX = 1f - .12f * progress; scaleY = scaleX
        shape = RoundedCornerShape(12.dp * progress); clip = true
    } else Modifier
    val currentOpen by rememberUpdatedState(onOpen)
    val open: (() -> Unit)? = if (selectionMode || onOpen == null) null else remember(slot) {
        {
            val preview = slot.thumbnail ?: slot.preview(slot.item.thumbHash)
            currentOpen?.invoke(slot.item, preview?.asAndroidBitmap())
        }
    }
    val interaction = when {
        selectionMode && onSelect != null -> Modifier.clickable { onSelect(item.mediaId) }
        open != null -> Modifier.pointerInput(open) {
            // The grid owns the long press and the drag that may follow it.
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val up = waitForUpOrCancellation()
                if (up != null && up.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) open()
            }
        }
        else -> Modifier
    }
    val highlight = if (highlighted) Modifier.drawWithContent {
        drawContent()
        val inset = 2.dp.toPx()
        drawRect(Color.Black, style = Stroke(6.dp.toPx()))
        drawRect(Color.White, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset),
            style = Stroke(2.dp.toPx()))
    } else Modifier
    Spacer(Modifier.fillMaxWidth().aspectRatio(1f).then(selectionLayer).then(interaction).then(highlight)
        .then(TileElement(item, image, kind, background, labels, appearance, onSelect, open)))
}

private data class TileAppearance(val badges: TileBadges, val text: TextLayoutResult?, val sparse: Boolean,
    val selectionMode: Boolean, val selected: Boolean, val progress: Float, val heartScale: Float)

private data class TileElement(val item: GridMediaItem, val image: ImageBitmap?, val kind: String?,
    val background: Color, val labels: TileLabels, val appearance: TileAppearance,
    val onSelect: ((String) -> Unit)?, val onOpen: (() -> Unit)?) : ModifierNodeElement<TileNode>() {
    override fun create() = TileNode(this)
    override fun update(node: TileNode) = node.update(this)
}

private class TileNode(var value: TileElement) : Modifier.Node(), DrawModifierNode, SemanticsModifierNode {
    private var description: String? = null
    fun update(next: TileElement) {
        val described = value.item != next.item || value.labels !== next.labels
        if (described) description = null
        val semantic = described || value.kind != next.kind || value.appearance.sparse != next.appearance.sparse ||
            value.appearance.selectionMode != next.appearance.selectionMode || value.appearance.selected != next.appearance.selected ||
            value.onSelect !== next.onSelect || value.onOpen !== next.onOpen
        value = next
        if (semantic) invalidateSemantics()
        invalidateDraw()
    }
    override fun SemanticsPropertyReceiver.applySemantics() {
        val item = value.item
        testTag = "tile_${item.mediaId}"
        contentDescription = description ?: value.labels.describe(item).also { description = it }
        value.kind?.let { tileImage = it }
        tileBadges = listOfNotNull(item.typeBadge(value.appearance.sparse)?.name,
            "FAVORITE".takeIf { item.isFavorite }, "ON_PC".takeIf { item.isOnPc }).joinToString(",")
        if (value.appearance.selectionMode) selected = value.appearance.selected
        value.onOpen?.let { open -> onClick { open(); true } }
        if (value.onSelect != null) onLongClick(value.labels.select) { value.onSelect?.invoke(item.mediaId); true }
    }
    override fun ContentDrawScope.draw() {
        drawRect(value.background)
        value.image?.let { bitmap ->
            val scale = max(size.width / bitmap.width, size.height / bitmap.height)
            val source = IntSize((size.width / scale).roundToInt().coerceIn(1, bitmap.width),
                (size.height / scale).roundToInt().coerceIn(1, bitmap.height))
            drawImage(bitmap, IntOffset((bitmap.width - source.width) / 2, (bitmap.height - source.height) / 2), source,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        }
        with(value.appearance) { badges.draw(this@draw, value.item, sparse, text, selectionMode, progress, heartScale) }
        drawContent()
    }
}
