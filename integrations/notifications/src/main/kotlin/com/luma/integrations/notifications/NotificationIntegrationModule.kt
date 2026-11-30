package com.luma.integrations.notifications

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Scaffolded Luma OS module — **Notifications**.
 *
 * This module is part of the Phase 1 foundation: the Gradle wiring, namespace and
 * public surface are in place so later phases can grow real features without
 * restructuring the build. It intentionally contains no functional code yet.
 *
 * Planned responsibilities (Phase 5):
 *
 *  - NotificationListenerService host
 *  - Listener authorisation state
 *  - Snapshot mapping
 *
 * Dependencies flow inward only: this module may depend on `:core:*` but never on
 * another feature module. See docs/ARCHITECTURE.md.
 */
object NotificationIntegrationModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":integrations:notifications"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 5

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "NotificationListenerService host",
        "Listener authorisation state",
        "Snapshot mapping",
    )
}
