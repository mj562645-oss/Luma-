package com.luma.integrations.media

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Media integration** (Phase 5).
 *
 * Other apps' media sessions through `MediaSessionManager` — visible to Luma only while
it is an enabled notification listener (the same grant the Notifications feature needs).
Now-playing metadata, playback state and transport controls (play/pause/next/previous)
for the Control Center's media card and the `MediaCommand` action. Output routing is left
to the system; Luma does not claim to switch devices.
 *
 * Dependencies flow inward only: this module may depend on `:core:*` and
 * `:integrations:*` but never on another feature module. See docs/ARCHITECTURE.md.
 */
object MediaIntegrationModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":integrations:media"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 5

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "MediaSession transport controls",
        "Now-playing metadata",
        "Observed only while a Luma surface is showing; “route-aware output” is not attempted",
    )
}
