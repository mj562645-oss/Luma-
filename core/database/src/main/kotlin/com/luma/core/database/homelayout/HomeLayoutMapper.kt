package com.luma.core.database.homelayout

import com.luma.core.database.entity.HomeFolderEntity
import com.luma.core.database.entity.HomeItemEntity
import com.luma.core.database.entity.HomeLayoutEntity

/**
 * Entities ⇄ domain. Pure Kotlin so the round trip (and the filters) are unit tested.
 *
 * Storage convention for app shortcuts:
 *  - page item: `positionX` = page (≥ 0), `positionY` = slot within the page;
 *  - dock item: `positionX` = [DOCK_PAGE_MARKER] (−1), `positionY` = dock slot;
 *  - `spanX`/`spanY` are 1 (reserved for widgets), `title` is null (the label is read
 *    from the app itself, so a renamed app never shows a stale name).
 *
 * Storage convention for folders (`home_folders`, one row each):
 *  - `positionX` = page, `positionY` = slot (folders never live in the dock);
 *  - `title` = the user's name or null;
 *  - `memberPackages` = [HomeFolder.members] joined with [FOLDER_MEMBER_SEPARATOR].
 */
internal object HomeLayoutMapper {

    /** The only item type written today; anything else in the table is left alone. */
    const val TYPE_APP: String = "app"
    const val DEFAULT_LAYOUT_ID: String = "default"
    const val DEFAULT_SPACING_DP: Int = 12
    const val DOCK_PAGE_MARKER: Int = -1

    /** Android package names are Java identifiers joined by dots, so a comma can never occur in one. */
    const val FOLDER_MEMBER_SEPARATOR: String = ","

    /**
     * @param hasDefaultLayout whether the default layout row exists. With no cells, this is
     *   what tells "not yet generated" (row missing) from "user cleared the home" (row present).
     */
    fun toSnapshot(
        entities: List<HomeItemEntity>,
        hasDefaultLayout: Boolean = false,
        folderEntities: List<HomeFolderEntity> = emptyList(),
    ): HomeLayoutSnapshot {
        val items = entities.mapNotNull { entity -> toItem(entity) }
        val folders = folderEntities.mapNotNull { entity -> toFolder(entity) }
        return HomeLayoutSnapshot(
            items = items,
            folders = folders,
            initialised = hasDefaultLayout || items.isNotEmpty() || folders.isNotEmpty(),
        )
    }

    private fun toItem(entity: HomeItemEntity): HomeItem? {
        val packageName = entity.packageName?.takeIf { it.isNotBlank() } ?: return null
        if (entity.type != TYPE_APP || entity.positionY < 0) return null
        val area = when {
            entity.positionX == DOCK_PAGE_MARKER -> HomeArea.DOCK
            entity.positionX >= 0 -> HomeArea.PAGE
            else -> return null
        }
        return HomeItem(
            packageName = packageName,
            area = area,
            // Dock items carry no page in the domain model; the marker is storage-only.
            page = if (area == HomeArea.DOCK) 0 else entity.positionX,
            slot = entity.positionY,
        )
    }

    private fun toFolder(entity: HomeFolderEntity): HomeFolder? {
        val id = entity.id.takeIf { it.isNotBlank() } ?: return null
        if (entity.positionX < 0 || entity.positionY < 0) return null
        val members = decodeMembers(entity.memberPackages)
        if (members.isEmpty()) return null
        return HomeFolder(
            id = id,
            label = entity.title?.trim()?.takeIf { it.isNotEmpty() },
            area = HomeArea.PAGE,
            page = entity.positionX,
            slot = entity.positionY,
            members = members,
        )
    }

    fun toEntity(item: HomeItem, layoutId: String, sortOrder: Int): HomeItemEntity = HomeItemEntity(
        layoutId = layoutId,
        type = TYPE_APP,
        packageName = item.packageName,
        title = null,
        positionX = if (item.area == HomeArea.DOCK) DOCK_PAGE_MARKER else item.page,
        positionY = item.slot,
        spanX = 1,
        spanY = 1,
        sortOrder = sortOrder,
    )

    fun toFolderEntity(folder: HomeFolder, layoutId: String, sortOrder: Int): HomeFolderEntity = HomeFolderEntity(
        id = folder.id,
        layoutId = layoutId,
        title = folder.label,
        memberPackages = encodeMembers(folder.members),
        positionX = folder.page,
        positionY = folder.slot,
        sortOrder = sortOrder,
    )

    fun defaultLayout(columns: Int, rows: Int): HomeLayoutEntity = HomeLayoutEntity(
        id = DEFAULT_LAYOUT_ID,
        name = "Default",
        columnCount = columns,
        rowCount = rows,
        spacingDp = DEFAULT_SPACING_DP,
        isDefault = true,
        sortOrder = 0,
    )

    fun encodeMembers(members: List<String>): String = members.joinToString(FOLDER_MEMBER_SEPARATOR)

    /** Splits, trims, drops blanks and duplicates: a member drawn twice would launch twice. */
    fun decodeMembers(encoded: String): List<String> {
        val seen = LinkedHashSet<String>()
        encoded.split(FOLDER_MEMBER_SEPARATOR).forEach { piece ->
            val pkg = piece.trim()
            if (pkg.isNotEmpty()) seen += pkg
        }
        return seen.toList()
    }
}
