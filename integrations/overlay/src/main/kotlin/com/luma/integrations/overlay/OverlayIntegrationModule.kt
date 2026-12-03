package com.luma.integrations.overlay

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Overlay** (functional since Phase 3).
 *
 * The Glass Layer's Android side: one `TYPE_APPLICATION_OVERLAY` window that hosts
 * Luma's own floating glass controls ([FloatingControlsWindow]), the
 * [GlassLayerCoordinator] that drives it from the pure policies in
 * `:core:glass-layer`, and [UnsupportedAppDetector]. The window is only ever added
 * while the user has switched floating controls on and `Settings.canDrawOverlays` is
 * true; it is `FLAG_NOT_TOUCH_MODAL` and `FLAG_NOT_FOCUSABLE` so the app below keeps
 * every touch, key and focus outside the controls' own bounds.
 *
 * Responsibilities:
 *
 *  - SYSTEM_ALERT_WINDOW gating (re-checked on every state change; no work-arounds)
 *  - Luma-owned floating controls (Compose in an overlay window, draggable bubble + panel)
 *  - Unsupported-app detection (Luma itself, launchers, keyboards)
 *
 * Dependencies flow inward only: this module may depend on `:core:*` but never on
 * another feature module. See docs/ARCHITECTURE.md.
 */
object OverlayIntegrationModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":integrations:overlay"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 3

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "SYSTEM_ALERT_WINDOW gating",
        "Luma-owned floating controls",
        "Unsupported-app detection",
    )
}
