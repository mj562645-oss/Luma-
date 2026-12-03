package com.luma.integrations.systemui

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **SystemUi** (Phase 7.2).
 *
 * This is the one integration that cannot live inside an ordinary APK. The notification
 * shade, the status/navigation bar scrims and the Recents backdrop are drawn by
 * `com.android.systemui`; only a build signed with the ROM's platform key or whitelisted
 * as a privileged app can change them. Luma does not ship such a build and does not
 * pretend to.
 *
 * What the module holds instead is the **boundary**: [SystemUiHooks] (the contract a
 * privileged variant would implement), [SystemUiCapability] (the surfaces, so docs and
 * code agree), and [UnavailableSystemUiHooks] — the only implementation, which answers
 * "unavailable" to everything. See docs/SYSTEMUI_CONTRACT.md.
 *
 * Isolation is enforced by the build: **`:app` does not depend on this module.** It is
 * compiled and tested on its own so the seam stays real, but no class in it is reachable
 * from the shipped APK.
 *
 * Responsibilities:
 *
 *  - Privileged integration boundary ([SystemUiHooks])
 *  - SystemUI contract documentation (docs/SYSTEMUI_CONTRACT.md)
 *  - Isolation from the ordinary APK (dependency graph, not convention)
 */
object SystemUiIntegrationModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":integrations:system-ui"

    /** The phase in which the boundary was defined. No functional code is planned for the ordinary APK. */
    override val plannedPhase: Int = 7

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "Privileged integration boundary only (SystemUiHooks)",
        "SystemUI contract documentation (docs/SYSTEMUI_CONTRACT.md)",
        "Isolation from the ordinary APK — not on this APK's classpath",
    )
}
