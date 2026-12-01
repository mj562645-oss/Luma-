package com.luma.features.appglass

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **AppGlass** (functional since Phase 3).
 *
 * Holds the Glass Layer's compatibility registry: the pure decision of what Luma does
 * for each installed app ([AppGlassRegistry]), built on the shared support tiers from
 * `:core:glass-layer`. Per-app configuration (exclusions, per-app presets) is persisted
 * through `:core:preferences`; native SDK integration is the manifest-metadata contract
 * in `GlassLayerContract`; the glass rendering adapter for third-party apps is Luma's
 * own floating controls in `:integrations:overlay`.
 *
 * Responsibilities:
 *
 *  - Compatibility registry ([AppGlassRegistry], [AppGlassMode])
 *  - Per-app visual configuration (exclusions, per-app preset overrides)
 *  - Glass rendering adapters (delegated to `:integrations:overlay`)
 *  - Native SDK integration points (delegated to `GlassLayerContract`)
 *
 * Dependencies flow inward only: this module may depend on `:core:*` but never on
 * another feature module. See docs/ARCHITECTURE.md.
 */
object AppGlassModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":features:app-glass"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 3

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "Compatibility registry",
        "Per-app visual configuration",
        "Glass rendering adapters",
        "Native SDK integration points",
    )
}
