package com.luma.core.database.homelayout

import kotlinx.coroutines.flow.Flow

/** Where on the home screen an item lives. */
enum class HomeArea { PAGE, DOCK }

/**
 * One item on the home screen — an app shortcut (`packageName`) on a page or in the dock.
 * Apps that live inside a [HomeFolder] are not items; they are the folder's members.
 *
 * Items are stored in reading order: [page] and [slot] (the ordinal within the page,
 * left-to-right, top-to-bottom) rather than absolute cells, so the grid can adapt its
 * column count to the device without the layout becoming invalid.
 */
data class HomeItem(
    val packageName: String,
    val area: HomeArea,
    val page: Int,
    val slot: Int,
)

/**
 * A folder occupies one page slot and holds [members] (package names, display order).
 * Folders live on pages only — a dock slot is a one-tap app, not a second tap.
 * [label] is `null` until the user names it; the UI then shows "Folder".
 */
data class HomeFolder(
    val id: String,
    val label: String?,
    val area: HomeArea,
    val page: Int,
    val slot: Int,
    val members: List<String>,
)

/** The identity of anything that sits in a home cell and can therefore be dragged. */
sealed interface HomeKey {
    data class App(val packageName: String) : HomeKey
    data class Folder(val id: String) : HomeKey
}

/** One cell of a page or the dock, in reading order — what the grid draws. */
sealed interface HomeCell {
    val key: HomeKey
    val area: HomeArea
    val page: Int
    val slot: Int

    data class App(val item: HomeItem) : HomeCell {
        override val key: HomeKey get() = HomeKey.App(item.packageName)
        override val area: HomeArea get() = item.area
        override val page: Int get() = item.page
        override val slot: Int get() = item.slot
    }

    data class Folder(val folder: HomeFolder) : HomeCell {
        override val key: HomeKey get() = HomeKey.Folder(folder.id)
        override val area: HomeArea get() = folder.area
        override val page: Int get() = folder.page
        override val slot: Int get() = folder.slot
    }
}

/** Items plus folders: what a whole-layout write carries and what the pure layout ops return. */
data class HomeArrangement(
    val items: List<HomeItem> = emptyList(),
    val folders: List<HomeFolder> = emptyList(),
) {
    val isEmpty: Boolean get() = items.isEmpty() && folders.isEmpty()

    /** The folder with this id, if any. */
    fun folder(id: String): HomeFolder? = folders.firstOrNull { it.id == id }

    /** Whether [key] is a cell here (an app inside a folder is not — it is a member). */
    fun contains(key: HomeKey): Boolean = when (key) {
        is HomeKey.App -> items.any { it.packageName == key.packageName }
        is HomeKey.Folder -> folders.any { it.id == key.id }
    }

    private val pageCells: List<HomeCell> by lazy {
        val cells = items.filter { it.area == HomeArea.PAGE }.map { HomeCell.App(it) } + folders.map { HomeCell.Folder(it) }
        cells.sortedWith(compareBy({ it.page }, { it.slot }))
    }

    /** Every cell on [page] in reading order. Bad data (two things in one slot) counts once. */
    fun pageCells(page: Int): List<HomeCell> {
        val seen = HashSet<Int>()
        return pageCells.filter { it.page == page && seen.add(it.slot) }
    }

    /** The cell at a page position, if any — what a drag's centre-drop lands on. */
    fun cellAt(page: Int, slot: Int): HomeCell? = pageCells(page).firstOrNull { it.slot == slot }

    /** Every package on Home, on a cell or inside a folder. */
    val packages: Set<String> get() = items.map { it.packageName }.toSet() + folders.flatMap { it.members }

    companion object {
        val EMPTY = HomeArrangement()
    }
}

/** The whole home arrangement the launcher renders. */
data class HomeLayoutSnapshot(
    val items: List<HomeItem> = emptyList(),
    val folders: List<HomeFolder> = emptyList(),
    /**
     * A layout row exists (or items do). Distinguishes "never set up — generate the
     * first-run layout" from "the user removed everything", which must stay empty.
     */
    val initialised: Boolean = false,
) {
    val isEmpty: Boolean get() = items.isEmpty() && folders.isEmpty()

    /** First run: no layout has ever been written, so the default one is generated. */
    val needsFirstRunLayout: Boolean get() = !initialised

    /** Pages the pager must show. An empty home still shows one (empty) page, never zero. */
    val pageCount: Int get() = ((allCells.filter { it.area == HomeArea.PAGE }.maxOfOrNull { it.page } ?: -1) + 1).coerceAtLeast(1)

    /** Apps on [page] (folders excluded). */
    fun pageItems(page: Int): List<HomeItem> =
        items.filter { it.area == HomeArea.PAGE && it.page == page }.sortedBy { it.slot }

    /** Every cell on [page] in reading order. Bad data (two things in one slot) draws once. */
    fun pageCells(page: Int): List<HomeCell> {
        val cells = allCells.filter { it.area == HomeArea.PAGE && it.page == page }.sortedBy { it.slot }
        val seen = HashSet<Int>()
        return cells.filter { seen.add(it.slot) }
    }

    /** The cell at a page position, if any. */
    fun cellAt(page: Int, slot: Int): HomeCell? = pageCells(page).firstOrNull { it.slot == slot }

    /** The folder with this id, if any. */
    fun folder(id: String): HomeFolder? = folders.firstOrNull { it.id == id }

    val dockItems: List<HomeItem> get() = items.filter { it.area == HomeArea.DOCK }.sortedBy { it.slot }

    val dockCells: List<HomeCell> get() = dockItems.map { HomeCell.App(it) }

    /** The arrangement as the layout ops and the repository see it. */
    val arrangement: HomeArrangement get() = HomeArrangement(items, folders)

    private val allCells: List<HomeCell> get() = items.map { HomeCell.App(it) } + folders.map { HomeCell.Folder(it) }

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

    /** Replaces everything (items and folders) of the default layout in one transaction. */
    suspend fun replaceAll(arrangement: HomeArrangement)

    /**
     * Creates the default layout row if the database has none yet, recording the grid
     * size the device is showing (informational; the grid itself is adaptive).
     */
    suspend fun ensureLayout(columns: Int, rows: Int)
}
