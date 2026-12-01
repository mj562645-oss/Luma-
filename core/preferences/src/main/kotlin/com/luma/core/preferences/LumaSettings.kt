package com.luma.core.preferences

import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile

/** How the app follows (or overrides) the system dark theme setting. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * App Glass master switches and dials — Settings → Appearance → App Glass.
 *
 * Everything here is local-only. Nothing in this object is ever uploaded, and the
 * excluded-packages set is used purely to skip rendering for apps the user opted out of.
 */
data class AppGlassSettings(
    val enabled: Boolean = true,
    /**
     * `null` means "follow the device recommendation". A stored override is always
     * clamped against the device's real capabilities before it reaches a renderer.
     */
    val profileOverride: RenderingProfile? = null,
    /**
     * Named material applied on top of [tuning] — role-based offsets, see [GlassPreset].
     * [GlassPreset.REGULAR] is "no offset": the dials exactly as the user set them.
     */
    val preset: GlassPreset = GlassPreset.REGULAR,
    val tuning: GlassTuning = GlassTuning.DEFAULT,
    val excludedPackages: Set<String> = emptySet(),
    /**
     * Phase 3. Master switch for Luma's *own* floating controls over other apps.
     * Off by default: the window never appears until the user turns this on and Android
     * has granted "Display over other apps".
     */
    val floatingControlsEnabled: Boolean = false,
    /**
     * Phase 3. Per-app material override for the floating controls while they are over
     * that app (`package → preset`). Absent means "use [preset]". Needs Usage access to
     * take effect, because the layer has to know which app is in front.
     */
    val perAppPresets: Map<String, GlassPreset> = emptyMap(),
) {
    /**
     * The dials the renderer should actually receive: [GlassPreset.apply] over the user's
     * dials, or a flat panel when App Glass is switched off. Pure, so "what does this
     * setting render?" is a unit test rather than a device experiment.
     */
    fun effectiveTuning(): GlassTuning =
        if (!enabled) GlassTuning.DISABLED else preset.apply(tuning)
}

/** Appearance preferences that are not glass-specific. */
data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
)

/** First-run state. */
data class OnboardingState(
    val completed: Boolean = false,
    /** Bumped whenever the onboarding flow materially changes. */
    val completedVersion: Int = 0,
)

/** The whole persisted Luma OS settings document, versioned as one unit. */
data class LumaSettings(
    val schemaVersion: Int = LumaSettings.CURRENT_SCHEMA_VERSION,
    val appGlass: AppGlassSettings = AppGlassSettings(),
    val appearance: AppearanceSettings = AppearanceSettings(),
    val onboarding: OnboardingState = OnboardingState(),
) {
    companion object {
        /**
         * Shape of the persisted document.
         *  - 1: Phase 1 foundation.
         *  - 2: adds `appGlass.preset` (additive; a v1 document reads as REGULAR).
         *  - 3: adds `appGlass.floatingControlsEnabled` and `appGlass.perAppPresets`
         *    (additive; a v2 document reads as off / empty).
         */
        const val CURRENT_SCHEMA_VERSION = 3
        /** Bumped when the onboarding copy changes enough to re-show it. */
        const val ONBOARDING_VERSION = 1
    }
}
