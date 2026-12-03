package com.luma.core.preferences

import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile

/** How the app follows (or overrides) the system dark theme setting. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * What sits behind the launcher's home screens — and therefore which kind of glass it
 * can draw.
 *
 *  - [LUMA]: Luma's own procedural backdrop, drawn inside its window, so glass surfaces
 *    can blur it for real.
 *  - [SYSTEM]: the live wallpaper, composited by the system *behind* Luma's window.
 *    Android gives an app no access to that layer, so home-screen glass then uses the
 *    simulated-depth material (legible tint, highlight, shadow — no blur). The settings
 *    sheet says so; Luma does not pretend to blur what it cannot sample.
 */
enum class WallpaperMode { LUMA, SYSTEM }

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
     * The rendering profile to use: the stored override clamped against the device's
     * real capabilities, or the device recommendation when the user chose "Auto". The
     * one place Luma's shell and the launcher both resolve it, so they can never disagree.
     */
    fun effectiveProfile(capabilities: com.luma.core.glass.capabilities.GlassCapabilities, recommended: RenderingProfile): RenderingProfile =
        profileOverride?.let { capabilities.clamp(it) } ?: recommended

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
    /** Phase 4. Backdrop behind the launcher's home screens; see [WallpaperMode]. */
    val launcherWallpaper: WallpaperMode = WallpaperMode.LUMA,
)

/** What sits behind Luma's ambient clock. Plain black is the cheapest thing a screen can draw. */
enum class AmbientBackground { PLAIN, DIM_GRADIENT }

/** Phase 5. Ambient clock preferences. */
data class AmbientSettings(
    val background: AmbientBackground = AmbientBackground.PLAIN,
    /**
     * Keep the screen on while the ambient screen is showing (a window flag, not a
     * wake lock, and only while the user has this screen open — Android gives an app
     * nothing once the screen is off).
     */
    val keepScreenOn: Boolean = false,
    /**
     * Phase 10 (schema v8). Keep the Ambient clock visible on top of Android's lock
     * screen (`Activity.setShowWhenLocked`, Android 8.1+) for as long as this screen is
     * open. The keyguard stays the system's: unlocking is still Android's own step.
     */
    val showOverLock: Boolean = false,
)

/**
 * Phase 5. Luma Keyboard preferences. Learning the user's words is off by default: it
 * is the only setting that stores what the user typed, and only on this device.
 */
data class KeyboardSettings(
    val heightDp: Int = 260,
    val hapticFeedback: Boolean = true,
    val soundOnKeyPress: Boolean = false,
    /** Learn committed words for suggestions (on-device, bounded, clearable). Default off. */
    val learnWords: Boolean = false,
    val showClipboardKey: Boolean = true,
) {
    companion object {
        const val MIN_HEIGHT_DP = 200
        const val MAX_HEIGHT_DP = 340
    }
}

/**
 * Phase 6. Switch the rendering profile automatically at two times of day — e.g. LITE
 * glass overnight, BALANCED by day. Times are minutes after midnight in the device's
 * local zone; the switch is delivered by Android's alarm manager, so on Android 12+
 * without the "Alarms & reminders" grant it may be a few minutes late (the settings
 * screen says which). Off by default.
 */
data class RenderingSchedule(
    val enabled: Boolean = false,
    val dayStartMinutes: Int = 7 * 60,
    val dayProfile: String = "BALANCED",
    val eveningStartMinutes: Int = 22 * 60,
    val eveningProfile: String = "LITE",
) {
    init {
        require(dayStartMinutes in 0..MINUTES_PER_DAY) { "dayStartMinutes out of range" }
        require(eveningStartMinutes in 0..MINUTES_PER_DAY) { "eveningStartMinutes out of range" }
    }

    companion object {
        const val MINUTES_PER_DAY = 24 * 60
    }
}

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
    val ambient: AmbientSettings = AmbientSettings(),
    val keyboard: KeyboardSettings = KeyboardSettings(),
    val schedule: RenderingSchedule = RenderingSchedule(),
    val onboarding: OnboardingState = OnboardingState(),
) {
    companion object {
        /**
         * Shape of the persisted document.
         *  - 1: Phase 1 foundation.
         *  - 2: adds `appGlass.preset` (additive; a v1 document reads as REGULAR).
         *  - 3: adds `appGlass.floatingControlsEnabled` and `appGlass.perAppPresets`
         *    (additive; a v2 document reads as off / empty).
         *  - 4: adds `appearance.launcherWallpaper` (additive; a v3 document reads as LUMA).
         *  - 5: adds `ambient.background` and `ambient.keepScreenOn` (additive; a v4
         *    document reads as PLAIN / off).
         *  - 6: adds the `keyboard.*` block (additive; a v5 document reads as defaults,
         *    learning off).
         *  - 7: adds the `schedule.*` block (additive; a v6 document reads as disabled).
         *  - 8: adds `ambient.showOverLock` (additive; a v7 document reads as off).
         */
        const val CURRENT_SCHEMA_VERSION = 8
        /** Bumped when the onboarding copy changes enough to re-show it. */
        const val ONBOARDING_VERSION = 1
    }
}
