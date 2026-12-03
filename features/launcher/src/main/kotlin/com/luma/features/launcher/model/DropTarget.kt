package com.luma.features.launcher.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** Where a dragged home cell (an app or a folder) would land. */
sealed interface DropTarget {
    /**
     * Slot [slot] (reading order) on page [page]. [zone] says where in the cell the
     * pointer was: the outer quarters mean "insert here / after here" (reorder); the
     * centre means "drop onto whatever occupies this cell" (make or join a folder).
     */
    data class PageSlot(val page: Int, val slot: Int, val zone: CellZone = CellZone.CENTER) : DropTarget

    /** Dock position [index]; an over-full dock spills its last item onto page 0. Folders never land here. */
    data class DockSlot(val index: Int) : DropTarget

    /** The "Remove" target: the cell leaves the home screen (stays in the drawer). */
    data object Remove : DropTarget

    /** Dropped nowhere meaningful: nothing changes. */
    data object None : DropTarget
}

/** Thirds of a cell's width, by how the pointer's x falls in it (outer quarters are the edges). */
enum class CellZone { START, CENTER, END }

/**
 * The drop zones of the home screen in root (window) pixels, as measured while dragging.
 * `null` means the zone is not on screen — e.g. no Remove target before a drag starts.
 */
data class DropZones(
    val grid: Rect? = null,
    val dockSlots: Rect? = null,
    val remove: Rect? = null,
)

/**
 * Pure pointer → target resolution for the home grid drag. Given the pointer position,
 * the measured zones and the grid's shape, decides which [DropTarget] the drop means.
 * Kept free of Compose modifiers so the slot arithmetic is a unit test.
 */
object DropTargetResolver {

    /** Share of a cell's width, at each side, that counts as "between cells" rather than "on the cell". */
    private const val EDGE_FRACTION = 0.25f

    fun resolve(
        pointer: Offset,
        zones: DropZones,
        columns: Int,
        rows: Int,
        page: Int,
        dockCapacity: Int,
    ): DropTarget {
        if (zones.remove?.contains(pointer) == true) return DropTarget.Remove

        zones.dockSlots?.let { dock ->
            if (dock.contains(pointer) && dock.width > 0f && dockCapacity > 0) {
                val index = ((pointer.x - dock.left) / dock.width * dockCapacity).toInt()
                return DropTarget.DockSlot(index.coerceIn(0, dockCapacity - 1))
            }
        }

        zones.grid?.let { grid ->
            if (grid.contains(pointer) && grid.width > 0f && grid.height > 0f && columns > 0 && rows > 0) {
                val columnPosition = (pointer.x - grid.left) / grid.width * columns
                val column = columnPosition.toInt().coerceIn(0, columns - 1)
                val row = ((pointer.y - grid.top) / grid.height * rows).toInt().coerceIn(0, rows - 1)
                val inCell = columnPosition - column
                val zone = when {
                    inCell < EDGE_FRACTION -> CellZone.START
                    inCell > 1f - EDGE_FRACTION -> CellZone.END
                    else -> CellZone.CENTER
                }
                return DropTarget.PageSlot(page = page, slot = row * columns + column, zone = zone)
            }
        }

        return DropTarget.None
    }
}
