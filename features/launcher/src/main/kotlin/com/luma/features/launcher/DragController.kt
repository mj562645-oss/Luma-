package com.luma.features.launcher

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.luma.core.database.homelayout.HomeArrangement
import com.luma.core.database.homelayout.HomeKey
import com.luma.features.launcher.model.DropTarget
import com.luma.features.launcher.model.DropTargetResolver
import com.luma.features.launcher.model.DropZones
import com.luma.features.launcher.model.HomeLayoutOps

/** The cell being dragged (an app or a folder) and where the finger is, in root pixels. */
internal class DragState(val key: HomeKey, val pointer: Offset)

/**
 * Holds the state of one long-press drag so the gesture handlers can stay keyed on a
 * stable object: a drag changes [current] many times a second, and a handler that was
 * re-created on every recomposition would be cancelled mid-gesture.
 *
 * The screen refreshes the plain fields (layout, zones, grid shape, callback) every
 * composition and from layout callbacks; the gesture code reads them when it needs them.
 */
internal class DragController {
    var current: DragState? by mutableStateOf(null)
        private set

    var layout: HomeArrangement = HomeArrangement.EMPTY
    var onLayoutChange: ((HomeArrangement) -> Unit)? = null

    var gridZone: Rect? = null
    var dockZone: Rect? = null
    var removeZone: Rect? = null

    var columns: Int = 4
    var rows: Int = 4
    var page: Int = 0
    var pageCapacity: Int = 16
    var dockCapacity: Int = 5

    fun start(key: HomeKey, pointer: Offset) {
        current = DragState(key, pointer)
    }

    fun moveBy(delta: Offset) {
        val state = current ?: return
        current = DragState(state.key, state.pointer + delta)
    }

    /** Resolves the drop, applies it through [HomeLayoutOps], persists. */
    fun drop() {
        val state = current ?: return
        val target = DropTargetResolver.resolve(
            pointer = state.pointer,
            zones = DropZones(grid = gridZone, dockSlots = dockZone, remove = removeZone),
            columns = columns,
            rows = rows,
            page = page,
            dockCapacity = dockCapacity,
        )
        if (target != DropTarget.None) {
            val next = HomeLayoutOps.move(layout, state.key, target, pageCapacity, dockCapacity)
            if (next != layout) onLayoutChange?.invoke(next)
        }
        finish()
    }

    fun cancel() = finish()

    private fun finish() {
        current = null
        removeZone = null
    }
}
