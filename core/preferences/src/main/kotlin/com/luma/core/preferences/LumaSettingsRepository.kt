package com.luma.core.preferences

import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile
import kotlinx.coroutines.flow.Flow

/**
 * Read/write access to Luma OS settings.
 *
 * Deliberately a single aggregate document rather than one repository per setting:
 * the settings screen, the glass scene and the assistant all need a consistent
 * snapshot, and a single [Flow] makes stale-mix bugs impossible.
 */
interface LumaSettingsRepository {

    /** Emits the current settings, then again after every write. Never fails. */
    val settings: Flow<LumaSettings>

    /** One-shot read, for call sites that are already in a coroutine. */
    suspend fun current(): LumaSettings

    suspend fun updateAppGlass(transform: (AppGlassSettings) -> AppGlassSettings)

    suspend fun updateAppearance(transform: (AppearanceSettings) -> AppearanceSettings)

    suspend fun updateOnboarding(transform: (OnboardingState) -> OnboardingState)

    suspend fun setAppGlassEnabled(enabled: Boolean)

    suspend fun setProfileOverride(profile: RenderingProfile?)

    suspend fun setTuning(tuning: GlassTuning)

    suspend fun setPreset(preset: GlassPreset)

    suspend fun setExcludedPackages(packages: Set<String>)

    /** Phase 3. Master switch for Luma's own floating controls over other apps. */
    suspend fun setFloatingControlsEnabled(enabled: Boolean)

    /** Phase 3. Per-app material override for the floating controls; `null` clears it. */
    suspend fun setPerAppPreset(packageName: String, preset: GlassPreset?)

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setDynamicColor(enabled: Boolean)

    /** Phase 4. What sits behind the launcher's home screens; see [WallpaperMode]. */
    suspend fun setLauncherWallpaper(mode: WallpaperMode)

    /** Phase 5. */
    suspend fun updateAmbient(transform: (AmbientSettings) -> AmbientSettings)

    suspend fun setAmbientBackground(background: AmbientBackground)

    suspend fun setAmbientKeepScreenOn(keepOn: Boolean)

    /** Phase 10. */
    suspend fun setAmbientShowOverLock(show: Boolean)

    /** Phase 5. */
    suspend fun updateKeyboard(transform: (KeyboardSettings) -> KeyboardSettings)

    /** Phase 6. */
    suspend fun updateSchedule(transform: (RenderingSchedule) -> RenderingSchedule)

    suspend fun setOnboardingCompleted(completed: Boolean)
}
