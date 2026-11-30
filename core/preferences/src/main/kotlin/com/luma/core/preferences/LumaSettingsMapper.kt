package com.luma.core.preferences

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile

/**
 * Preferences ⇄ [LumaSettings] mapping.
 *
 * Pure Kotlin (DataStore's core types have no Android dependency), so the whole
 * read/write round trip — including "what happens when a stored value is out of
 * range or an unknown enum name appears after an app update" — is unit tested.
 *
 * Rules enforced here:
 *  - unknown enum names degrade to the default, never crash;
 *  - every glass dial is clamped through [GlassTuning.coerced];
 *  - a future [LumaSettings.schemaVersion] is downgraded rather than misread.
 */
object LumaSettingsMapper {

    fun fromPreferences(preferences: Preferences): LumaSettings {
        val tuning = GlassTuning(
            intensity = preferences[LumaSettingsKeys.GLASS_INTENSITY] ?: GlassTuning.DEFAULT.intensity,
            blur = preferences[LumaSettingsKeys.GLASS_BLUR] ?: GlassTuning.DEFAULT.blur,
            transparency = preferences[LumaSettingsKeys.GLASS_TRANSPARENCY]
                ?: GlassTuning.DEFAULT.transparency,
            refraction = preferences[LumaSettingsKeys.GLASS_REFRACTION] ?: GlassTuning.DEFAULT.refraction,
            edgeHighlights = preferences[LumaSettingsKeys.GLASS_EDGE_HIGHLIGHTS]
                ?: GlassTuning.DEFAULT.edgeHighlights,
            dynamicTint = preferences[LumaSettingsKeys.GLASS_DYNAMIC_TINT] ?: GlassTuning.DEFAULT.dynamicTint,
        ).coerced()

        val storedProfile = preferences[LumaSettingsKeys.APP_GLASS_PROFILE]
        val profileOverride = when {
            storedProfile == null || storedProfile == LumaSettingsKeys.PROFILE_AUTO -> null
            else -> RenderingProfile.fromNameOrNull(storedProfile)
        }

        val storedTheme = preferences[LumaSettingsKeys.THEME_MODE]
        val themeMode = ThemeMode.entries.firstOrNull { it.name == storedTheme } ?: ThemeMode.SYSTEM

        val storedVersion = preferences[LumaSettingsKeys.SCHEMA_VERSION] ?: 0
        val schemaVersion = storedVersion.coerceAtMost(LumaSettings.CURRENT_SCHEMA_VERSION)

        return LumaSettings(
            schemaVersion = schemaVersion,
            appGlass = AppGlassSettings(
                enabled = preferences[LumaSettingsKeys.APP_GLASS_ENABLED] ?: true,
                profileOverride = profileOverride,
                tuning = tuning,
                excludedPackages = preferences[LumaSettingsKeys.APP_GLASS_EXCLUDED_PACKAGES]
                    ?: emptySet(),
            ),
            appearance = AppearanceSettings(
                themeMode = themeMode,
                dynamicColor = preferences[LumaSettingsKeys.DYNAMIC_COLOR] ?: true,
            ),
            onboarding = OnboardingState(
                completed = preferences[LumaSettingsKeys.ONBOARDING_COMPLETED] ?: false,
                completedVersion = preferences[LumaSettingsKeys.ONBOARDING_VERSION] ?: 0,
            ),
        )
    }

    fun toPreferences(settings: LumaSettings): Preferences = mutablePreferencesOf().apply {
        this[LumaSettingsKeys.SCHEMA_VERSION] = settings.schemaVersion

        this[LumaSettingsKeys.APP_GLASS_ENABLED] = settings.appGlass.enabled
        this[LumaSettingsKeys.APP_GLASS_PROFILE] = settings.appGlass.profileOverride?.name
            ?: LumaSettingsKeys.PROFILE_AUTO
        val tuning = settings.appGlass.tuning.coerced()
        this[LumaSettingsKeys.GLASS_INTENSITY] = tuning.intensity
        this[LumaSettingsKeys.GLASS_BLUR] = tuning.blur
        this[LumaSettingsKeys.GLASS_TRANSPARENCY] = tuning.transparency
        this[LumaSettingsKeys.GLASS_REFRACTION] = tuning.refraction
        this[LumaSettingsKeys.GLASS_EDGE_HIGHLIGHTS] = tuning.edgeHighlights
        this[LumaSettingsKeys.GLASS_DYNAMIC_TINT] = tuning.dynamicTint
        this[LumaSettingsKeys.APP_GLASS_EXCLUDED_PACKAGES] = settings.appGlass.excludedPackages

        this[LumaSettingsKeys.THEME_MODE] = settings.appearance.themeMode.name
        this[LumaSettingsKeys.DYNAMIC_COLOR] = settings.appearance.dynamicColor

        this[LumaSettingsKeys.ONBOARDING_COMPLETED] = settings.onboarding.completed
        this[LumaSettingsKeys.ONBOARDING_VERSION] = settings.onboarding.completedVersion
    }
}
