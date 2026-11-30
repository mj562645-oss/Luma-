package com.luma.features.launcher

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Scaffolded Luma OS module — **Launcher**.
 *
 * This module is part of the Phase 1 foundation: the Gradle wiring, namespace and
 * public surface are in place so later phases can grow real features without
 * restructuring the build. It intentionally contains no functional code yet.
 *
 * Planned responsibilities (Phase 4):
 *
 *  - Default-home resolution
 *  - Adaptive app grid
 *  - Dock and folders
 *  - App library and search
 *
 * Dependencies flow inward only: this module may depend on `:core:*` but never on
 * another feature module. See docs/ARCHITECTURE.md.
 */
object LauncherModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":features:launcher"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 4

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "Default-home resolution",
        "Adaptive app grid",
        "Dock and folders",
        "App library and search",
    )
}
