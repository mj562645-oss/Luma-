package com.luma.features.launcher.model

import com.luma.core.database.homelayout.HomeArea
import com.luma.core.database.homelayout.HomeArrangement
import com.luma.core.database.homelayout.HomeCell
import com.luma.core.database.homelayout.HomeFolder
import com.luma.core.database.homelayout.HomeItem
import com.luma.core.database.homelayout.HomeKey
import java.util.UUID

/**
 * Pure rearrangements of the home layout. Every operation returns a new arrangement; the
 * caller persists it whole, so a drop can never leave the arrangement half-applied.
 *
 * A cell is anything that occupies a slot: an app or a folder ([HomeKey]). Pages are kept
 * "flowing": cells live in reading order, a page holds at most `pageCapacity`, and an
 * overflow spills onto the next page (created if needed) — which is exactly how the
 * first-run layout is generated, so moving things around can never produce a state the
 * renderer cannot draw. A folder is one cell; its members are not on any page.
 *
 * The dock holds apps only: a dock slot is one tap, a folder is two.
 */
object HomeLayoutOps {

    /** Longer names are cut rather than refused, so a pasted name can never break the folder sheet. */
    const val FOLDER_LABEL_MAX_LENGTH: Int = 24

    /** Moves [moving] to [target]; an unknown key or [DropTarget.None] is a no-op. */
    fun move(
        layout: HomeArrangement,
        moving: HomeKey,
        target: DropTarget,
        pageCapacity: Int,
        dockCapacity: Int,
    ): HomeArrangement {
        if (target == DropTarget.None || !layout.contains(moving)) return layout
        return when (target) {
            DropTarget.Remove -> remove(layout, moving)
            is DropTarget.PageSlot -> {
                val occupant = layout.cellAt(target.page, target.slot)
                if (target.zone == CellZone.CENTER && occupant != null && occupant.key != moving) {
                    // Dropped squarely on another cell: make a folder, or join the one underneath.
                    foldOnto(layout, moving, occupant.key)
                } else {
                    place(layout, moving, target.page, if (target.zone == CellZone.END) target.slot + 1 else target.slot, pageCapacity, dockCapacity)
                }
            }
            is DropTarget.DockSlot -> {
                val packageName = (moving as? HomeKey.App)?.packageName ?: return layout
                placeInDock(layout, packageName, target.index, pageCapacity, dockCapacity)
            }
            DropTarget.None -> layout
        }
    }

    /** Pins [packageName] to the end of [page] (first free slot). Already on Home (cell or folder) → unchanged. */
    fun add(
        layout: HomeArrangement,
        packageName: String,
        page: Int,
        pageCapacity: Int,
        dockCapacity: Int,
    ): HomeArrangement {
        if (packageName in layout.packages) return layout
        val target = page.coerceAtLeast(0)
        val model = Model.of(layout)
        model.insertOnPage(HomeKey.App(packageName), target, Int.MAX_VALUE)
        model.flow(fromPage = target, pageCapacity)
        model.trimTrailingPages()
        return model.toArrangement(dockCapacity, pageCapacity)
    }

    /** Takes [key] off the home screen: an app leaves its cell, a folder leaves with its members (the apps stay in the drawer). */
    fun remove(layout: HomeArrangement, key: HomeKey): HomeArrangement {
        if (!layout.contains(key)) return layout
        val model = Model.of(layout)
        model.take(key)
        model.trimTrailingPages()
        return model.toArrangement(dockCapacity = dockCount(layout), pageCapacity = Int.MAX_VALUE)
    }

    /**
     * Drops [moving] onto [onto]. An app dropped on an app makes a folder with both (the app
     * under the finger first); anything dropped on a folder joins it; a folder dropped on a
     * folder merges into the one underneath. Never changes how many cells a page holds.
     */
    fun foldOnto(layout: HomeArrangement, moving: HomeKey, onto: HomeKey): HomeArrangement {
        if (moving == onto || !layout.contains(moving) || !layout.contains(onto)) return layout
        val model = Model.of(layout)
        val carried = when (moving) {
            is HomeKey.App -> {
                model.take(moving)
                Taken(listOf(moving.packageName), null)
            }
            is HomeKey.Folder -> model.take(moving) ?: return layout
        }
        when (onto) {
            is HomeKey.App -> {
                val position = model.positionOf(onto) ?: return layout
                model.removeFromGrid(onto)
                model.insertFolder(position.first, position.second, label = carried.label, members = listOf(onto.packageName) + carried.members)
            }
            is HomeKey.Folder -> model.addToFolder(onto.id, carried.members)
        }
        model.trimTrailingPages()
        return model.toArrangement(dockCapacity = dockCount(layout), pageCapacity = Int.MAX_VALUE)
    }

    /** Takes [packageName] out of [folderId] and puts it on the folder's page (first free slot). */
    fun removeFromFolder(
        layout: HomeArrangement,
        folderId: String,
        packageName: String,
        pageCapacity: Int,
        dockCapacity: Int,
    ): HomeArrangement {
        val folder = layout.folder(folderId) ?: return layout
        if (packageName !in folder.members) return layout
        val model = Model.of(layout)
        model.removeFromMembers(packageName)
        model.insertOnPage(HomeKey.App(packageName), folder.page, Int.MAX_VALUE)
        model.flow(fromPage = folder.page, pageCapacity)
        model.trimTrailingPages()
        return model.toArrangement(dockCapacity, pageCapacity)
    }

    /** Names (or with blank, unnames) a folder. Unknown folder → unchanged. */
    fun renameFolder(layout: HomeArrangement, folderId: String, label: String?): HomeArrangement {
        val folder = layout.folder(folderId) ?: return layout
        val cleaned = label?.trim()?.takeIf { it.isNotEmpty() }?.take(FOLDER_LABEL_MAX_LENGTH)
        if (cleaned == folder.label) return layout
        return layout.copy(folders = layout.folders.map { if (it.id == folderId) it.copy(label = cleaned) else it })
    }

    /** Opens [folderId] up: its apps take the folder's slot and the ones after it, spilling over if the page is full. */
    fun unpackFolder(layout: HomeArrangement, folderId: String, pageCapacity: Int, dockCapacity: Int): HomeArrangement {
        val folder = layout.folder(folderId) ?: return layout
        val model = Model.of(layout)
        val carried = model.take(HomeKey.Folder(folderId)) ?: return layout
        carried.members.forEachIndexed { index, packageName ->
            if (model.isPackageInUse(packageName)) return@forEachIndexed
            model.insertOnPage(HomeKey.App(packageName), folder.page, folder.slot + index)
        }
        model.flow(fromPage = folder.page, pageCapacity)
        model.trimTrailingPages()
        return model.toArrangement(dockCapacity, pageCapacity)
    }

    /**
     * A smaller grid (a widget row taking the top of every page, or a rotation) spills
     * each page's overflow onto the next page; nothing is ever hidden. A no-op when
     * everything already fits.
     */
    fun fitPages(layout: HomeArrangement, pageCapacity: Int, dockCapacity: Int): HomeArrangement {
        if (pageCapacity <= 0) return layout
        val model = Model.of(layout)
        model.flow(fromPage = 0, pageCapacity)
        model.trimTrailingPages()
        return model.toArrangement(dockCapacity, pageCapacity)
    }

    /** A narrower device (or a smaller dock) pushes the extra dock items onto page 0. */
    fun fitDock(layout: HomeArrangement, dockCapacity: Int, pageCapacity: Int): HomeArrangement {
        val model = Model.of(layout)
        model.fitDock(dockCapacity, pageCapacity)
        model.trimTrailingPages()
        return model.toArrangement(dockCapacity, pageCapacity)
    }

    /**
     * Uninstalled apps disappear from the home screen — from cells and from folders; a folder
     * left empty goes too. Everything else stays exactly where it was.
     */
    fun prune(layout: HomeArrangement, installed: Set<String>): HomeArrangement {
        val keptItems = layout.items.filter { it.packageName in installed }
        val keptFolders = layout.folders.mapNotNull { folder ->
            folder.copy(members = folder.members.filter { it in installed }).takeIf { it.members.isNotEmpty() }
        }
        if (keptItems == layout.items && keptFolders == layout.folders) return layout
        val model = Model.of(HomeArrangement(keptItems, keptFolders))
        model.trimTrailingPages()
        return model.toArrangement(dockCapacity = Int.MAX_VALUE, pageCapacity = Int.MAX_VALUE)
    }

    private fun dockCount(layout: HomeArrangement): Int = layout.items.count { it.area == HomeArea.DOCK }

    private fun place(
        layout: HomeArrangement,
        key: HomeKey,
        page: Int,
        slot: Int,
        pageCapacity: Int,
        dockCapacity: Int,
    ): HomeArrangement {
        val target = page.coerceAtLeast(0)
        val model = Model.of(layout)
        model.removeFromGrid(key)
        model.insertOnPage(key, target, slot)
        model.flow(fromPage = target, pageCapacity)
        model.trimTrailingPages()
        return model.toArrangement(dockCapacity, pageCapacity)
    }

    private fun placeInDock(
        layout: HomeArrangement,
        packageName: String,
        index: Int,
        pageCapacity: Int,
        dockCapacity: Int,
    ): HomeArrangement {
        val model = Model.of(layout)
        model.take(HomeKey.App(packageName))
        model.dock.add(index.coerceIn(0, model.dock.size), HomeKey.App(packageName))
        model.fitDock(dockCapacity, pageCapacity)
        model.trimTrailingPages()
        return model.toArrangement(dockCapacity, pageCapacity)
    }

    /** What a taken folder carried with it. */
    private class Taken(val members: List<String>, val label: String?)

    /**
     * Working model: pages of cell keys in reading order plus the dock, and the folders'
     * data keyed by id (positions in the map are stale until [toArrangement]). Slots are
     * implicit (list positions) and only materialised in [toArrangement].
     */
    private class Model private constructor(
        val pages: MutableList<MutableList<HomeKey>>,
        val dock: MutableList<HomeKey>,
        val folders: LinkedHashMap<String, HomeFolder>,
    ) {
        /** Removes the key from every page and the dock; folder data and members are untouched. */
        fun removeFromGrid(key: HomeKey) {
            pages.forEach { it.remove(key) }
            dock.remove(key)
        }

        /**
         * Removes [key] from Home for good: a folder's data goes with it (and is returned),
         * an app is also taken out of any folder that held it.
         */
        fun take(key: HomeKey): Taken? {
            removeFromGrid(key)
            return when (key) {
                is HomeKey.App -> {
                    removeFromMembers(key.packageName)
                    null
                }
                is HomeKey.Folder -> folders.remove(key.id)?.let { Taken(it.members, it.label) }
            }
        }

        fun removeFromMembers(packageName: String) {
            val ids = folders.filterValues { packageName in it.members }.keys.toList()
            ids.forEach { id ->
                val remaining = folders.getValue(id).members - packageName
                if (remaining.isEmpty()) {
                    folders.remove(id)
                    removeFromGrid(HomeKey.Folder(id))
                } else {
                    folders[id] = folders.getValue(id).copy(members = remaining)
                }
            }
        }

        fun insertOnPage(key: HomeKey, page: Int, slot: Int) {
            while (pages.size <= page) pages.add(mutableListOf())
            val target = pages[page]
            target.add(slot.coerceIn(0, target.size), key)
        }

        fun insertFolder(page: Int, slot: Int, label: String?, members: List<String>) {
            val id = UUID.randomUUID().toString()
            folders[id] = HomeFolder(id = id, label = label, area = HomeArea.PAGE, page = page, slot = slot, members = members.distinct())
            insertOnPage(HomeKey.Folder(id), page, slot)
        }

        fun addToFolder(id: String, members: List<String>) {
            val folder = folders[id] ?: return
            folders[id] = folder.copy(members = (folder.members + members).distinct())
        }

        fun positionOf(key: HomeKey): Pair<Int, Int>? {
            pages.forEachIndexed { page, cells ->
                val slot = cells.indexOf(key)
                if (slot >= 0) return page to slot
            }
            return null
        }

        fun isPackageInUse(packageName: String): Boolean =
            pages.any { row -> row.any { it is HomeKey.App && it.packageName == packageName } } ||
                dock.any { it is HomeKey.App && it.packageName == packageName } ||
                folders.values.any { packageName in it.members }

        /** From [fromPage] on, overflow spills to the next page; earlier pages are untouched. */
        fun flow(fromPage: Int, pageCapacity: Int) {
            if (pageCapacity <= 0) return
            var p = fromPage.coerceIn(0, pages.size)
            while (p < pages.size) {
                while (pages[p].size > pageCapacity) {
                    val overflow = pages[p].removeAt(pages[p].size - 1)
                    while (pages.size <= p + 1) pages.add(mutableListOf())
                    pages[p + 1].add(0, overflow)
                }
                p++
            }
        }

        /** Dock holds at most [dockCapacity]; evicted items go to the end of page 0. */
        fun fitDock(dockCapacity: Int, pageCapacity: Int) {
            while (dock.size > dockCapacity) {
                val evicted = dock.removeAt(dock.size - 1)
                if (pages.isEmpty()) pages.add(mutableListOf())
                pages[0].add(evicted)
                flow(fromPage = 0, pageCapacity)
            }
        }

        fun trimTrailingPages() {
            while (pages.isNotEmpty() && pages.last().isEmpty()) pages.removeAt(pages.size - 1)
        }

        fun toArrangement(dockCapacity: Int, pageCapacity: Int): HomeArrangement {
            // Materialise in order; capacities are enforced again defensively so a caller
            // passing different numbers than the ones used above still gets a valid layout.
            val materialised = Model(pages.map { it.toMutableList() }.toMutableList(), dock.toMutableList(), LinkedHashMap(folders))
            materialised.flow(0, pageCapacity)
            materialised.fitDock(dockCapacity, pageCapacity)

            val items = ArrayList<HomeItem>()
            val folderCells = ArrayList<HomeFolder>()
            materialised.pages.forEachIndexed { page, keys ->
                keys.forEachIndexed { slot, key ->
                    when (key) {
                        is HomeKey.App -> items += HomeItem(key.packageName, HomeArea.PAGE, page, slot)
                        is HomeKey.Folder -> materialised.folders[key.id]?.let { folder ->
                            folderCells += folder.copy(area = HomeArea.PAGE, page = page, slot = slot)
                        }
                    }
                }
            }
            materialised.dock.forEachIndexed { index, key ->
                (key as? HomeKey.App)?.let { items += HomeItem(it.packageName, HomeArea.DOCK, 0, index) }
            }
            return HomeArrangement(items, folderCells)
        }

        companion object {
            fun of(layout: HomeArrangement): Model {
                // A folder with no members is nothing to draw; a member listed twice would launch twice.
                val folders = LinkedHashMap<String, HomeFolder>()
                layout.folders.forEach { folder ->
                    val members = folder.members.distinct()
                    if (members.isNotEmpty()) folders[folder.id] = folder.copy(members = members, area = HomeArea.PAGE)
                }

                // Folders are page cells by definition; a stray dock marker on one is ignored.
                val pageCells: List<HomeCell> =
                    layout.items.filter { it.area == HomeArea.PAGE }.map { HomeCell.App(it) } + folders.values.map { HomeCell.Folder(it) }
                val sorted = pageCells.sortedWith(compareBy({ it.page }, { it.slot }))
                val pageCount = (sorted.maxOfOrNull { it.page } ?: -1) + 1
                val pages = MutableList(pageCount.coerceAtLeast(0)) { mutableListOf<HomeKey>() }

                // A package is drawn once: members reserve theirs first, so an app that is both
                // inside a folder and on a page (bad data) stays in the folder. Duplicate keys
                // and cells off the known pages are dropped rather than drawn twice.
                val seenKeys = HashSet<HomeKey>()
                val seenPackages = HashSet<String>().apply { folders.values.forEach { addAll(it.members) } }
                sorted.forEach { cell ->
                    val key = cell.key
                    val knownFolder = key !is HomeKey.Folder || folders.containsKey(key.id)
                    val admissible = knownFolder && cell.page in pages.indices && seenKeys.add(key) &&
                        (key !is HomeKey.App || seenPackages.add(key.packageName))
                    if (admissible) pages[cell.page].add(key)
                }

                val dock: MutableList<HomeKey> = layout.items
                    .filter { it.area == HomeArea.DOCK }
                    .sortedBy { it.slot }
                    .mapNotNull { item ->
                        val key: HomeKey = HomeKey.App(item.packageName)
                        if (seenKeys.add(key) && seenPackages.add(item.packageName)) key else null
                    }
                    .toMutableList()

                return Model(pages, dock, folders)
            }
        }
    }
}
