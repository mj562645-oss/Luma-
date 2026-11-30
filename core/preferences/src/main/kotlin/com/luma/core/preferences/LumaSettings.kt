package com.luma.core.preferences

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
    val tuning: GlassTuning = GlassTuning.DEFAULT,
    val excludedPackages: Set<String> = emptySet(),
)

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
        const val CURRENT_SCHEMA_VERSION = 1
        /** Bumped when the onboarding copy changes enough to re-show it. */
        const val ONBOARDING_VERSION = 1
    }
}
