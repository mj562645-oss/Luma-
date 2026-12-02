package com.luma.features.widgets.model

import com.luma.core.permissions.PermissionId

/**
 * The widgets Luma draws itself. Each is a real view of real device data; none is a
 * picture of data. [requiredPermission] is what the widget needs before it can show
 * anything — the widget says so instead of inventing content.
 */
enum class WidgetKind(
    val label: String,
    val blurb: String,
    val requiredPermission: PermissionId?,
    val defaultWidthCells: Int,
    val defaultHeightCells: Int,
) {
    CLOCK("Clock", "Time and date, updated once a minute while Home is showing", null, 2, 1),
    CALENDAR(
        "Calendar",
        "Your next few events today, from the device's calendar app",
        PermissionId.CALENDAR,
        2,
        1,
    ),
    BATTERY("Battery", "Level, charging state and battery saver", null, 2, 1),
    MEDIA(
        "Media",
        "What is playing with play / pause and skip — needs notification access",
        PermissionId.NOTIFICATION_LISTENER,
        2,
        1,
    ),
    ;

    companion object {
        fun fromName(name: String): WidgetKind? = entries.firstOrNull { it.name == name }
    }
}

/** The Home page's width in grid cells; a widget's width is a fraction of this. */
const val PAGE_CELLS = 4

/** How wide (cells) and tall (rows of widgets) a widget instance may be. */
object WidgetGeometry {
    val WIDTH_CHOICES = listOf(2, 4)
    const val MAX_HEIGHT_CELLS = 2

    fun clamp(widthCells: Int, heightCells: Int): Pair<Int, Int> =
        (widthCells.takeIf { it in WIDTH_CHOICES } ?: 2) to heightCells.coerceIn(1, MAX_HEIGHT_CELLS)

    fun nextWidth(current: Int): Int = if (current >= 4) 2 else 4
}
