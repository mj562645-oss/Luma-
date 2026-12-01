package com.luma.core.database.homelayout

import com.luma.core.database.entity.HomeItemEntity
import com.luma.core.database.entity.HomeLayoutEntity

/**
 * Entities ⇄ domain. Pure Kotlin so the round trip (and the filters) are unit tested.
 *
 * Storage convention for app shortcuts:
 *  - page item: `positionX` = page (≥ 0), `positionY` = slot within the page;
 *  - dock item: `positionX` = [DOCK_PAGE_MARKER] (−1), `positionY` = dock slot;
 *  - `spanX`/`spanY` are 1 (reserved for widgets/folders), `title` is null (the label is
 *    read from the app itself, so a renamed app never shows a stale name).
 */
internal object HomeLayoutMapper {

    /** The only item type Phase 4 writes; anything else in the table is left alone. */
    const val TYPE_APP: String = "app"
    const val DEFAULT_LAYOUT_ID: String = "default"
    const val DEFAULT_SPACING_DP: Int = 12
    const val DOCK_PAGE_MARKER: Int = -1

    /**
     * @param hasDefaultLayout whether the default layout row exists. With no items, this is
     *   what tells "not yet generated" (row missing) from "user cleared the home" (row present).
     */
    fun toSnapshot(
        entities: List<HomeItemEntity>,
        hasDefaultLayout: Boolean = false,
    ): HomeLayoutSnapshot {
        val items = entities.mapNotNull { entity ->
            val packageName = entity.packageName?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (entity.type != TYPE_APP || entity.positionY < 0) return@mapNotNull null
            val area = when {
                entity.positionX == DOCK_PAGE_MARKER -> HomeArea.DOCK
                entity.positionX >= 0 -> HomeArea.PAGE
                else -> return@mapNotNull null
            }
            HomeItem(
                packageName = packageName,
                area = area,
                // Dock items carry no page in the domain model; the marker is storage-only.
                page = if (area == HomeArea.DOCK) 0 else entity.positionX,
                slot = entity.positionY,
            )
        }
        return HomeLayoutSnapshot(items = items, initialised = hasDefaultLayout || items.isNotEmpty())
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

    fun defaultLayout(columns: Int, rows: Int): HomeLayoutEntity = HomeLayoutEntity(
        id = DEFAULT_LAYOUT_ID,
        name = "Default",
        columnCount = columns,
        rowCount = rows,
        spacingDp = DEFAULT_SPACING_DP,
        isDefault = true,
        sortOrder = 0,
    )
}
