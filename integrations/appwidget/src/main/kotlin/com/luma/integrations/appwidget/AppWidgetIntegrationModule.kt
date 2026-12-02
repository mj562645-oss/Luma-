package com.luma.integrations.appwidget

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **AppWidget** (Phase 9).
 *
 * Hosting the widgets *other apps* publish, through Android's own `AppWidgetHost`: listing
 * what is offered, allocating and binding ids (with the system's confirmation when the
 * host has not been allowed before), running a widget's own setup screen, drawing it in
 * an `AppWidgetHostView` and forwarding the size it was given. Nothing is emulated: the
 * widget's app draws its content, Android mediates every step, and Luma never gets data
 * the widget's app does not choose to show.
 *
 * Dependencies flow inward only: `:core:*`, never another feature module.
 */
object AppWidgetIntegrationModule : LumaModuleDescriptor {

    override val name: String = ":integrations:appwidget"

    override val plannedPhase: Int = 9

    override val responsibilities: List<String> = listOf(
        "Listing other apps' widgets (AppWidgetManager providers)",
        "Binding through AppWidgetHost with Android's own confirmation",
        "Hosting widget views with size options, listening only while Home is in front",
    )
}
