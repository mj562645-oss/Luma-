package com.luma.integrations.notifications

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Notification integration** (Phase 5).
 *
 * The `NotificationListenerService` host (`LumaNotificationListener`), bound by Android
only once the user has granted notification access, and `NotificationFeed`, the
process-wide holder that maps `StatusBarNotification`s into Luma's own model (what the
shade shows: app, time, title, text, action titles) and keeps the PendingIntents behind
the module boundary. No wake lock, no polling, nothing leaves the device.
 *
 * Dependencies flow inward only: this module may depend on `:core:*` and
 * `:integrations:*` but never on another feature module. See docs/ARCHITECTURE.md.
 */
object NotificationIntegrationModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":integrations:notifications"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 5

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "NotificationListenerService host (user-enabled via system Settings)",
        "Listener authorisation state",
        "Snapshot mapping + bounded history; open/dismiss through the system",
    )
}
