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

    fun update(coordinates: LayoutCoordinates, grid: LazyGridState) {
        this.coordinates = coordinates
        this.grid = grid
    }

    fun tile(mediaId: String): ViewerTile? {
        val coordinates = coordinates?.takeIf { it.isAttached } ?: return null
        val item = grid?.layoutInfo?.visibleItemsInfo?.firstOrNull { it.key == mediaId } ?: return null
        val start = coordinates.localToRoot(Offset(item.offset.x.toFloat(), item.offset.y.toFloat()))
        val end = coordinates.localToRoot(Offset((item.offset.x + item.size.width).toFloat(),
            (item.offset.y + item.size.height).toFloat()))
        val frame = Rect(start, end)
        val visible = frame.intersect(coordinates.boundsInRoot())
        return if (visible.isEmpty) null else ViewerTile(frame, visible)
    }
}
