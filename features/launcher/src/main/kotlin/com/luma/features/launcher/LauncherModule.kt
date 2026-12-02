package com.luma.features.launcher

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Launcher** (Phase 4).
 *
 * Luma's home screen: a paged, adaptive app grid with a glass dock, an app drawer with
 * search, drag-to-arrange (grid, dock, remove) persisted in Room, and a Home settings
 * sheet (wallpaper, default Home, reset). The exported HOME activity itself lives in
 * `:app` (`com.luma.os.launcher.LauncherActivity`) because it needs the composition
 * root; everything it shows is here.
 *
 * Responsibilities:
 *
 *  - Default-home resolution (HOME role on Android 10+, Home settings before)
 *  - Adaptive app grid and glass dock with drag-and-drop
 *  - App library and search
 *  - Home settings: wallpaper source, reset, default Home
 *
 * Not yet: folders and widgets (Phase 5 widgets module decides the widget shape).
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
        "Adaptive app grid and glass dock",
        "Folders: drop an app onto another to make one, open, rename, unpack, remove",
        "App library and search",
        "Home settings: wallpaper, reset, default Home",
    )
}
