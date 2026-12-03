package com.luma.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.luma.core.common.log.LumaLog
import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.lumaDataStore: DataStore<Preferences> by preferencesDataStore(name = "luma_settings")

/**
 * DataStore-backed [LumaSettingsRepository].
 *
 * Settings are stored locally in `files/datastore/luma_settings.preferences_pb`.
 * There is no cloud sync, no telemetry and no network access anywhere in this module.
 *
 * A corrupt or unreadable store yields [LumaSettings] defaults instead of an exception:
 * losing a preference is recoverable, crashing on the home screen is not.
 */
class DataStoreLumaSettingsRepository(
    context: Context,
) : LumaSettingsRepository {

    private val dataStore = context.applicationContext.lumaDataStore

    override val settings: Flow<LumaSettings> = dataStore.data
        .map(LumaSettingsMapper::fromPreferences)
        .catch { error ->
            LumaLog.e(TAG, "Settings store unreadable, falling back to defaults", error)
            emit(LumaSettings())
        }

    override suspend fun current(): LumaSettings = settings.first()

    override suspend fun updateAppGlass(transform: (AppGlassSettings) -> AppGlassSettings) {
        mutate { it.copy(appGlass = transform(it.appGlass)) }
    }

    override suspend fun updateAppearance(transform: (AppearanceSettings) -> AppearanceSettings) {
        mutate { it.copy(appearance = transform(it.appearance)) }
    }

    override suspend fun updateOnboarding(transform: (OnboardingState) -> OnboardingState) {
        mutate { it.copy(onboarding = transform(it.onboarding)) }
    }

    override suspend fun setAppGlassEnabled(enabled: Boolean) {
        updateAppGlass { it.copy(enabled = enabled) }
    }

    override suspend fun setProfileOverride(profile: RenderingProfile?) {
        updateAppGlass { it.copy(profileOverride = profile) }
    }

    override suspend fun setTuning(tuning: GlassTuning) {
        updateAppGlass { it.copy(tuning = tuning.coerced()) }
    }

    override suspend fun setPreset(preset: GlassPreset) {
        updateAppGlass { it.copy(preset = preset) }
    }

    override suspend fun setExcludedPackages(packages: Set<String>) {
        updateAppGlass { it.copy(excludedPackages = packages) }
    }

    override suspend fun setFloatingControlsEnabled(enabled: Boolean) {
        updateAppGlass { it.copy(floatingControlsEnabled = enabled) }
    }

    override suspend fun setPerAppPreset(packageName: String, preset: GlassPreset?) {
        updateAppGlass { current ->
            val next = current.perAppPresets.toMutableMap()
            if (preset == null) next.remove(packageName) else next[packageName] = preset
            current.copy(perAppPresets = next)
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        updateAppearance { it.copy(themeMode = mode) }
    }

    override suspend fun setLauncherWallpaper(mode: WallpaperMode) {
        updateAppearance { it.copy(launcherWallpaper = mode) }
    }

    override suspend fun updateAmbient(transform: (AmbientSettings) -> AmbientSettings) {
        mutate { it.copy(ambient = transform(it.ambient)) }
    }

    override suspend fun setAmbientBackground(background: AmbientBackground) {
        updateAmbient { it.copy(background = background) }
    }

    override suspend fun setAmbientKeepScreenOn(keepOn: Boolean) {
        updateAmbient { it.copy(keepScreenOn = keepOn) }
    }

    override suspend fun setAmbientShowOverLock(show: Boolean) {
        updateAmbient { it.copy(showOverLock = show) }
    }

    override suspend fun updateKeyboard(transform: (KeyboardSettings) -> KeyboardSettings) {
        mutate { it.copy(keyboard = transform(it.keyboard)) }
    }

    override suspend fun updateSchedule(transform: (RenderingSchedule) -> RenderingSchedule) {
        mutate { it.copy(schedule = transform(it.schedule)) }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        updateAppearance { it.copy(dynamicColor = enabled) }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        updateOnboarding {
            it.copy(
                completed = completed,
                completedVersion = if (completed) LumaSettings.ONBOARDING_VERSION else it.completedVersion,
            )
        }
    }

    private suspend fun mutate(transform: (LumaSettings) -> LumaSettings) {
        runCatching {
            dataStore.edit { preferences ->
                val updated = transform(LumaSettingsMapper.fromPreferences(preferences))
                preferences.clear()
                // Preferences.asMap() is keyed by Preferences.Key objects; the writable form takes the key names.
                preferences.putAll(LumaSettingsMapper.toPreferences(updated).asMap().mapKeys { it.key.name })
            }
        }.onFailure { error ->
            LumaLog.e(TAG, "Failed to persist settings", error)
        }
    }

    private companion object {
        const val TAG = "LumaSettings"
    }
}
