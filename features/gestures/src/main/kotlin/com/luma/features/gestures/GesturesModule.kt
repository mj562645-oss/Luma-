package com.luma.features.gestures

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Gestures** (Phase 5).
 *
 * What the free gestures on Luma's Home do. The launcher reports a swipe down or a
double tap; the binding table in Room says which allowlisted action follows, and the
router refuses a target whose permission is missing. Only non-sensitive actions can be
bound (a gesture has no confirmation step). Swipe up is always the app drawer, left/right
change pages, and Android keeps the screen edges.
 *
 * Dependencies flow inward only: this module may depend on `:core:*` and
 * `:integrations:*` but never on another feature module. See docs/ARCHITECTURE.md.
 */
object GesturesModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":features:gestures"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 5

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "Gesture binding registry (Room), one binding per gesture",
        "Swipe-down and double-tap recognition on Home (reported by the launcher)",
        "Dispatch through the allowlisted action dispatcher",
        "Permission-aware gating: a bound target that needs a permission refuses until granted",
        "Lock screen target (Phase 10): locks through the allowlisted LockScreen action, only while Luma is a device admin",
    )
}
