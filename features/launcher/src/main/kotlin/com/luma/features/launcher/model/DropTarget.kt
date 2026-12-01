package com.luma.features.launcher.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** Where a dragged home item would land. */
sealed interface DropTarget {
    /** Slot [slot] (reading order) on page [page]. */
    data class PageSlot(val page: Int, val slot: Int) : DropTarget

    /** Dock position [index]; an over-full dock spills its last item onto page 0. */
    data class DockSlot(val index: Int) : DropTarget

    /** The "Remove" target: the item leaves the home screen (stays in the drawer). */
    data object Remove : DropTarget

    /** Dropped nowhere meaningful: nothing changes. */
    data object None : DropTarget
}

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
                val column = ((pointer.x - grid.left) / grid.width * columns).toInt().coerceIn(0, columns - 1)
                val row = ((pointer.y - grid.top) / grid.height * rows).toInt().coerceIn(0, rows - 1)
                return DropTarget.PageSlot(page = page, slot = row * columns + column)
            }
        }

        return DropTarget.None
    }
}
