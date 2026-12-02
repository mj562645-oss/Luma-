package com.luma.features.launcher.model

import com.luma.core.database.homelayout.HomeArea
import com.luma.core.database.homelayout.HomeItem

/**
 * Pure rearrangements of the home layout. Every operation returns a new item list; the
 * caller persists it whole, so a drop can never leave the arrangement half-applied.
 *
 * Pages are kept "flowing": items live in reading order, a page holds at most
 * `pageCapacity`, and an overflow spills onto the next page (created if needed) — which
 * is exactly how the first-run layout is generated, so moving things around can never
 * produce a state the renderer cannot draw.
 */
object HomeLayoutOps {

    /** Moves [movingPackage] to [target]; an unknown package or [DropTarget.None] is a no-op. */
    fun move(
        items: List<HomeItem>,
        movingPackage: String,
        target: DropTarget,
        pageCapacity: Int,
        dockCapacity: Int,
    ): List<HomeItem> {
        if (target == DropTarget.None || items.none { it.packageName == movingPackage }) return items
        return when (target) {
            DropTarget.Remove -> remove(items, movingPackage)
            is DropTarget.PageSlot -> {
                val model = Model.of(items)
                model.take(movingPackage)
                model.insertOnPage(movingPackage, target.page, target.slot)
                model.flow(fromPage = target.page.coerceAtLeast(0), pageCapacity)
                model.trimTrailingPages()
                model.toItems(dockCapacity, pageCapacity)
            }

            is DropTarget.DockSlot -> {
                val model = Model.of(items)
                model.take(movingPackage)
                model.dock.add(target.index.coerceIn(0, model.dock.size), movingPackage)
                model.fitDock(dockCapacity, pageCapacity)
                model.trimTrailingPages()
                model.toItems(dockCapacity, pageCapacity)
            }

            DropTarget.None -> items
        }
    }

    /** Pins [packageName] to the end of [page] (first free slot). Already present → unchanged. */
    fun add(items: List<HomeItem>, packageName: String, page: Int, pageCapacity: Int, dockCapacity: Int): List<HomeItem> {
        if (items.any { it.packageName == packageName }) return items
        val model = Model.of(items)
        model.insertOnPage(packageName, page.coerceAtLeast(0), Int.MAX_VALUE)
        model.flow(fromPage = page.coerceAtLeast(0), pageCapacity)
        model.trimTrailingPages()
        return model.toItems(dockCapacity, pageCapacity)
    }

    fun remove(items: List<HomeItem>, packageName: String): List<HomeItem> {
        if (items.none { it.packageName == packageName }) return items
        val model = Model.of(items)
        model.take(packageName)
        model.trimTrailingPages()
        return model.toItems(dockCapacity = dockCount(items), pageCapacity = Int.MAX_VALUE)
    }

    /**
     * A smaller grid (a widget row taking the top of every page, or a rotation) spills
     * each page's overflow onto the next page; nothing is ever hidden. A no-op when
     * everything already fits.
     */
    fun fitPages(items: List<HomeItem>, pageCapacity: Int, dockCapacity: Int): List<HomeItem> {
        if (pageCapacity <= 0) return items
        val model = Model.of(items)
        model.flow(fromPage = 0, pageCapacity = pageCapacity)
        model.trimTrailingPages()
        return model.toItems(dockCapacity, pageCapacity)
    }

    /** A narrower device (or a smaller dock) pushes the extra dock items onto page 0. */
    fun fitDock(items: List<HomeItem>, dockCapacity: Int, pageCapacity: Int): List<HomeItem> {
        val model = Model.of(items)
        model.fitDock(dockCapacity, pageCapacity)
        model.trimTrailingPages()
        return model.toItems(dockCapacity, pageCapacity)
    }

    /** Uninstalled apps disappear from the home screen; everything else stays exactly where it was. */
    fun prune(items: List<HomeItem>, installed: Set<String>): List<HomeItem> {
        val kept = items.filter { it.packageName in installed }
        if (kept.size == items.size) return items
        val model = Model.of(kept)
        model.trimTrailingPages()
        return model.toItems(dockCapacity = Int.MAX_VALUE, pageCapacity = Int.MAX_VALUE)
    }

    private fun dockCount(items: List<HomeItem>): Int = items.count { it.area == HomeArea.DOCK }

    /**
     * Working model: pages of package names in reading order plus the dock. Slots are
     * implicit (list positions) and only materialised in [toItems].
     */
    private class Model private constructor(
        val pages: MutableList<MutableList<String>>,
        val dock: MutableList<String>,
    ) {
        fun take(packageName: String) {
            pages.forEach { it.remove(packageName) }
            dock.remove(packageName)
        }

        fun insertOnPage(packageName: String, page: Int, slot: Int) {
            while (pages.size <= page) pages += mutableListOf()
            val target = pages[page]
            target.add(slot.coerceIn(0, target.size), packageName)
        }

        /** From [fromPage] on, overflow spills to the next page; earlier pages are untouched. */
        fun flow(fromPage: Int, pageCapacity: Int) {
            if (pageCapacity <= 0) return
            var p = fromPage.coerceIn(0, pages.size)
            while (p < pages.size) {
                while (pages[p].size > pageCapacity) {
                    val overflow = pages[p].removeAt(pages[p].size - 1)
                    while (pages.size <= p + 1) pages += mutableListOf()
                    pages[p + 1].add(0, overflow)
                }
                p++
            }
        }

        /** Dock holds at most [dockCapacity]; evicted items go to the end of page 0. */
        fun fitDock(dockCapacity: Int, pageCapacity: Int) {
            while (dock.size > dockCapacity) {
                val evicted = dock.removeAt(dock.size - 1)
                if (pages.isEmpty()) pages += mutableListOf()
                pages[0].add(evicted)
                flow(fromPage = 0, pageCapacity)
            }
        }

        fun trimTrailingPages() {
            while (pages.isNotEmpty() && pages.last().isEmpty()) pages.removeAt(pages.size - 1)
        }

        fun toItems(dockCapacity: Int, pageCapacity: Int): List<HomeItem> {
            // Materialise in order; capacities are enforced again defensively so a caller
            // passing different numbers than the ones used above still gets a valid layout.
            val result = ArrayList<HomeItem>(pages.sumOf { it.size } + dock.size)
            val materialised = Model(pages.map { it.toMutableList() }.toMutableList(), dock.toMutableList())
            materialised.flow(0, pageCapacity)
            materialised.fitDock(dockCapacity, pageCapacity)
            materialised.pages.forEachIndexed { page, pkgs ->
                pkgs.forEachIndexed { slot, pkg -> result += HomeItem(pkg, HomeArea.PAGE, page, slot) }
            }
            materialised.dock.forEachIndexed { index, pkg -> result += HomeItem(pkg, HomeArea.DOCK, 0, index) }
            return result
        }

        companion object {
            fun of(items: List<HomeItem>): Model {
                val pageItems = items.filter { it.area == HomeArea.PAGE }.sortedWith(compareBy({ it.page }, { it.slot }))
                val pageCount = (pageItems.maxOfOrNull { it.page } ?: -1) + 1
                val pages = MutableList(pageCount.coerceAtLeast(0)) { mutableListOf<String>() }
                // Items of the same page keep their relative slot order; duplicates (bad data)
                // are dropped rather than drawn twice.
                val seen = HashSet<String>()
                pageItems.forEach { item ->
                    if (item.page in pages.indices && seen.add(item.packageName)) pages[item.page] += item.packageName
                }
                val dock = items.filter { it.area == HomeArea.DOCK }.sortedBy { it.slot }
                    .map { it.packageName }
                    .filter { seen.add(it) }
                    .toMutableList()
                return Model(pages, dock)
            }
        }
    }
}
