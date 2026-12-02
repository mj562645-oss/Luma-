package com.luma.features.ambient

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Ambient** (Phase 5).
 *
 * A low-power clock screen: black (or a static dim gradient), a large dim time, the date,
battery state and whether the screen is being kept on. One update per minute, no glass,
no blur, no animation. Opened from the settings hub or a Home gesture. This is not an
always-on display — Android gives an app nothing once the screen is off — and it holds no
wake lock: "keep screen on" is a window flag set only while the screen is showing.
 *
 * Dependencies flow inward only: this module may depend on `:core:*` and
 * `:integrations:*` but never on another feature module. See docs/ARCHITECTURE.md.
 */
object AmbientModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":features:ambient"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 5

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "Ambient clock surface, updated once a minute at the minute boundary",
        "Battery summary and keep-screen-on state",
        "Low-power rendering budget: no glass scene, no blur, no animation",
        "Two backgrounds (plain black, static dim gradient), persisted (settings v5)",
        "Show over Android's lock screen while open (Phase 10, settings v8; Android 8.1+) — the keyguard itself stays the system's",
    )
}
