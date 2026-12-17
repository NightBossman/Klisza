package pl.nightbosman.klisza.photos

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import pl.nightbosman.klisza.viewer.ViewerTile

internal class GridViewerAnchor {
    private var coordinates: LayoutCoordinates? = null
    private var grid: LazyGridState? = null
    private var visibleTopInset: () -> Int = { 0 }

    fun update(coordinates: LayoutCoordinates, grid: LazyGridState, visibleTopInset: () -> Int = { 0 }) {
        this.coordinates = coordinates
        this.grid = grid
        this.visibleTopInset = visibleTopInset
    }

    fun tile(mediaId: String): ViewerTile? {
        val coordinates = coordinates?.takeIf { it.isAttached } ?: return null
        val info = grid?.layoutInfo ?: return null
        val item = info.visibleItemsInfo.firstOrNull { it.key == mediaId } ?: return null
        val topPad = info.beforeContentPadding.toFloat()
        val start = coordinates.localToRoot(Offset(item.offset.x.toFloat(), item.offset.y + topPad))
        val end = coordinates.localToRoot(Offset((item.offset.x + item.size.width).toFloat(),
            item.offset.y + topPad + item.size.height))
        val frame = Rect(start, end)
        val bounds = coordinates.boundsInRoot()
        val insetTop = (bounds.top + visibleTopInset().coerceAtLeast(0)).coerceAtMost(bounds.bottom)
        val visible = frame.intersect(Rect(bounds.left, insetTop, bounds.right, bounds.bottom))
        return if (visible.isEmpty) null else ViewerTile(frame, visible)
    }
}
