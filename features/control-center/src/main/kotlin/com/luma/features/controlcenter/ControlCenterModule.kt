package com.luma.features.controlcenter

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Control Center** (Phase 5).
 *
 * Luma's quick settings on Luma's own screens: tiles for Wi-Fi, Bluetooth, airplane mode,
flashlight, Battery Saver, auto-rotate and Do Not Disturb, a brightness slider and a
media-volume slider, with the tile arrangement (shown/hidden) persisted in Room. Every
tile does what Android allows an app to do on that release and no more: where the
switch is the system's, the tile shows the state and opens the real Settings screen.
The system quick settings are never claimed to be replaced.
 *
 * Dependencies flow inward only: this module may depend on `:core:*` and
 * `:integrations:*` but never on another feature module. See docs/ARCHITECTURE.md.
 */
object ControlCenterModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":features:control-center"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 5

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "Quick-setting tiles that toggle only what Android allows (and otherwise open Settings)",
        "Brightness and media volume sliders",
        "Tile arrangement (show/hide, collapsed/expanded) persisted in Room",
        "Honest per-device capability: permission needed / Settings only / unavailable",
    )
}
