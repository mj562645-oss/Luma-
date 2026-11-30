package com.luma.integrations.overlay

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Scaffolded Luma OS module — **Overlay**.
 *
 * This module is part of the Phase 1 foundation: the Gradle wiring, namespace and
 * public surface are in place so later phases can grow real features without
 * restructuring the build. It intentionally contains no functional code yet.
 *
 * Planned responsibilities (Phase 3):
 *
 *  - SYSTEM_ALERT_WINDOW gating
 *  - Luma-owned floating controls
 *  - Unsupported-app detection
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
