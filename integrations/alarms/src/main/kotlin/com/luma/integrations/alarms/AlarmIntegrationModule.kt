package com.luma.integrations.alarms

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Scaffolded Luma OS module — **Alarms**.
 *
 * This module is part of the Phase 1 foundation: the Gradle wiring, namespace and
 * public surface are in place so later phases can grow real features without
 * restructuring the build. It intentionally contains no functional code yet.
 *
 * Planned responsibilities (Phase 6):
 *
 *  - AlarmClock contract intents
 *  - Exact-alarm permission gating
 *  - Scheduling helpers
 *
 * Dependencies flow inward only: this module may depend on `:core:*` but never on
 * another feature module. See docs/ARCHITECTURE.md.
 */
object AlarmIntegrationModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":integrations:alarms"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 6

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "AlarmClock contract intents",
        "Exact-alarm permission gating",
        "Scheduling helpers",
    )
}
