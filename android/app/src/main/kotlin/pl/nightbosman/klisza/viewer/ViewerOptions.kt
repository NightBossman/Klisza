package pl.nightbosman.klisza.viewer

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.nightbosman.klisza.MainActivity
import pl.nightbosman.klisza.R
import pl.nightbosman.klisza.albums.inPrivateAlbum
import pl.nightbosman.klisza.albums.privateShareUri
import pl.nightbosman.klisza.core.designsystem.KliszaIconSizes
import pl.nightbosman.klisza.core.designsystem.KliszaSpacing
import pl.nightbosman.klisza.core.designsystem.rememberKliszaFlingBehavior
import pl.nightbosman.klisza.core.designsystem.icons.Copy
import pl.nightbosman.klisza.core.designsystem.icons.FolderPlus
import pl.nightbosman.klisza.core.designsystem.icons.FolderInput
import pl.nightbosman.klisza.core.designsystem.icons.Image
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons
import pl.nightbosman.klisza.core.designsystem.icons.Pencil
import pl.nightbosman.klisza.core.designsystem.icons.Share2
import pl.nightbosman.klisza.core.designsystem.icons.SquareArrowOutUpRight
import pl.nightbosman.klisza.core.designsystem.icons.Stamp
import pl.nightbosman.klisza.core.designsystem.icons.Wallpaper
import pl.nightbosman.klisza.core.designsystem.polishStringResource as stringResource
import pl.nightbosman.klisza.core.model.GridMediaItem
import pl.nightbosman.klisza.core.model.MediaType

internal enum class ViewerAction(val label: Int, val failure: Int) {
    WALLPAPER(R.string.viewer_wallpaper, R.string.viewer_wallpaper_unavailable),
    COPY(R.string.viewer_copy, R.string.viewer_copy_unavailable),
    SHARE(R.string.viewer_share, R.string.viewer_share_unavailable),
    OPEN_WITH(R.string.viewer_open_with, R.string.viewer_open_with_unavailable),
}

@Composable
internal fun ViewerOptionsContent(type: MediaType,
    onWatermark: (() -> Unit)?, onAddToAlbum: (() -> Unit)? = null, onSetCover: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null, fromPrivate: Boolean = false, systemActions: Boolean = true,
    onAction: (ViewerAction) -> Unit) {
    ViewerSheetBody(null) {
        if (onAddToAlbum != null) ViewerOption(if (fromPrivate) R.string.private_take_out else R.string.add_to_album,
            if (fromPrivate) KliszaIcons.FolderInput else KliszaIcons.FolderPlus, onAddToAlbum)
        if (onSetCover != null) ViewerOption(R.string.viewer_set_album_cover, KliszaIcons.Image, onSetCover)
        if (onRename != null) ViewerOption(R.string.rename_action, KliszaIcons.Pencil, onRename)
        if (systemActions && type == MediaType.IMAGE) ViewerOption(ViewerAction.WALLPAPER.label, KliszaIcons.Wallpaper) {
            onAction(ViewerAction.WALLPAPER)
        }
        if (type == MediaType.IMAGE && onWatermark != null) ViewerOption(R.string.watermark, KliszaIcons.Stamp, onWatermark)
        // A clip outlives the Private lock, so private items are only shared on purpose.
        if (systemActions && type == MediaType.IMAGE && !fromPrivate) ViewerOption(ViewerAction.COPY.label, KliszaIcons.Copy) {
            onAction(ViewerAction.COPY)
        }
        if (systemActions) {
            ViewerOption(ViewerAction.SHARE.label, KliszaIcons.Share2) { onAction(ViewerAction.SHARE) }
            ViewerOption(ViewerAction.OPEN_WITH.label, KliszaIcons.SquareArrowOutUpRight) { onAction(ViewerAction.OPEN_WITH) }
        }
    }
}

@Composable
internal fun ViewerSheetBody(title: Int?, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState(), flingBehavior = rememberKliszaFlingBehavior())
        .padding(bottom = KliszaSpacing.screen)) {
        if (title != null) Text(stringResource(title), Modifier.padding(horizontal = KliszaSpacing.screen)
            .padding(bottom = KliszaSpacing.unit).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        content()
    }
}

@Composable
private fun ViewerOption(label: Int, icon: ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = KliszaSpacing.touchTarget)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = KliszaSpacing.screen, vertical = KliszaSpacing.unit),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KliszaSpacing.screen)) {
        Icon(icon, null, Modifier.size(KliszaIconSizes.action))
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
    }
}

internal fun viewerMediaIntent(action: ViewerAction, uri: Uri, mime: String): Intent {
    val intent = when (action) {
        ViewerAction.SHARE -> Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
        ViewerAction.OPEN_WITH -> Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
        ViewerAction.WALLPAPER -> error("Wallpaper requires the platform crop activity")
        ViewerAction.COPY -> error("Copying goes to the clipboard")
    }
    return intent.withMediaReadAccess(uri)
}

private fun Intent.withMediaReadAccess(uri: Uri): Intent =
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = ClipData.newRawUri(null, uri) }

internal fun multiShareMimeType(types: Collection<MediaType>): String = when {
    types.isEmpty() -> "*/*"
    types.all { it == MediaType.IMAGE } -> "image/*"
    types.all { it == MediaType.VIDEO } -> "video/*"
    else -> "*/*"
}

internal fun viewerMultiShareIntent(uris: List<Uri>, types: Collection<MediaType>, singleMime: String? = null): Intent? {
    if (uris.isEmpty()) return null
    if (uris.size == 1) {
        val mime = singleMime?.takeUnless { it.isBlank() || it == "application/octet-stream" }
            ?: if (types.firstOrNull() == MediaType.VIDEO) "video/*" else "image/*"
        return viewerMediaIntent(ViewerAction.SHARE, uris[0], mime)
    }
    val clip = ClipData.newRawUri(null, uris[0]).apply {
        for (index in 1 until uris.size) addItem(ClipData.Item(uris[index]))
    }
    return Intent(Intent.ACTION_SEND_MULTIPLE)
        .setType(multiShareMimeType(types))
        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        .apply { clipData = clip }
}

internal suspend fun launchMultiShareAsync(context: Context, items: List<GridMediaItem>,
    uriFor: (GridMediaItem) -> Uri): Boolean {
    if (items.size == 1) {
        val single = items[0]
        if (single.inPrivateAlbum) return false
        return launchViewerActionAsync(context, single, uriFor(single), ViewerAction.SHARE)
    }
    return try {
        val chooser = withContext(Dispatchers.IO) {
            val uris = ArrayList<Uri>(items.size)
            val types = ArrayList<MediaType>(items.size)
            var firstMime: String? = null
            for (item in items) {
                if (item.inPrivateAlbum) continue
                val uri = uriFor(item)
                if (uri.scheme != "content") continue
                if (firstMime == null) firstMime = item.mimeType
                uris.add(uri)
                types.add(item.mediaType)
            }
            viewerMultiShareIntent(uris, types, firstMime)?.let { Intent.createChooser(it, null) }
        } ?: return false
        withContext(Dispatchers.Main.immediate) { context.startActivity(chooser) }
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }
}

internal suspend fun launchViewerActionAsync(context: Context, item: GridMediaItem, sourceUri: Uri, action: ViewerAction): Boolean {
    return try {
        val prepared = withContext(Dispatchers.IO) {
            val uri = item.privateShareUri(context) ?: sourceUri
            if (uri.scheme != "content") return@withContext null
            if (action == ViewerAction.COPY) {
                return@withContext if (copyToClipboard(context, item, uri)) Intent() else null
            }
            when (action) {
                ViewerAction.WALLPAPER -> WallpaperManager.getInstance(context).getCropAndSetWallpaperIntent(uri)
                    .withMediaReadAccess(uri)
                ViewerAction.COPY -> null
                ViewerAction.SHARE, ViewerAction.OPEN_WITH -> {
                    val mime = item.mimeType.takeUnless { it.isBlank() || it == "application/octet-stream" }
                        ?: if (item.mediaType == MediaType.IMAGE) "image/*" else "video/*"
                    val title = if (action == ViewerAction.OPEN_WITH) context.getString(action.label) else null
                    Intent.createChooser(viewerMediaIntent(action, uri, mime), title).apply {
                        if (action == ViewerAction.OPEN_WITH) {
                            putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, MainActivity::class.java)))
                        }
                    }
                }
            }
        } ?: return false
        if (action == ViewerAction.COPY) return true
        withContext(Dispatchers.Main.immediate) { context.startActivity(prepared) }
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }
}

/** The clipboard keeps the content URI after Klisza closes; the system grants read access to the app that pastes. */
private fun copyToClipboard(context: Context, item: GridMediaItem, uri: Uri): Boolean {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
    val mime = item.mimeType.takeUnless { it.isBlank() || it == "application/octet-stream" } ?: "image/*"
    clipboard.setPrimaryClip(ClipData(ClipDescription(item.displayName, arrayOf(mime)), ClipData.Item(uri)))
    return true
}
