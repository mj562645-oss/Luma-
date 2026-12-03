package com.luma.features.notifications

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Notifications** (Phase 5).
 *
 * Luma's glass notification list, fed by the notification listener in
`:integrations:notifications` (which runs only after the user grants notification access).
Notifications are grouped by app, newest first; each app can be hidden in Luma (Android's
shade is untouched); dismissed notifications Luma saw go into a short, bounded, on-device
history that the user can clear. Opening or dismissing does what the shade does. Luma
cannot reply inside a notification or change another app's sound and vibration — the
list says so and links to each app's system notification settings.
 *
 * Dependencies flow inward only: this module may depend on `:core:*` and
 * `:integrations:*` but never on another feature module. See docs/ARCHITECTURE.md.
 */
object NotificationsModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":features:notifications"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 5

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "Glass notification cards grouped by app, newest first",
        "Per-app preferences: show or hide in Luma (Room); sound/vibration link to the app's system settings",
        "History of what Luma saw dismissed while listening (bounded, clearable, on-device only)",
        "Authorisation state: nothing is read until notification access is granted",
    )
}
