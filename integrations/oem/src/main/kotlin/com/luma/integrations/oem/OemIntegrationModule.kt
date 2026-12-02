package com.luma.integrations.oem

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Oem** (Phase 7.1).
 *
 * Vendor knowledge that is honest about what it is: a *registry of known limitations*
 * per manufacturer plus the system screens that fix them. It never changes a setting
 * itself — OEM screens are renamed between OS versions, so every target is resolved
 * through PackageManager before it is offered, and the app's own details page is always
 * the last fallback. See [OemRegistry] (data) and [OemGuidance] (device queries).
 *
 * Responsibilities:
 *
 *  - OEM-specific limitation registry ([OemRegistry])
 *  - Graceful degradation policy (what Luma does when a vendor kills background work:
 *    tell the user, offer the fix, keep working with reduced behaviour)
 *  - Vendor quirks ([OemProfile] flags consumed by the glass layer and launcher)
 *
 * Dependencies flow inward only: this module may depend on `:core:*` but never on
 * another feature module. See docs/ARCHITECTURE.md.
 */
object OemIntegrationModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":integrations:oem"

    /** The delivery phase in which this module became functional. */
    override val plannedPhase: Int = 7

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "OEM limitation registry and fix targets",
        "Graceful degradation policy for vendor background restrictions",
        "Vendor quirks (blur, autostart, pop-ups) consumed by the glass layer",
    )
}
