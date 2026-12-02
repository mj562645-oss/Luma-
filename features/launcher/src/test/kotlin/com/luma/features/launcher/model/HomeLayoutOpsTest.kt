package com.luma.features.launcher.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.luma.core.database.homelayout.HomeArea
import com.luma.core.database.homelayout.HomeItem
import com.luma.core.database.homelayout.HomeLayoutDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private fun page(pkg: String, page: Int, slot: Int) = HomeItem(pkg, HomeArea.PAGE, page, slot)
private fun dock(pkg: String, slot: Int) = HomeItem(pkg, HomeArea.DOCK, 0, slot)

/** 2 pages × 2 slots: [a b / c d], dock [x y]. */
private fun fixture(): List<HomeItem> = listOf(page("a", 0, 0), page("b", 0, 1), page("c", 1, 0), page("d", 1, 1), dock("x", 0), dock("y", 1))

class HomeLayoutOpsTest {

    private val capacity = 2
    private val dockCapacity = 2

    @Test
    fun `no-op targets leave the layout untouched`() {
        val items = fixture()
        assertEquals(items, HomeLayoutOps.move(items, "a", DropTarget.None, capacity, dockCapacity))
        assertEquals(items, HomeLayoutOps.move(items, "zzz", DropTarget.PageSlot(0, 0), capacity, dockCapacity))
        assertEquals(items, HomeLayoutOps.remove(items, "zzz"))
    }

    @Test
    fun `reorder within a page swaps reading order`() {
        val moved = HomeLayoutOps.move(fixture(), "a", DropTarget.PageSlot(0, 1), capacity, dockCapacity)

        assertEquals(listOf("b", "a"), moved.filter { it.area == HomeArea.PAGE && it.page == 0 }.sortedBy { it.slot }.map { it.packageName })
        assertEquals(listOf(0, 1), moved.filter { it.area == HomeArea.PAGE && it.page == 0 }.map { it.slot })
        // Everything else stays put.
        assertEquals(listOf("c", "d"), moved.filter { it.area == HomeArea.PAGE && it.page == 1 }.sortedBy { it.slot }.map { it.packageName })
        assertEquals(listOf("x", "y"), moved.filter { it.area == HomeArea.DOCK }.sortedBy { it.slot }.map { it.packageName })
    }

    @Test
    fun `dropping onto a full page pushes the last item onto the next page`() {
        // Move d (page 1) to page 0 slot 1 → page 0 [a, d], b overflows to page 1 front → [b, c]
        val moved = HomeLayoutOps.move(fixture(), "d", DropTarget.PageSlot(0, 1), capacity, dockCapacity)

        assertEquals(listOf("a", "d"), moved.filter { it.area == HomeArea.PAGE && it.page == 0 }.sortedBy { it.slot }.map { it.packageName })
        assertEquals(listOf("b", "c"), moved.filter { it.area == HomeArea.PAGE && it.page == 1 }.sortedBy { it.slot }.map { it.packageName })
    }

    @Test
    fun `dropping on the last cell of a full page pushes the previous last item to the next page`() {
        // The resolver only ever produces visible cells, so a drop on page 1 slot 1 (its
        // last cell) displaces d, which was there before.
        val moved = HomeLayoutOps.move(fixture(), "a", DropTarget.PageSlot(1, 1), capacity, dockCapacity)

        assertEquals(listOf("b"), moved.filter { it.area == HomeArea.PAGE && it.page == 0 }.map { it.packageName })
        assertEquals(listOf("c", "a"), moved.filter { it.area == HomeArea.PAGE && it.page == 1 }.sortedBy { it.slot }.map { it.packageName })
        assertEquals(listOf("d"), moved.filter { it.area == HomeArea.PAGE && it.page == 2 }.map { it.packageName })
    }

    @Test
    fun `a slot past the end is clamped and the dropped item itself overflows a full page`() {
        // Only reachable programmatically (the grid never offers such a cell): appending to
        // a full page must never evict an existing item, so the newcomer flows to a new page.
        val moved = HomeLayoutOps.move(fixture(), "a", DropTarget.PageSlot(1, 9), capacity, dockCapacity)

        assertEquals(listOf("b"), moved.filter { it.area == HomeArea.PAGE && it.page == 0 }.map { it.packageName })
        assertEquals(listOf("c", "d"), moved.filter { it.area == HomeArea.PAGE && it.page == 1 }.sortedBy { it.slot }.map { it.packageName })
        assertEquals(listOf("a"), moved.filter { it.area == HomeArea.PAGE && it.page == 2 }.map { it.packageName })
    }

    @Test
    fun `moving from the dock to the grid compacts the dock`() {
        val moved = HomeLayoutOps.move(fixture(), "x", DropTarget.PageSlot(0, 0), capacity, dockCapacity)

        val dockItems = moved.filter { it.area == HomeArea.DOCK }.sortedBy { it.slot }
        assertEquals(listOf("y"), dockItems.map { it.packageName })
        assertEquals(listOf(0), dockItems.map { it.slot })
        assertEquals("x", moved.first { it.area == HomeArea.PAGE && it.page == 0 && it.slot == 0 }.packageName)
    }

    @Test
    fun `dropping onto the dock evicts the last dock item to page 0 when the dock is full`() {
        val moved = HomeLayoutOps.move(fixture(), "a", DropTarget.DockSlot(0), capacity, dockCapacity)

        assertEquals(listOf("a", "x"), moved.filter { it.area == HomeArea.DOCK }.sortedBy { it.slot }.map { it.packageName })
        // y was evicted to the end of page 0, which was [b] after a left → [b, y] (capacity 2, fits).
        assertEquals(listOf("b", "y"), moved.filter { it.area == HomeArea.PAGE && it.page == 0 }.sortedBy { it.slot }.map { it.packageName })
        assertEquals(listOf("c", "d"), moved.filter { it.area == HomeArea.PAGE && it.page == 1 }.sortedBy { it.slot }.map { it.packageName })
    }

    @Test
    fun `reordering within the dock keeps its size`() {
        val moved = HomeLayoutOps.move(fixture(), "y", DropTarget.DockSlot(0), capacity, dockCapacity)

        assertEquals(listOf("y", "x"), moved.filter { it.area == HomeArea.DOCK }.sortedBy { it.slot }.map { it.packageName })
        assertEquals(4, moved.count { it.area == HomeArea.PAGE })
    }

    @Test
    fun `remove drops the item and compacts the page`() {
        val moved = HomeLayoutOps.remove(fixture(), "a")

        assertEquals(listOf("b"), moved.filter { it.area == HomeArea.PAGE && it.page == 0 }.map { it.packageName })
        assertEquals(listOf(0), moved.filter { it.area == HomeArea.PAGE && it.page == 0 }.map { it.slot })
        assertEquals(5, moved.size)
    }

    @Test
    fun `add pins to the end of the page and never duplicates`() {
        val items = fixture()

        val added = HomeLayoutOps.add(items, "new", page = 1, pageCapacity = capacity, dockCapacity = dockCapacity)
        // page 1 [c, d] is full → "new" overflows d onto a new page 2.
        assertEquals(listOf("new"), added.filter { it.area == HomeArea.PAGE && it.page == 2 }.map { it.packageName })
        assertEquals(listOf("c", "d"), added.filter { it.area == HomeArea.PAGE && it.page == 1 }.sortedBy { it.slot }.map { it.packageName })

        assertEquals(items, HomeLayoutOps.add(items, "c", page = 0, pageCapacity = capacity, dockCapacity = dockCapacity))
        assertEquals(items, HomeLayoutOps.add(items, "x", page = 0, pageCapacity = capacity, dockCapacity = dockCapacity))
    }

    @Test
    fun `fit dock pushes extras onto page 0 for a narrower device`() {
        val wide = listOf(page("a", 0, 0), dock("x", 0), dock("y", 1), dock("z", 2))

        val fitted = HomeLayoutOps.fitDock(wide, dockCapacity = 2, pageCapacity = 4)

        assertEquals(listOf("x", "y"), fitted.filter { it.area == HomeArea.DOCK }.map { it.packageName })
        assertEquals(listOf("a", "z"), fitted.filter { it.area == HomeArea.PAGE }.sortedBy { it.slot }.map { it.packageName })
    }

    @Test
    fun `prune drops uninstalled apps and renumbers the remaining slots`() {
        val pruned = HomeLayoutOps.prune(fixture(), setOf("a", "c", "d", "y"))

        assertEquals(listOf("a", "c", "d", "y"), pruned.map { it.packageName })
        assertEquals(listOf("y"), pruned.filter { it.area == HomeArea.DOCK }.map { it.packageName })
        assertEquals(listOf(0), pruned.filter { it.area == HomeArea.DOCK }.map { it.slot })
        assertTrue(pruned.filter { it.area == HomeArea.PAGE }.all { it.slot == 0 })
    }

    @Test
    fun `fit pages spills overflow to the next page when the grid shrinks, and is a no-op otherwise`() {
        val fitted = HomeLayoutOps.fitPages(fixture(), pageCapacity = 1, dockCapacity = 5)
        // a, b were on page 0; with one slot per page b moves to page 1 and c, d follow.
        assertEquals(listOf("a"), fitted.filter { it.area == HomeArea.PAGE && it.page == 0 }.map { it.packageName })
        assertEquals(listOf("b"), fitted.filter { it.area == HomeArea.PAGE && it.page == 1 }.map { it.packageName })
        assertEquals(listOf("c"), fitted.filter { it.area == HomeArea.PAGE && it.page == 2 }.map { it.packageName })
        assertEquals(listOf("x", "y"), fitted.filter { it.area == HomeArea.DOCK }.map { it.packageName })
        assertTrue(fitted.filter { it.area == HomeArea.PAGE }.all { it.slot < 1 })

        val untouched = HomeLayoutOps.fitPages(fixture(), pageCapacity = 4, dockCapacity = 5)
        assertEquals(fixture(), untouched)
        assertEquals(fixture(), HomeLayoutOps.fitPages(fixture(), pageCapacity = 0, dockCapacity = 5))
    }

    @Test
    fun `every result is a layout the first-run generator could have produced`() {
        // Invariant: pages ≤ capacity, dock ≤ dock capacity, slots contiguous from 0.
        fun assertValid(items: List<HomeItem>) {
            val pages = items.filter { it.area == HomeArea.PAGE }.groupBy { it.page }
            pages.forEach { (page, list) ->
                assertTrue("page $page over capacity", list.size <= capacity)
                assertEquals((0 until list.size).toList(), list.map { it.slot }.sorted())
            }
            assertTrue(items.count { it.area == HomeArea.DOCK } <= dockCapacity)
            assertEquals(items.size, items.map { it.packageName }.toSet().size)
        }

        val fixtureItems = fixture()
        for (target in listOf(DropTarget.PageSlot(0, 0), DropTarget.PageSlot(1, 1), DropTarget.DockSlot(1), DropTarget.Remove)) {
            for (pkg in listOf("a", "b", "c", "d", "x", "y")) {
                assertValid(HomeLayoutOps.move(fixtureItems, pkg, target, capacity, dockCapacity))
            }
        }
        val generated = HomeLayoutDefaults.populate((0 until 9).map { "p$it" }, pageCapacity = 4, dockCapacity = 3)
        assertValid(generated)
        assertValid(HomeLayoutOps.move(generated, "p0", DropTarget.DockSlot(0), 4, 3))
    }
}

class DropTargetResolverTest {

    private val grid = Rect(0f, 100f, 1000f, 900f)      // 4 × 4 cells of 250 × 200
    private val dock = Rect(100f, 950f, 900f, 1050f)    // 3 slots of 266.67
    private val remove = Rect(400f, 20f, 600f, 90f)
    private val zones = DropZones(grid = grid, dockSlots = dock, remove = remove)

    @Test
    fun `grid pointer maps to the cell under it in reading order`() {
        assertEquals(DropTarget.PageSlot(0, 0), DropTargetResolver.resolve(Offset(10f, 110f), zones, 4, 4, 0, 3))
        assertEquals(DropTarget.PageSlot(2, 5), DropTargetResolver.resolve(Offset(600f, 350f), zones, 4, 4, 2, 3))
        assertEquals(DropTarget.PageSlot(0, 15), DropTargetResolver.resolve(Offset(999f, 899f), zones, 4, 4, 0, 3))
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
