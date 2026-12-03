package com.luma.features.keyboard

import com.luma.core.common.module.LumaModuleDescriptor

/**
 * Luma OS module — **Keyboard** (Phase 5).
 *
 * `LumaInputMethodService` is a real `InputMethodService`: Compose-rendered keys,
 * one-shot shift, a symbols layout, an emoji panel, a clipboard panel, suggestions
 * from the user's own committed words (off until the user switches learning on), and
 * haptic/sound feedback. Android binds it only after the user enables "Luma Keyboard"
 * in system settings and selects it; Luma never switches the IME itself. Everything
 * typed is handled on-device — no dictionary download, no network, no account.
 *
 * Dependencies flow inward only: this module may depend on `:core:*` and
 * `:integrations:*` but never on another feature module. See docs/ARCHITECTURE.md.
 */
object KeyboardModule : LumaModuleDescriptor {

    /** Stable identifier used by the module registry and analytics-free diagnostics. */
    override val name: String = ":features:keyboard"

    /** The delivery phase in which this module becomes functional. */
    override val plannedPhase: Int = 5

    /** Human readable responsibilities, surfaced in Settings → About → Modules. */
    override val responsibilities: List<String> = listOf(
        "InputMethodService host bound by the system only after user enablement",
        "Compose key layouts (letters, symbols, emoji, clipboard) and one-shot shift",
        "Suggestions from the user's own committed words (opt-in, bounded, on-device, clearable)",
        "Key feedback (haptics, sound) and height from Luma's settings document",
    )
}
