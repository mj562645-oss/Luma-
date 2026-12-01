package com.luma.core.database.homelayout

import com.luma.core.database.entity.HomeItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutDefaultsTest {

    @Test
    fun `nothing installed means an empty layout`() {
        assertTrue(HomeLayoutDefaults.populate(emptyList(), pageCapacity = 20).isEmpty())
    }

    @Test
    fun `dock prefers well known packages and the rest fill the page in reading order`() {
        val apps = listOf("com.android.settings", "com.zx.last", "com.android.chrome", "com.aa.first", "com.android.dialer")

        val items = HomeLayoutDefaults.populate(apps, pageCapacity = 4, dockCapacity = 4, maxPages = 3)

        val dock = items.filter { it.area == HomeArea.DOCK }.map { it.packageName to it.slot }
        // Preference groups are matched in order: dialer, messaging (none), chrome, camera (none),
        // settings; the last free slot is filled from the list in the order it was given.
        assertEquals(
            listOf("com.android.dialer" to 0, "com.android.chrome" to 1, "com.android.settings" to 2, "com.zx.last" to 3),
            dock,
        )

        val pages = items.filter { it.area == HomeArea.PAGE }
        assertEquals(1, pages.size)
        assertEquals(HomeItem("com.aa.first", HomeArea.PAGE, page = 0, slot = 0), pages.single())
    }

    @Test
    fun `pages spill over once a page is full and stop at max pages`() {
        val apps = (0 until 10).map { "com.example.app$it" }

        val items = HomeLayoutDefaults.populate(apps, pageCapacity = 4, dockCapacity = 0, maxPages = 2)

        val pageItems = items.filter { it.area == HomeArea.PAGE }
        assertEquals(8, pageItems.size)
        assertEquals(listOf(0, 1, 2, 3, 0, 1, 2, 3), pageItems.map { it.slot })
        assertEquals(listOf(0, 0, 0, 0, 1, 1, 1, 1), pageItems.map { it.page })
    }

    @Test
    fun `duplicates in the package list are collapsed`() {
        val items = HomeLayoutDefaults.populate(listOf("a", "a", "b"), pageCapacity = 4, dockCapacity = 0)
        assertEquals(listOf("a", "b"), items.map { it.packageName })
    }

    @Test
    fun `dock never exceeds its capacity even with many preferred packages`() {
        val apps = listOf("com.android.dialer", "com.android.mms", "com.android.chrome", "com.android.camera", "com.android.settings", "com.other")
        val items = HomeLayoutDefaults.populate(apps, pageCapacity = 4, dockCapacity = 3)
        assertEquals(3, items.count { it.area == HomeArea.DOCK })
    }
}

class HomeLayoutMapperTest {

    @Test
    fun `round trip preserves area page and slot`() {
        val original = listOf(
            HomeItem("com.a", HomeArea.PAGE, page = 0, slot = 0),
            HomeItem("com.b", HomeArea.PAGE, page = 1, slot = 3),
            HomeItem("com.c", HomeArea.DOCK, page = 0, slot = 2),
        )

        val entities = original.mapIndexed { i, item -> HomeLayoutMapper.toEntity(item, "default", i) }
        val restored = HomeLayoutMapper.toSnapshot(entities).items

        assertEquals(original, restored)
        assertEquals(-1, entities[2].positionX)
        assertEquals("app", entities[0].type)
    }

    @Test
    fun `unknown types blank packages and negative slots are ignored`() {
        val entities = listOf(
            HomeItemEntity(layoutId = "default", type = "widget", packageName = "com.w", title = null, positionX = 0, positionY = 0, spanX = 2, spanY = 1, sortOrder = 0),
            HomeItemEntity(layoutId = "default", type = "app", packageName = " ", title = null, positionX = 0, positionY = 0, spanX = 1, spanY = 1, sortOrder = 1),
            HomeItemEntity(layoutId = "default", type = "app", packageName = "com.neg", title = null, positionX = 0, positionY = -1, spanX = 1, spanY = 1, sortOrder = 2),
            HomeItemEntity(layoutId = "default", type = "app", packageName = "com.ok", title = null, positionX = 2, positionY = 5, spanX = 1, spanY = 1, sortOrder = 3),
        )

        val snapshot = HomeLayoutMapper.toSnapshot(entities)

        assertEquals(listOf(HomeItem("com.ok", HomeArea.PAGE, page = 2, slot = 5)), snapshot.items)
    }

    @Test
    fun `snapshot helpers describe the arrangement`() {
        val snapshot = HomeLayoutSnapshot(
            items = listOf(
                HomeItem("a", HomeArea.PAGE, 0, 1),
                HomeItem("b", HomeArea.PAGE, 0, 0),
                HomeItem("c", HomeArea.PAGE, 2, 0),
                HomeItem("d", HomeArea.DOCK, 0, 0),
            ),
        )

        assertEquals(listOf("b", "a"), snapshot.pageItems(0).map { it.packageName })
        assertEquals(listOf("c"), snapshot.pageItems(2).map { it.packageName })
        assertTrue(snapshot.pageItems(1).isEmpty())
        assertEquals(3, snapshot.pageCount)
        assertEquals(listOf("d"), snapshot.dockItems.map { it.packageName })
        assertFalse(snapshot.isEmpty)

        val empty = HomeLayoutSnapshot()
        assertTrue(empty.isEmpty)
        assertEquals(1, empty.pageCount)
    }

    @Test
    fun `initialised separates first run from a deliberately emptied home`() {
        // No layout row and no items: the first-run layout still has to be generated.
        val firstRun = HomeLayoutMapper.toSnapshot(emptyList(), hasDefaultLayout = false)
        assertTrue(firstRun.isEmpty)
        assertTrue(firstRun.needsFirstRunLayout)

        // A row but no items: the user removed everything; that must stay empty.
        val cleared = HomeLayoutMapper.toSnapshot(emptyList(), hasDefaultLayout = true)
        assertTrue(cleared.isEmpty)
        assertTrue(cleared.initialised)
        assertFalse(cleared.needsFirstRunLayout)

        // Items on their own already prove the layout exists.
        val items = listOf(HomeLayoutMapper.toEntity(HomeItem("a", HomeArea.PAGE, 0, 0), "default", 0))
        assertTrue(HomeLayoutMapper.toSnapshot(items).initialised)
    }
}
