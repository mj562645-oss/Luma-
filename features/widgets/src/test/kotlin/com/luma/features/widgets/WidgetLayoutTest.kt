package com.luma.features.widgets

import com.luma.core.database.widgets.WidgetConfiguration
import com.luma.core.glass.GlassWidgetSize
import com.luma.features.widgets.model.PAGE_CELLS
import com.luma.features.widgets.model.WidgetGeometry
import com.luma.features.widgets.model.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLayoutTest {

    @Test
    fun `a row holds what fits and stops at the first widget that does not`() {
        val row = listOf(
            WidgetConfiguration("a", WidgetKind.CLOCK.name, 0, 2, 1),
            WidgetConfiguration("b", WidgetKind.BATTERY.name, 0, 2, 1),
            WidgetConfiguration("c", WidgetKind.MEDIA.name, 0, 2, 1),
        )
        assertEquals(listOf("a", "b"), fitInRow(row).map { it.id })

        val wide = listOf(WidgetConfiguration("a", WidgetKind.CLOCK.name, 0, 4, 1)) + row.drop(1)
        assertEquals(listOf("a"), fitInRow(wide).map { it.id })
    }

    @Test
    fun `geometry clamps and cycles widths`() {
        assertEquals(2 to 1, WidgetGeometry.clamp(3, 0))
        assertEquals(4 to 2, WidgetGeometry.clamp(4, 9))
        assertEquals(2 to 1, WidgetGeometry.clamp(2, 1))
        assertEquals(4, WidgetGeometry.nextWidth(2))
        assertEquals(2, WidgetGeometry.nextWidth(4))
        assertEquals(PAGE_CELLS, WidgetGeometry.WIDTH_CHOICES.max())
    }

    @Test
    fun `sizes follow the row count`() {
        assertEquals(GlassWidgetSize.SMALL, sizeFor(1))
        assertEquals(GlassWidgetSize.MEDIUM, sizeFor(2))
    }

    @Test
    fun `every kind has a default that fits one row`() {
        WidgetKind.entries.forEach { kind ->
            val (width, height) = WidgetGeometry.clamp(kind.defaultWidthCells, kind.defaultHeightCells)
            assertTrue("${kind.name} must fit in a row", width <= PAGE_CELLS)
            assertEquals(kind.defaultWidthCells, width)
            assertEquals(kind.defaultHeightCells, height)
        }
        assertEquals(WidgetKind.CALENDAR, WidgetKind.fromName("CALENDAR"))
        assertEquals(null, WidgetKind.fromName("APPWIDGET"))
    }
}
