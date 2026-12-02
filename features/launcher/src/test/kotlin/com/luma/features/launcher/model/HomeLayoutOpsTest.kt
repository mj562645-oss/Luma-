package com.luma.features.launcher.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.luma.core.database.homelayout.HomeArea
import com.luma.core.database.homelayout.HomeArrangement
import com.luma.core.database.homelayout.HomeCell
import com.luma.core.database.homelayout.HomeFolder
import com.luma.core.database.homelayout.HomeItem
import com.luma.core.database.homelayout.HomeKey
import com.luma.core.database.homelayout.HomeLayoutDefaults
import com.luma.core.database.homelayout.HomeLayoutSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private fun page(pkg: String, page: Int, slot: Int) = HomeItem(pkg, HomeArea.PAGE, page, slot)
private fun dock(pkg: String, slot: Int) = HomeItem(pkg, HomeArea.DOCK, 0, slot)
private fun folder(id: String, page: Int, slot: Int, vararg members: String, label: String? = null) =
    HomeFolder(id, label, HomeArea.PAGE, page, slot, members.toList())

/** 2 pages × 2 slots: [a b / c d], dock [x y]. */
private fun fixture(): HomeArrangement = HomeArrangement(
    listOf(page("a", 0, 0), page("b", 0, 1), page("c", 1, 0), page("d", 1, 1), dock("x", 0), dock("y", 1)),
)

private fun HomeArrangement.pagePackages(page: Int): List<String> =
    HomeLayoutSnapshot(items).pageItems(page).map { it.packageName }

private fun HomeArrangement.dockPackages(): List<String> =
    items.filter { it.area == HomeArea.DOCK }.sortedBy { it.slot }.map { it.packageName }

/** Cells of [page] in reading order as readable strings: `a` for an app, `F(b,a)` for a folder. */
private fun HomeArrangement.cellsOn(page: Int): List<String> =
    HomeLayoutSnapshot(items, folders).pageCells(page).map { cell ->
        when (cell) {
            is HomeCell.App -> cell.item.packageName
            is HomeCell.Folder -> "F(${cell.folder.members.joinToString(",")})"
        }
    }

private fun HomeArrangement.app(p: String) = HomeKey.App(p)
private fun HomeArrangement.folderKey(id: String) = HomeKey.Folder(id)
private fun HomeArrangement.theFolder(): HomeFolder = folders.single()

class HomeLayoutOpsTest {

    private val capacity = 2
    private val dockCapacity = 2

    /** Insert-before semantics: what a drop on the left quarter of an occupied cell means. */
    private fun before(page: Int, slot: Int) = DropTarget.PageSlot(page, slot, CellZone.START)

    @Test
    fun `no-op targets leave the layout untouched`() {
        val layout = fixture()
        assertEquals(layout, HomeLayoutOps.move(layout, layout.app("a"), DropTarget.None, capacity, dockCapacity))
        assertEquals(layout, HomeLayoutOps.move(layout, layout.app("zzz"), DropTarget.PageSlot(0, 0), capacity, dockCapacity))
        assertEquals(layout, HomeLayoutOps.remove(layout, layout.app("zzz")))
        assertEquals(layout, HomeLayoutOps.remove(layout, HomeKey.Folder("nope")))
    }

    @Test
    fun `reorder within a page swaps reading order`() {
        val moved = HomeLayoutOps.move(fixture(), fixture().app("a"), before(0, 1), capacity, dockCapacity)

        assertEquals(listOf("b", "a"), moved.pagePackages(0))
        assertEquals(listOf(0, 1), HomeLayoutSnapshot(moved.items).pageItems(0).map { it.slot })
        // Everything else stays put.
        assertEquals(listOf("c", "d"), moved.pagePackages(1))
        assertEquals(listOf("x", "y"), moved.dockPackages())
    }

    @Test
    fun `the right edge of a cell inserts after it`() {
        // Dropping a on the right quarter of its own cell moves it after b.
        val moved = HomeLayoutOps.move(fixture(), fixture().app("a"), DropTarget.PageSlot(0, 0, CellZone.END), capacity, dockCapacity)
        assertEquals(listOf("b", "a"), moved.pagePackages(0))
    }

    @Test
    fun `dropping onto a full page pushes the last item onto the next page`() {
        // Move d (page 1) to page 0 slot 1 → page 0 [a, d], b overflows to page 1 front → [b, c]
        val moved = HomeLayoutOps.move(fixture(), fixture().app("d"), before(0, 1), capacity, dockCapacity)

        assertEquals(listOf("a", "d"), moved.pagePackages(0))
        assertEquals(listOf("b", "c"), moved.pagePackages(1))
    }

    @Test
    fun `dropping on the last cell of a full page pushes the previous last item to the next page`() {
        val moved = HomeLayoutOps.move(fixture(), fixture().app("a"), before(1, 1), capacity, dockCapacity)

        assertEquals(listOf("b"), moved.pagePackages(0))
        assertEquals(listOf("c", "a"), moved.pagePackages(1))
        assertEquals(listOf("d"), moved.pagePackages(2))
    }

    @Test
    fun `a slot past the end is clamped and the dropped item itself overflows a full page`() {
        // Only reachable programmatically (the grid never offers such a cell): appending to
        // a full page must never evict an existing item, so the newcomer flows to a new page.
        val moved = HomeLayoutOps.move(fixture(), fixture().app("a"), DropTarget.PageSlot(1, 9), capacity, dockCapacity)

        assertEquals(listOf("b"), moved.pagePackages(0))
        assertEquals(listOf("c", "d"), moved.pagePackages(1))
        assertEquals(listOf("a"), moved.pagePackages(2))
    }

    @Test
    fun `moving from the dock to the grid compacts the dock`() {
        val moved = HomeLayoutOps.move(fixture(), fixture().app("x"), before(0, 0), capacity, dockCapacity)

        val dockItems = moved.items.filter { it.area == HomeArea.DOCK }.sortedBy { it.slot }
        assertEquals(listOf("y"), dockItems.map { it.packageName })
        assertEquals(listOf(0), dockItems.map { it.slot })
        assertEquals("x", moved.pagePackages(0)[0])
    }

    @Test
    fun `dropping onto the dock evicts the last dock item to page 0 when the dock is full`() {
        val moved = HomeLayoutOps.move(fixture(), fixture().app("a"), DropTarget.DockSlot(0), capacity, dockCapacity)

        assertEquals(listOf("a", "x"), moved.dockPackages())
        // y was evicted to the end of page 0, which was [b] after a left → [b, y] (capacity 2, fits).
        assertEquals(listOf("b", "y"), moved.pagePackages(0))
        assertEquals(listOf("c", "d"), moved.pagePackages(1))
    }

    @Test
    fun `reordering within the dock keeps its size`() {
        val moved = HomeLayoutOps.move(fixture(), fixture().app("y"), DropTarget.DockSlot(0), capacity, dockCapacity)

        assertEquals(listOf("y", "x"), moved.dockPackages())
        assertEquals(4, moved.items.count { it.area == HomeArea.PAGE })
    }

    @Test
    fun `remove drops the item and compacts the page`() {
        val moved = HomeLayoutOps.remove(fixture(), fixture().app("a"))

        assertEquals(listOf("b"), moved.pagePackages(0))
        assertEquals(listOf(0), HomeLayoutSnapshot(moved.items).pageItems(0).map { it.slot })
        assertEquals(5, moved.items.size)
    }

    @Test
    fun `add pins to the end of the page and never duplicates`() {
        val layout = fixture()

        val added = HomeLayoutOps.add(layout, "new", page = 1, pageCapacity = capacity, dockCapacity = dockCapacity)
        // page 1 [c, d] is full → "new" overflows d onto a new page 2.
        assertEquals(listOf("new"), added.pagePackages(2))
        assertEquals(listOf("c", "d"), added.pagePackages(1))

        assertEquals(layout, HomeLayoutOps.add(layout, "c", page = 0, pageCapacity = capacity, dockCapacity = dockCapacity))
        assertEquals(layout, HomeLayoutOps.add(layout, "x", page = 0, pageCapacity = capacity, dockCapacity = dockCapacity))
    }

    @Test
    fun `fit dock pushes extras onto page 0 for a narrower device`() {
        val wide = HomeArrangement(listOf(page("a", 0, 0), dock("x", 0), dock("y", 1), dock("z", 2)))

        val fitted = HomeLayoutOps.fitDock(wide, dockCapacity = 2, pageCapacity = 4)

        assertEquals(listOf("x", "y"), fitted.dockPackages())
        assertEquals(listOf("a", "z"), HomeLayoutSnapshot(fitted.items).pageItems(0).map { it.packageName })
    }

    @Test
    fun `prune drops uninstalled apps and renumbers the remaining slots`() {
        val pruned = HomeLayoutOps.prune(fixture(), setOf("a", "c", "d", "y"))

        assertEquals(listOf("a", "c", "d", "y"), pruned.items.map { it.packageName })
        assertEquals(listOf("y"), pruned.dockPackages())
        assertEquals(listOf(0), pruned.items.filter { it.area == HomeArea.DOCK }.map { it.slot })
        // Slots are dense per page again: b and x are gone, nothing keeps a gap where they were.
        assertEquals(listOf(0), pruned.items.filter { it.area == HomeArea.PAGE && it.page == 0 }.map { it.slot })
        assertEquals(listOf(0, 1), pruned.items.filter { it.area == HomeArea.PAGE && it.page == 1 }.sortedBy { it.slot }.map { it.slot })
    }

    @Test
    fun `fit pages spills overflow to the next page when the grid shrinks, and is a no-op otherwise`() {
        val fitted = HomeLayoutOps.fitPages(fixture(), pageCapacity = 1, dockCapacity = 5)
        // a, b were on page 0; with one slot per page b moves to page 1 and c, d follow.
        assertEquals(listOf("a"), fitted.pagePackages(0))
        assertEquals(listOf("b"), fitted.pagePackages(1))
        assertEquals(listOf("c"), fitted.pagePackages(2))
        assertEquals(listOf("x", "y"), fitted.dockPackages())
        assertTrue(fitted.items.filter { it.area == HomeArea.PAGE }.all { it.slot < 1 })

        val untouched = HomeLayoutOps.fitPages(fixture(), pageCapacity = 4, dockCapacity = 5)
        assertEquals(fixture(), untouched)
        assertEquals(fixture(), HomeLayoutOps.fitPages(fixture(), pageCapacity = 0, dockCapacity = 5))
    }

    @Test
    fun `every result is a layout the first-run generator could have produced`() {
        val targets = listOf(
            DropTarget.PageSlot(0, 0), DropTarget.PageSlot(1, 1), before(0, 1), DropTarget.PageSlot(0, 0, CellZone.END),
            DropTarget.DockSlot(1), DropTarget.Remove,
        )
        val fixtureLayout = fixture()
        for (target in targets) {
            for (pkg in listOf("a", "b", "c", "d", "x", "y")) {
                assertValid(HomeLayoutOps.move(fixtureLayout, HomeKey.App(pkg), target, capacity, dockCapacity), capacity, dockCapacity)
            }
        }
        val generated = HomeLayoutDefaults.populate((0 until 9).map { "p$it" }, pageCapacity = 4, dockCapacity = 3)
        assertValid(HomeArrangement(generated), 4, 3)
        assertValid(HomeLayoutOps.move(HomeArrangement(generated), HomeKey.App("p0"), DropTarget.DockSlot(0), 4, 3), 4, 3)
    }

    /** Invariant: pages ≤ capacity, dock ≤ dock capacity, slots contiguous from 0, every package once. */
    private fun assertValid(layout: HomeArrangement, pageCapacity: Int, dockCap: Int) {
        val snapshot = HomeLayoutSnapshot(layout.items, layout.folders)
        (0 until snapshot.pageCount).forEach { page ->
            val cells = snapshot.pageCells(page)
            assertTrue("page $page over capacity (${cells.size} > $pageCapacity)", cells.size <= pageCapacity)
            assertEquals((0 until cells.size).toList(), cells.map { it.slot }.sorted())
        }
        assertTrue(snapshot.dockCells.size <= dockCap)
        assertTrue("folders never live in the dock", layout.folders.all { it.area == HomeArea.PAGE })
        val packages = layout.items.map { it.packageName } + layout.folders.flatMap { it.members }
        assertEquals("a package is on Home exactly once", packages.size, packages.toSet().size)
        layout.folders.forEach { assertTrue("folder ${it.id} is never empty", it.members.isNotEmpty()) }
        assertEquals(layout.folders.size, layout.folders.map { it.id }.toSet().size)
    }
}

class HomeFolderOpsTest {

    private val capacity = 2
    private val dockCapacity = 2

    /** page 0 [a b / c d], dock [x y]; b folded into a folder with a → page 0 [F(b,a)], page 1 [c, d]. */
    private fun withFolder(): HomeArrangement =
        HomeLayoutOps.move(fixture(), HomeKey.App("a"), DropTarget.PageSlot(0, 1), capacity, dockCapacity)

    @Test
    fun `dropping an app squarely on another app makes a folder with both in the target's slot`() {
        val moved = withFolder()

        assertEquals(listOf("F(b,a)"), moved.cellsOn(0))
        assertEquals(listOf("c", "d"), moved.cellsOn(1))
        assertEquals(listOf("x", "y"), moved.dockPackages())
        val folder = moved.theFolder()
        assertEquals(listOf("b", "a"), folder.members) // the app under the finger first
        assertEquals(null, folder.label)
        assertEquals(HomeArea.PAGE, folder.area)
        assertTrue(moved.items.none { it.packageName == "a" || it.packageName == "b" })
        assertTrue(folder.id.isNotBlank())
    }

    @Test
    fun `a square drop on the cell being dragged is a no-op`() {
        // Dropping a onto its own cell: nothing to fold with, inserting at its own slot.
        val moved = HomeLayoutOps.move(fixture(), HomeKey.App("a"), DropTarget.PageSlot(0, 0), capacity, dockCapacity)
        assertEquals(fixture(), moved)
    }

    @Test
    fun `an empty cell takes a plain move whatever the zone`() {
        val moved = HomeLayoutOps.move(fixture(), HomeKey.App("a"), DropTarget.PageSlot(1, 2, CellZone.CENTER), capacity, dockCapacity)
        // Page 1 is full, so the newcomer flows to a new page 2 (an interior empty page 0 stays, as before).
        assertEquals(listOf("c", "d"), moved.pagePackages(1))
        assertEquals(listOf("a"), moved.pagePackages(2))
    }

    @Test
    fun `dropping an app on a folder adds it as a member without changing the pages`() {
        val moved = HomeLayoutOps.move(withFolder(), HomeKey.App("c"), DropTarget.PageSlot(0, 0), capacity, dockCapacity)

        assertEquals(listOf("F(b,a,c)"), moved.cellsOn(0))
        assertEquals(listOf("d"), moved.cellsOn(1))
        assertEquals(1, moved.folders.size)
    }

    @Test
    fun `dropping a folder on an app puts the app first and keeps the folder's name`() {
        val named = withFolder().let { HomeLayoutOps.renameFolder(it, it.theFolder().id, "Work") }
        val moved = HomeLayoutOps.move(named, named.folderKey(named.theFolder().id), DropTarget.PageSlot(1, 0), capacity, dockCapacity)

        // The folder now sits where c was (page 1, slot 0); page 0 is left empty, not renumbered.
        assertTrue(moved.cellsOn(0).isEmpty())
        assertEquals(listOf("F(c,b,a)", "d"), moved.cellsOn(1))
        assertEquals("Work", moved.theFolder().label)
    }

    @Test
    fun `dropping a folder on a folder merges them and removes the dragged one`() {
        val base = withFolder() // page 0 [F(b,a)], page 1 [c, d]
        val two = HomeLayoutOps.move(base, HomeKey.App("c"), DropTarget.PageSlot(1, 1), capacity, dockCapacity) // page 1 [F(d,c)]
        assertEquals(2, two.folders.size)

        val merged = HomeLayoutOps.move(two, HomeKey.Folder(two.folders.first { "c" in it.members }.id), DropTarget.PageSlot(0, 0), capacity, dockCapacity)

        assertEquals(1, merged.folders.size)
        assertEquals(listOf("F(b,a,d,c)"), merged.cellsOn(0))
        assertTrue(merged.pagePackages(1).isEmpty())
        assertEquals(1, HomeLayoutSnapshot(merged.items, merged.folders).pageCount)
    }

    @Test
    fun `a folder occupies one slot and flows like an app when the page fills`() {
        // page 0 [F(b,a)] + e + f (capacity 2) → f overflows to page 1 front, d to page 2.
        val moved = HomeLayoutOps.add(HomeLayoutOps.add(withFolder(), "e", 0, capacity, dockCapacity), "f", 0, capacity, dockCapacity)

        assertEquals(listOf("F(b,a)", "e"), moved.cellsOn(0))
        assertEquals(listOf("f", "c"), moved.cellsOn(1))
        assertEquals(listOf("d"), moved.cellsOn(2))
    }

    @Test
    fun `a folder moves between pages and keeps its members`() {
        val base = withFolder()
        val moved = HomeLayoutOps.move(base, base.folderKey(base.theFolder().id), DropTarget.PageSlot(1, 2), capacity, dockCapacity)

        assertTrue(moved.pagePackages(0).isEmpty())
        assertEquals(listOf("c", "d"), moved.cellsOn(1))
        assertEquals(listOf("F(b,a)"), moved.cellsOn(2))
        assertEquals(listOf("b", "a"), moved.theFolder().members)
    }

    @Test
    fun `folders never land in the dock`() {
        val base = withFolder()
        assertEquals(base, HomeLayoutOps.move(base, base.folderKey(base.theFolder().id), DropTarget.DockSlot(0), capacity, dockCapacity))
    }

    @Test
    fun `removing a folder takes it and its members off home`() {
        val base = withFolder()
        val moved = HomeLayoutOps.remove(base, base.folderKey(base.theFolder().id))

        assertTrue(moved.folders.isEmpty())
        assertEquals(listOf("c", "d", "x", "y"), moved.items.map { it.packageName })
        assertTrue(moved.cellsOn(0).isEmpty())
        assertEquals(listOf("c", "d"), moved.cellsOn(1))
    }

    @Test
    fun `remove from folder puts the app on the folder's page and drops an emptied folder`() {
        val base = withFolder() // F(b,a) on page 0, page 0 otherwise empty
        val one = HomeLayoutOps.removeFromFolder(base, base.theFolder().id, "a", capacity, dockCapacity)

        assertEquals(listOf("F(b)", "a"), one.cellsOn(0))
        assertEquals(listOf("b"), one.theFolder().members)

        val none = HomeLayoutOps.removeFromFolder(one, one.theFolder().id, "b", capacity, dockCapacity)
        assertTrue(none.folders.isEmpty())
        assertEquals(listOf("a", "b"), none.cellsOn(0))

        // Taking out a member that is not there changes nothing.
        assertEquals(none, HomeLayoutOps.removeFromFolder(none, "missing", "a", capacity, dockCapacity))
    }

    @Test
    fun `rename trims, treats blank as unnamed and caps the length`() {
        val base = withFolder()
        val id = base.theFolder().id

        assertEquals("Work", HomeLayoutOps.renameFolder(base, id, "  Work  ").theFolder().label)
        assertEquals(null, HomeLayoutOps.renameFolder(base, id, "   ").theFolder().label)
        assertEquals(HomeLayoutOps.FOLDER_LABEL_MAX_LENGTH, HomeLayoutOps.renameFolder(base, id, "x".repeat(80)).theFolder().label!!.length)
        assertEquals(base, HomeLayoutOps.renameFolder(base, "missing", "Work"))
        assertEquals(base, HomeLayoutOps.renameFolder(base, id, null))
    }

    @Test
    fun `unpack puts the members back in the folder's place, in order`() {
        val base = withFolder() // page 0 [F(b,a)], page 1 [c, d]
        val moved = HomeLayoutOps.unpackFolder(base, base.theFolder().id, capacity, dockCapacity)

        assertTrue(moved.folders.isEmpty())
        assertEquals(listOf("b", "a"), moved.cellsOn(0))
        assertEquals(listOf("c", "d"), moved.cellsOn(1))
        assertEquals(base, HomeLayoutOps.unpackFolder(base, "missing", capacity, dockCapacity))
    }

    @Test
    fun `an app inside a folder counts as on home and cannot be added again`() {
        val base = withFolder()
        assertEquals(base, HomeLayoutOps.add(base, "a", 0, capacity, dockCapacity))
        assertEquals(setOf("a", "b", "c", "d", "x", "y"), base.packages)
    }

    @Test
    fun `prune strips uninstalled members and drops folders left empty`() {
        val base = withFolder() // F(b,a), c, d, x, y
        val pruned = HomeLayoutOps.prune(base, setOf("a", "b", "c", "x", "y"))

        assertEquals(listOf("F(b,a)"), pruned.cellsOn(0))
        assertEquals(listOf("c"), pruned.cellsOn(1)) // d was uninstalled; its page keeps its number

        val gone = HomeLayoutOps.prune(base, setOf("c", "d", "x", "y"))
        assertTrue(gone.folders.isEmpty())
        assertEquals(base, HomeLayoutOps.prune(base, setOf("a", "b", "c", "d", "x", "y")))
    }

    @Test
    fun `fit pages moves a folder as one cell and fit dock never holds one`() {
        val base = withFolder() // page 0 [F(b,a)], page 1 [c, d]
        val fitted = HomeLayoutOps.fitPages(base, pageCapacity = 1, dockCapacity = 5)
        assertEquals(listOf("F(b,a)"), fitted.cellsOn(0))
        assertEquals(listOf("c"), fitted.cellsOn(1))
        assertEquals(listOf("d"), fitted.cellsOn(2))

        val inDock = base.copy(folders = base.folders.map { it.copy(area = HomeArea.DOCK) })
        val moved = HomeLayoutOps.fitDock(inDock, dockCapacity = 2, pageCapacity = 4)
        assertTrue(moved.folders.all { it.area == HomeArea.PAGE })
        assertEquals(listOf("F(b,a)"), moved.cellsOn(0))
        assertEquals(listOf("x", "y"), moved.dockPackages())
    }

    @Test
    fun `bad data is tolerated - duplicates inside a folder, an app both in a folder and on a page, empty folders`() {
        val messy = HomeArrangement(
            items = listOf(page("a", 0, 0), page("c", 1, 0), dock("x", 0)),
            folders = listOf(folder("f1", 0, 0, "a", "b", "b"), folder("empty", 1, 1)),
        )

        val moved = HomeLayoutOps.fitPages(messy, pageCapacity = 4, dockCapacity = 2)

        // The empty folder is dropped; f1's members are de-duplicated.
        assertEquals(listOf("f1"), moved.folders.map { it.id })
        assertEquals(listOf("a", "b"), moved.theFolder().members)
        // "a" is a member of f1, so it cannot also be the cell in slot 0: the folder takes the slot.
        assertEquals(listOf("F(a,b)"), moved.cellsOn(0))
        assertTrue(moved.items.none { it.packageName == "a" })
        assertEquals(listOf("c"), moved.cellsOn(1))
        assertEquals(listOf("x"), moved.dockPackages())
    }
}

class DropTargetResolverTest {

    private val grid = Rect(0f, 100f, 1000f, 900f)      // 4 × 4 cells of 250 × 200
    private val dock = Rect(100f, 950f, 900f, 1050f)    // 3 slots of 266.67
    private val remove = Rect(400f, 20f, 600f, 90f)
    private val zones = DropZones(grid = grid, dockSlots = dock, remove = remove)

    @Test
    fun `grid pointer maps to the cell under it in reading order, with the zone it fell in`() {
        assertEquals(DropTarget.PageSlot(0, 0, CellZone.START), DropTargetResolver.resolve(Offset(10f, 110f), zones, 4, 4, 0, 3))
        assertEquals(DropTarget.PageSlot(2, 6, CellZone.CENTER), DropTargetResolver.resolve(Offset(600f, 350f), zones, 4, 4, 2, 3))
        // The resolver echoes the page it is given (the one being dragged over); slot 15 is the last cell.
        assertEquals(DropTarget.PageSlot(0, 15, CellZone.END), DropTargetResolver.resolve(Offset(999f, 899f), zones, 4, 4, 0, 3))
        assertEquals(DropTarget.PageSlot(3, 15, CellZone.END), DropTargetResolver.resolve(Offset(999f, 899f), zones, 4, 4, 3, 3))
    }

    @Test
    fun `the outer quarter of a cell is an edge and the middle half is the centre`() {
        // Cell width is 250 px: 0–62 START, 62–187 CENTER, 187–250 END (fraction compared, not rounded).
        assertEquals(CellZone.START, DropTargetResolver.resolve(Offset(60f, 110f), zones, 4, 4, 0, 3).zone)
        assertEquals(CellZone.CENTER, DropTargetResolver.resolve(Offset(65f, 110f), zones, 4, 4, 0, 3).zone)
        assertEquals(CellZone.CENTER, DropTargetResolver.resolve(Offset(185f, 110f), zones, 4, 4, 0, 3).zone)
        assertEquals(CellZone.END, DropTargetResolver.resolve(Offset(189f, 110f), zones, 4, 4, 0, 3).zone)
    }

    @Test
    fun `dock pointer maps to a dock index and remove wins over everything`() {
        assertEquals(DropTarget.DockSlot(0), DropTargetResolver.resolve(Offset(100f, 1000f), zones, 4, 4, 0, 3))
        assertEquals(DropTarget.DockSlot(2), DropTargetResolver.resolve(Offset(899f, 1000f), zones, 4, 4, 0, 3))
        assertEquals(DropTarget.Remove, DropTargetResolver.resolve(Offset(500f, 50f), zones, 4, 4, 0, 3))
    }

    @Test
    fun `outside every zone is a no-op`() {
        assertEquals(DropTarget.None, DropTargetResolver.resolve(Offset(10f, 930f), zones, 4, 4, 0, 3))
        assertEquals(DropTarget.None, DropTargetResolver.resolve(Offset(10f, 110f), DropZones(), 4, 4, 0, 3))
    }

    @Test
    fun `degenerate zones are skipped without dividing by zero`() {
        // Zero-width zones can never be hit, and a zero-capacity dock never accepts drops.
        assertEquals(DropTarget.None, DropTargetResolver.resolve(Offset(0f, 5f), DropZones(dockSlots = Rect(0f, 0f, 0f, 10f)), 4, 4, 0, 3))
        assertEquals(DropTarget.None, DropTargetResolver.resolve(Offset(5f, 5f), DropZones(grid = Rect(0f, 0f, 0f, 10f)), 4, 4, 0, 3))
        assertEquals(DropTarget.None, DropTargetResolver.resolve(Offset(500f, 1000f), DropZones(dockSlots = Rect(0f, 950f, 1000f, 1050f)), 4, 4, 0, 0))
    }

    private val DropTarget.zone: CellZone
        get() = (this as? DropTarget.PageSlot)?.zone ?: CellZone.CENTER
}

class LauncherSearchTest {

    private val apps = listOf(
        com.luma.integrations.android.LauncherApp("com.example.maps", "Maps", null),
        com.luma.integrations.android.LauncherApp("com.example.gmail", "Gmail", null),
        com.luma.integrations.android.LauncherApp("com.google.android.apps.maps", "Google Maps", null),
    )

    @Test
    fun `empty query shows everything in catalog order`() {
        assertEquals(apps, LauncherSearch.filter(apps, "   "))
    }

    @Test
    fun `prefix matches rank above contains matches above package matches`() {
        val result = LauncherSearch.filter(apps, "map")

        assertEquals(listOf("Maps", "Google Maps"), result.map { it.label })
        assertEquals(listOf("Gmail"), LauncherSearch.filter(apps, "mail").map { it.label })
        assertEquals(listOf("Google Maps"), LauncherSearch.filter(apps, "apps.maps").map { it.label })
    }
}
