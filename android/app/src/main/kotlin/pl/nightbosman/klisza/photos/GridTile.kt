package pl.nightbosman.klisza.photos

import android.content.res.Resources
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.core.designsystem.LocalKliszaAnimationsEnabled
import pl.nightbosman.klisza.core.media.ThumbHashPreview
import pl.nightbosman.klisza.core.model.*
import kotlin.math.max
import kotlin.math.roundToInt

internal val TileImage = SemanticsPropertyKey<String>("TileImage")
private var SemanticsPropertyReceiver.tileImage by TileImage
internal val TileBadgeDescription = SemanticsPropertyKey<String>("TileBadges")
private var SemanticsPropertyReceiver.tileBadges by TileBadgeDescription

// Each tile observes only its own slot, so one finished image does not recompose the whole viewport.
@Stable
internal class TileImages(private val scope: CoroutineScope) {
    private val slots = ConcurrentHashMap<String, TileSlot>()
    private var wanted: List<GridMediaItem> = emptyList()
    private var previews: Job? = null
    var thumbnails: GridThumbnails? = null
    var peek: ((GridMediaItem) -> Bitmap?)? = null

    fun thumbnail(mediaId: String): Bitmap? = slots[mediaId]?.thumbnail?.asAndroidBitmap()

    fun imageBitmap(mediaId: String): ImageBitmap? = slots[mediaId]?.thumbnail

    fun openingPreview(item: GridMediaItem): Bitmap? {
        val slot = slots[item.mediaId]
        val loaded = slot?.thumbnail ?: slot?.preview(item.thumbHash)
        return loaded?.asAndroidBitmap() ?: peek?.invoke(item) ?: ThumbHashPreview.cached(item.thumbHash)
    }

    fun publish(request: ThumbnailRequest, bitmap: Bitmap?) {
        val slot = slots[request.mediaId] ?: return
        if (bitmap != null && request.matches(slot.item)) slot.offerThumbnail(bitmap.asImageBitmap())
    }

    private var wantedVersion = 0L

    fun requestPreviews(items: List<GridMediaItem>) {
        wanted = items
        wantedVersion++
        if (previews?.isActive == true) return
        previews = scope.launch {
            var cursor = 0
            var cursorVersion = -1L
            while (true) {
                val version = wantedVersion
                val list = wanted
                if (version != cursorVersion) {
                    cursorVersion = version
                    cursor = 0
                }
                val batch = ArrayList<Pair<TileSlot, ByteArray>>(3)
                while (cursor < list.size && batch.size < 3) {
                    val item = list[cursor++]
                    val hash = item.thumbHash ?: continue
                    val slot = slots[item.mediaId] ?: continue
                    if (slot.thumbnail == null && slot.needs(hash)) {
                        batch.add(slot to hash)
                    }
                }
                if (batch.isEmpty()) {
                    if (wantedVersion == version) break else continue
                }
                if (batch.size == 1) {
                    val (slot, hash) = batch[0]
                    slot.offerPreview(hash, ThumbHashPreview.load(hash))
                } else {
                    coroutineScope {
                        batch.map { (slot, hash) ->
                            async { slot to (hash to ThumbHashPreview.load(hash)) }
                        }.awaitAll().forEach { (slot, decoded) -> slot.offerPreview(decoded.first, decoded.second) }
                    }
                }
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
    var thumbnail by mutableStateOf<ImageBitmap?>(
        (images.thumbnails?.loaded(item) ?: images.peek?.invoke(item))?.asImageBitmap()
    )
        private set
    private var preview by mutableStateOf<Pair<ByteArray, ImageBitmap?>?>(
        item.thumbHash?.let { hash -> ThumbHashPreview.cached(hash)?.let { hash to it.asImageBitmap() } }
    )

    fun offerThumbnail(bitmap: ImageBitmap?) {
        if (thumbnail !== bitmap) thumbnail = bitmap
    }

    fun needs(hash: ByteArray) = preview?.first?.contentEquals(hash) != true

    fun preview(hash: ByteArray?): ImageBitmap? {
        if (hash == null) return null
        val current = preview
        return if (current != null && current.first.contentEquals(hash)) current.second
            else ThumbHashPreview.cached(hash)?.asImageBitmap()
    }

    fun openingPreview(): Bitmap? = images.openingPreview(item)

    fun offerPreview(hash: ByteArray, bitmap: Bitmap?) {
        preview = hash to bitmap?.asImageBitmap()
    }

    override fun onRemembered() = images.register(this)
    // Deactivated items wait in reuse pools; they must not keep bitmaps alive there.
    override fun onForgotten() {
        images.unregister(this); thumbnail = null; preview = null
    }
    override fun onAbandoned() = Unit
}

// Compose reads tile semantics when a node attaches, so the description avoids String.format and caches days.
@Stable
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
    private var cachedZone: ZoneId? = null
    private var dayStartMs = 0L
    private var dayEndMs = 0L
    private var cachedDayLabel = ""

    private fun formatDay(takenAt: Long): String {
        val zone = ZoneId.systemDefault()
        if (zone == cachedZone && takenAt >= dayStartMs && takenAt < dayEndMs) return cachedDayLabel
        val zoned = Instant.ofEpochMilli(takenAt).atZone(zone)
        val localDay = zoned.toLocalDate()
        cachedZone = zone
        dayStartMs = localDay.atStartOfDay(zone).toInstant().toEpochMilli()
        dayEndMs = localDay.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return date.format(zoned).also { cachedDayLabel = it }
    }

    fun describe(item: GridMediaItem): String {
        val sb = StringBuilder(64)
        sb.append(template.replace("%1\$s", if (item.mediaType == MediaType.VIDEO) video else image)
            .replace("%2\$s", item.displayName))
        if (item.mediaType == MediaType.VIDEO) item.durationMs?.let { sb.append(", ").append(mediaDuration(it)) }
        sb.append(", ").append(item.takenAt?.let(::formatDay) ?: undated)
        special[item.typeBadge()]?.let { sb.append(", ").append(it) }
        if (item.isFavorite) sb.append(", ").append(favorite)
        if (item.isOnPc) sb.append(", ").append(pc)
        return sb.toString()
    }
}

// Holds grid selection and highlight state so per-tile derived reads recompose only changed tiles.
@Stable
internal class GridTileSelection {
    var selected by mutableStateOf(emptySet<String>())
    var highlighted by mutableStateOf<String?>(null)
    var highlightAlpha by mutableFloatStateOf(1f)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GridTile(item: GridMediaItem, images: TileImages, background: Color, labels: TileLabels,
    badges: TileBadges, selection: GridTileSelection, sparse: Boolean = false,
    onSelect: ((String) -> Unit)? = null, onOpen: ((GridMediaItem, Bitmap?) -> Unit)? = null) {
    val selected by remember(selection, item.mediaId) { derivedStateOf { item.mediaId in selection.selected } }
    val slot = remember(item.mediaId, item.volumeName, item.mediaStoreId, item.path, item.generationModified,
        item.modifiedAtMs, item.sizeBytes, item.mediaType) { TileSlot(images, item) }
    val animations = LocalKliszaAnimationsEnabled.current
    val motion = MaterialTheme.motionScheme
    val initialSelection = remember(item.mediaId) { selected }
    var hasAnimatedSelection by remember(item.mediaId) { mutableStateOf(false) }
    val readProgress: () -> Float = if (hasAnimatedSelection || selected != initialSelection) {
        val anim = remember(item.mediaId) { Animatable(if (initialSelection) 1f else 0f) }
        LaunchedEffect(selected, animations) {
            hasAnimatedSelection = true
            val target = if (selected) 1f else 0f
            if (animations) anim.animateTo(target, motion.defaultSpatialSpec()) else anim.snapTo(target)
        }
        remember(anim) { { anim.value.coerceIn(0f, 1f) } }
    } else if (selected) ConstantOne else ConstantZero
    var wasFavorite by remember(item.mediaId) { mutableStateOf(item.isFavorite) }
    val readHeartScale: () -> Float = if (item.isFavorite && !wasFavorite) {
        val heart = remember(item.mediaId) { Animatable(1f) }
        LaunchedEffect(animations) {
            if (animations) {
                heart.animateTo(1.2f, motion.fastSpatialSpec())
                heart.animateTo(1f, motion.fastSpatialSpec())
            } else heart.snapTo(1f)
            wasFavorite = true
        }
        remember(heart) { { heart.value } }
    } else {
        if (!item.isFavorite && wasFavorite) SideEffect { wasFavorite = false }
        ConstantOne
    }
    val text = remember(badges, item.typeBadge(), item.durationMs, item.mediaType) { badges.text(item) }
    val selectionLayer = if (hasAnimatedSelection || selected) Modifier.graphicsLayer {
        val p = readProgress()
        if (p > 0f) {
            scaleX = 1f - .12f * p; scaleY = scaleX
            shape = RoundedCornerShape(12.dp * p); clip = true
        } else {
            scaleX = 1f; scaleY = 1f; clip = false
        }
    } else Modifier
    Spacer(Modifier.fillMaxWidth().aspectRatio(1f).then(selectionLayer)
        .then(TileElement(item, slot, background, labels, badges, text, sparse, selection, readProgress, readHeartScale, onSelect, onOpen)))
}

private val ConstantZero: () -> Float = { 0f }
private val ConstantOne: () -> Float = { 1f }

private data class TileElement(val item: GridMediaItem, val slot: TileSlot,
    val background: Color, val labels: TileLabels, val badges: TileBadges, val text: TextLayoutResult?,
    val sparse: Boolean, val selection: GridTileSelection, val readProgress: () -> Float,
    val readHeartScale: () -> Float, val onSelect: ((String) -> Unit)?,
    val onOpen: ((GridMediaItem, Bitmap?) -> Unit)?) : ModifierNodeElement<TileNode>() {
    override fun create() = TileNode(this)
    override fun update(node: TileNode) = node.update(this)
}

private class TileNode(var value: TileElement) : Modifier.Node(), DrawModifierNode, SemanticsModifierNode, ObserverModifierNode {
    private var description: String? = null
    private var selectionMode = false
    private var isSelected = false
    private var isHighlighted = false
    private var slotThumbnail: ImageBitmap? = null
    private var slotPreview: ImageBitmap? = null

    override fun onAttach() {
        observeState(notify = false)
    }

    override fun onObservedReadsChanged() {
        observeState(notify = true)
    }

    private fun observeState(notify: Boolean) {
        var nextMode = false
        var nextSelected = false
        var nextHighlighted = false
        var nextThumb: ImageBitmap? = null
        var nextPreview: ImageBitmap? = null
        observeReads {
            val chosen = value.selection.selected
            nextMode = chosen.isNotEmpty()
            nextSelected = value.item.mediaId in chosen
            nextHighlighted = value.selection.highlighted == value.item.mediaId
            nextThumb = value.slot.thumbnail
            nextPreview = if (nextThumb == null) value.slot.preview(value.item.thumbHash) else null
        }
        val changedSelection = selectionMode != nextMode || isSelected != nextSelected
        val changedHighlight = isHighlighted != nextHighlighted
        val changedImage = slotThumbnail !== nextThumb || slotPreview !== nextPreview
        selectionMode = nextMode
        isSelected = nextSelected
        isHighlighted = nextHighlighted
        slotThumbnail = nextThumb
        slotPreview = nextPreview
        if (notify) {
            if (changedSelection || changedHighlight || changedImage) invalidateDraw()
            if (changedSelection || changedImage) invalidateSemantics()
        }
    }

    fun update(next: TileElement) {
        val described = value.item != next.item || value.labels !== next.labels
        if (described) description = null
        val reobserve = value.selection !== next.selection || value.slot !== next.slot ||
            value.item.mediaId != next.item.mediaId || value.item.thumbHash !== next.item.thumbHash
        val semantic = described || value.slot !== next.slot || value.sparse != next.sparse ||
            value.onSelect !== next.onSelect || value.onOpen !== next.onOpen
        val redraw = value.item != next.item || value.slot !== next.slot || value.background != next.background ||
            value.badges !== next.badges || value.text != next.text || value.sparse != next.sparse ||
            value.readProgress !== next.readProgress || value.readHeartScale !== next.readHeartScale
        value = next
        if (reobserve && isAttached) observeState(notify = true)
        if (semantic) invalidateSemantics()
        if (redraw) invalidateDraw()
    }

    override fun SemanticsPropertyReceiver.applySemantics() {
        val item = value.item
        testTag = "tile_${item.mediaId}"
        contentDescription = description ?: value.labels.describe(item).also { description = it }
        val thumb = slotThumbnail
        val image = thumb ?: slotPreview
        when {
            image == null -> Unit
            image === thumb -> tileImage = "thumbnail"
            else -> tileImage = "thumbhash"
        }
        tileBadges = listOfNotNull(item.typeBadge(value.sparse)?.name,
            "FAVORITE".takeIf { item.isFavorite }, "ON_PC".takeIf { item.isOnPc }).joinToString(",")
        if (selectionMode) {
            selected = isSelected
            value.onSelect?.let { toggle -> onClick { toggle(item.mediaId); true } }
        } else {
            value.onOpen?.let { open ->
                onClick {
                    open(item, value.slot.openingPreview())
                    true
                }
            }
        }
        if (value.onSelect != null) onLongClick(value.labels.select) { value.onSelect?.invoke(item.mediaId); true }
    }

    override fun ContentDrawScope.draw() {
        drawRect(value.background)
        val image = slotThumbnail ?: slotPreview
        image?.let { bitmap ->
            val scale = max(size.width / bitmap.width, size.height / bitmap.height)
            val source = IntSize((size.width / scale).roundToInt().coerceIn(1, bitmap.width),
                (size.height / scale).roundToInt().coerceIn(1, bitmap.height))
            drawImage(bitmap, IntOffset((bitmap.width - source.width) / 2, (bitmap.height - source.height) / 2), source,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        }
        value.badges.draw(this, value.item, value.sparse, value.text, selectionMode, value.readProgress(), value.readHeartScale())
        if (isHighlighted) {
            val alpha = value.selection.highlightAlpha.coerceIn(0f, 1f)
            if (alpha > 0f) {
                val inset = 2.dp.toPx()
                drawRect(Color.Black.copy(alpha = alpha), style = Stroke(6.dp.toPx()))
                drawRect(Color.White.copy(alpha = alpha), Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset),
                    style = Stroke(2.dp.toPx()))
            }
        }
        drawContent()
    }
}
