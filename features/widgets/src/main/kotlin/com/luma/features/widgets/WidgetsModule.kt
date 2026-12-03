package com.luma.features.widgets

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Widgets** (Phase 5.4).
 *
 * Luma's own Home-screen widgets, drawn by Luma from the device's own data and laid
 * out as a row of grid cells above the app grid: Clock (minute tick, only while Home is
 * in front), Calendar (the next 24 hours from the calendar provider — only after the
 * user grants calendar access; the card says so until then), Battery (level, charging,
 * saver) and Media (what is playing, with play/pause and skip — needs notification
 * access). Placement, width and page persist in Room (`widget_configurations`); the
 * launcher shrinks its grid by the strip's measured height and reflows apps so none is
 * hidden. Hosting *other apps'* widgets (`AppWidgetHost` with the system's per-widget
 * bind confirmation) is not part of this build and is not shown as if it were.
 *
 * Dependencies flow inward only: this module may depend on `:core:*` and
 * `:integrations:*` but never on another feature module. See docs/ARCHITECTURE.md.
 */
object WidgetsModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":features:widgets"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 5

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "Clock, Calendar, Battery and Media widgets drawn from device data",
        "Per-page placement, width and height persisted in Room",
        "Reads only while Home is in front; minute tick for the clock, nothing at idle",
        "Permissions stated up front: Calendar widget needs calendar access, Media needs notification access",
        "Other apps' widgets hosted through Android's AppWidgetHost (integrations:appwidget): picker section, strip slot",
    )
}
