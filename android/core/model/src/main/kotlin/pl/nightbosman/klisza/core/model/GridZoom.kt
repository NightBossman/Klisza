package pl.nightbosman.klisza.core.model

import kotlin.math.roundToInt

object GridZoom {
    fun target(density: GridDensity, scale: Float): GridDensity? {
        if (!scale.isFinite() || scale <= 0f) return null
        val step = when { scale <= .8f -> 1; scale >= 1.25f -> -1; else -> return null }
        return GridDensity.entries.getOrNull(density.ordinal + step)
    }

    fun reflow(index: Int, columns: Int, width: Int, gap: Int, x: Float, y: Float,
        fractionY: Float, alignColumn: Boolean = true): GridReflow {
        require(index >= 0 && columns > 0 && width > gap * (columns - 1) && gap >= 0)
        val available = width - gap * (columns - 1)
        val base = available / columns
        val remainder = available % columns
        val column = if (alignColumn) (0 until columns).lastOrNull { it * (base + gap) + minOf(it, remainder) <= x } ?: 0
            else index % columns
        val edge = base + if (column < remainder) 1 else 0
        val leadingSlots = if (alignColumn) Math.floorMod(column - index % columns, columns) else 0
        return GridReflow(leadingSlots, index + leadingSlots, (fractionY.coerceIn(0f, 1f) * edge - y).roundToInt(), edge)
    }
}

data class GridReflow(val leadingSlots: Int, val scrollIndex: Int, val scrollOffset: Int, val edge: Int)
