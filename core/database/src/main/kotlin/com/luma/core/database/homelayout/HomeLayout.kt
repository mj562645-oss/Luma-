package com.luma.core.database.homelayout

import kotlinx.coroutines.flow.Flow

/** Where on the home screen an item lives. */
enum class HomeArea { PAGE, DOCK }

/**
 * One item on the home screen — for now always an app shortcut (`packageName`).
 *
 * Items are stored in reading order: [page] and [slot] (the ordinal within the page,
 * left-to-right, top-to-bottom) rather than absolute cells, so the grid can adapt its
 * column count to the device without the layout becoming invalid. The entity keeps
 * span fields for widgets and folders, which later phases add.
 */
data class HomeItem(
    val packageName: String,
    val area: HomeArea,
    val page: Int,
    val slot: Int,
)

/** The whole home arrangement the launcher renders. */
data class HomeLayoutSnapshot(
    val items: List<HomeItem> = emptyList(),
    /**
     * A layout row exists (or items do). Distinguishes "never set up — generate the
     * first-run layout" from "the user removed everything", which must stay empty.
     */
    val initialised: Boolean = false,
) {
    val isEmpty: Boolean get() = items.isEmpty()

    /** First run: no layout has ever been written, so the default one is generated. */
    val needsFirstRunLayout: Boolean get() = !initialised

    /** Pages the layout occupies; always at least one so there is a home to show. */
    val pageCount: Int get() = (items.asSequence().filter { it.area == HomeArea.PAGE }.maxOfOrNull { it.page } ?: -1) + 1

    fun pageItems(page: Int): List<HomeItem> =
        items.filter { it.area == HomeArea.PAGE && it.page == page }.sortedBy { it.slot }

    val dockItems: List<HomeItem> get() = items.filter { it.area == HomeArea.DOCK }.sortedBy { it.slot }

    companion object {
        /** Slots in the dock. The dock also hosts the drawer button, which is not an item. */
        const val DOCK_CAPACITY: Int = 5
    }
}

/**
 * Read/write access to the persisted home arrangement.
 *
 * A single [Flow] of the whole snapshot, so the grid, the dock and the drawer can never
 * disagree about what is where. Writes are whole-layout: a drag ends with one
 * [replaceAll] computed by a pure `HomeLayout` operation, never by a sequence of partial
 * mutations that could interleave.
 */
interface HomeLayoutRepository {
    /** The current arrangement, then again after every write. Empty until populated. */
    val layout: Flow<HomeLayoutSnapshot>

    suspend fun current(): HomeLayoutSnapshot

    /** Replaces every item of the default layout in one transaction. */
    suspend fun replaceAll(items: List<HomeItem>)

    /**
     * Creates the default layout row if the database has none yet, recording the grid
     * size the device is showing (informational; the grid itself is adaptive).
     */
    suspend fun ensureLayout(columns: Int, rows: Int)
}
