package com.luma.core.preferences

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.luma.core.glass.capabilities.GlassPreset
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
 *  - keys a document predates (schema v1 has no preset) fall back to their default;
 *  - a future [LumaSettings.schemaVersion] is reported as the current one rather than
 *    misread, and a fresh store is reported as current too.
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

        // A v1 document predates this key; `null` and unknown names both mean REGULAR.
        val preset = GlassPreset.fromNameOrNull(preferences[LumaSettingsKeys.APP_GLASS_PRESET])
            ?: GlassPreset.REGULAR

        val perAppPresets = decodePerAppPresets(preferences[LumaSettingsKeys.APP_GLASS_PER_APP_PRESETS])

        val storedTheme = preferences[LumaSettingsKeys.THEME_MODE]
        val themeMode = ThemeMode.entries.firstOrNull { it.name == storedTheme } ?: ThemeMode.SYSTEM

        // A v1–v3 document predates this key; `null` and unknown names both mean LUMA.
        val launcherWallpaper = WallpaperMode.entries
            .firstOrNull { it.name == preferences[LumaSettingsKeys.LAUNCHER_WALLPAPER] }
            ?: WallpaperMode.LUMA

        // A v1–v4 document predates both keys; `null` and unknown names read as PLAIN / off.
        val ambientBackground = AmbientBackground.entries
            .firstOrNull { it.name == preferences[LumaSettingsKeys.AMBIENT_BACKGROUND] }
            ?: AmbientBackground.PLAIN
        val keepScreenOn = preferences[LumaSettingsKeys.AMBIENT_KEEP_SCREEN_ON] ?: false
        // v8: a v1–v7 document predates this key and reads as off.
        val showOverLock = preferences[LumaSettingsKeys.AMBIENT_SHOW_OVER_LOCK] ?: false

        // A v1–v5 document predates the keyboard block; every missing key is a default.
        val keyboard = KeyboardSettings(
            heightDp = (preferences[LumaSettingsKeys.KEYBOARD_HEIGHT_DP] ?: KeyboardSettings().heightDp)
                .coerceIn(KeyboardSettings.MIN_HEIGHT_DP, KeyboardSettings.MAX_HEIGHT_DP),
            hapticFeedback = preferences[LumaSettingsKeys.KEYBOARD_HAPTICS] ?: true,
            soundOnKeyPress = preferences[LumaSettingsKeys.KEYBOARD_SOUND] ?: false,
            learnWords = preferences[LumaSettingsKeys.KEYBOARD_LEARN_WORDS] ?: false,
            showClipboardKey = preferences[LumaSettingsKeys.KEYBOARD_CLIPBOARD_KEY] ?: true,
        )

        // v7: absent in older documents → disabled with default times and profiles.
        val schedule = RenderingSchedule(
            enabled = preferences[LumaSettingsKeys.SCHEDULE_ENABLED] ?: false,
            dayStartMinutes = (preferences[LumaSettingsKeys.SCHEDULE_DAY_START] ?: RenderingSchedule().dayStartMinutes)
                .coerceIn(0, RenderingSchedule.MINUTES_PER_DAY),
            dayProfile = preferences[LumaSettingsKeys.SCHEDULE_DAY_PROFILE] ?: RenderingSchedule().dayProfile,
            eveningStartMinutes = (preferences[LumaSettingsKeys.SCHEDULE_EVENING_START] ?: RenderingSchedule().eveningStartMinutes)
                .coerceIn(0, RenderingSchedule.MINUTES_PER_DAY),
            eveningProfile = preferences[LumaSettingsKeys.SCHEDULE_EVENING_PROFILE] ?: RenderingSchedule().eveningProfile,
        )

        val storedVersion = preferences[LumaSettingsKeys.SCHEMA_VERSION]
            ?: LumaSettings.CURRENT_SCHEMA_VERSION
        val schemaVersion = storedVersion.coerceAtMost(LumaSettings.CURRENT_SCHEMA_VERSION)

        return LumaSettings(
            schemaVersion = schemaVersion,
            appGlass = AppGlassSettings(
                enabled = preferences[LumaSettingsKeys.APP_GLASS_ENABLED] ?: true,
                profileOverride = profileOverride,
                preset = preset,
                tuning = tuning,
                excludedPackages = preferences[LumaSettingsKeys.APP_GLASS_EXCLUDED_PACKAGES]
                    ?: emptySet(),
                // A v1/v2 document predates both keys and reads as off / empty.
                floatingControlsEnabled = preferences[LumaSettingsKeys.APP_GLASS_FLOATING_CONTROLS]
                    ?: false,
                perAppPresets = perAppPresets,
            ),
            appearance = AppearanceSettings(
                themeMode = themeMode,
                dynamicColor = preferences[LumaSettingsKeys.DYNAMIC_COLOR] ?: true,
                launcherWallpaper = launcherWallpaper,
            ),
            ambient = AmbientSettings(background = ambientBackground, keepScreenOn = keepScreenOn, showOverLock = showOverLock),
            keyboard = keyboard,
            schedule = schedule,
            onboarding = OnboardingState(
                completed = preferences[LumaSettingsKeys.ONBOARDING_COMPLETED] ?: false,
                completedVersion = preferences[LumaSettingsKeys.ONBOARDING_VERSION] ?: 0,
            ),
        )
    }

    /**
     * `package=PRESET` entries → map. Malformed entries (no `=`, empty package, unknown
     * preset name after an app update) are dropped rather than crashing the settings read.
     */
    internal fun decodePerAppPresets(entries: Set<String>?): Map<String, GlassPreset> {
        if (entries.isNullOrEmpty()) return emptyMap()
        val result = LinkedHashMap<String, GlassPreset>()
        for (entry in entries) {
            val packageName = entry.substringBefore('=', missingDelimiterValue = "")
            val preset = GlassPreset.fromNameOrNull(entry.substringAfter('=', missingDelimiterValue = ""))
            if (packageName.isNotBlank() && preset != null) result[packageName] = preset
        }
        return result
    }

    internal fun encodePerAppPresets(presets: Map<String, GlassPreset>): Set<String> =
        presets.map { (packageName, preset) -> "$packageName=${preset.name}" }.toSet()

    fun toPreferences(settings: LumaSettings): Preferences = mutablePreferencesOf().apply {
        // Always written in the current shape: every missing field above was defaulted.
        this[LumaSettingsKeys.SCHEMA_VERSION] = LumaSettings.CURRENT_SCHEMA_VERSION

        this[LumaSettingsKeys.APP_GLASS_ENABLED] = settings.appGlass.enabled
        this[LumaSettingsKeys.APP_GLASS_PROFILE] = settings.appGlass.profileOverride?.name
            ?: LumaSettingsKeys.PROFILE_AUTO
        this[LumaSettingsKeys.APP_GLASS_PRESET] = settings.appGlass.preset.name
        val tuning = settings.appGlass.tuning.coerced()
        this[LumaSettingsKeys.GLASS_INTENSITY] = tuning.intensity
        this[LumaSettingsKeys.GLASS_BLUR] = tuning.blur
        this[LumaSettingsKeys.GLASS_TRANSPARENCY] = tuning.transparency
        this[LumaSettingsKeys.GLASS_REFRACTION] = tuning.refraction
        this[LumaSettingsKeys.GLASS_EDGE_HIGHLIGHTS] = tuning.edgeHighlights
        this[LumaSettingsKeys.GLASS_DYNAMIC_TINT] = tuning.dynamicTint
        this[LumaSettingsKeys.APP_GLASS_EXCLUDED_PACKAGES] = settings.appGlass.excludedPackages
        this[LumaSettingsKeys.APP_GLASS_FLOATING_CONTROLS] = settings.appGlass.floatingControlsEnabled
        this[LumaSettingsKeys.APP_GLASS_PER_APP_PRESETS] = encodePerAppPresets(settings.appGlass.perAppPresets)

        this[LumaSettingsKeys.THEME_MODE] = settings.appearance.themeMode.name
        this[LumaSettingsKeys.DYNAMIC_COLOR] = settings.appearance.dynamicColor
        this[LumaSettingsKeys.LAUNCHER_WALLPAPER] = settings.appearance.launcherWallpaper.name

        this[LumaSettingsKeys.AMBIENT_BACKGROUND] = settings.ambient.background.name
        this[LumaSettingsKeys.AMBIENT_KEEP_SCREEN_ON] = settings.ambient.keepScreenOn
        this[LumaSettingsKeys.AMBIENT_SHOW_OVER_LOCK] = settings.ambient.showOverLock

        this[LumaSettingsKeys.KEYBOARD_HEIGHT_DP] = settings.keyboard.heightDp.coerceIn(
            KeyboardSettings.MIN_HEIGHT_DP,
            KeyboardSettings.MAX_HEIGHT_DP,
        )
        this[LumaSettingsKeys.KEYBOARD_HAPTICS] = settings.keyboard.hapticFeedback
        this[LumaSettingsKeys.KEYBOARD_SOUND] = settings.keyboard.soundOnKeyPress
        this[LumaSettingsKeys.KEYBOARD_LEARN_WORDS] = settings.keyboard.learnWords
        this[LumaSettingsKeys.KEYBOARD_CLIPBOARD_KEY] = settings.keyboard.showClipboardKey

        this[LumaSettingsKeys.SCHEDULE_ENABLED] = settings.schedule.enabled
        this[LumaSettingsKeys.SCHEDULE_DAY_START] = settings.schedule.dayStartMinutes
        this[LumaSettingsKeys.SCHEDULE_DAY_PROFILE] = settings.schedule.dayProfile
        this[LumaSettingsKeys.SCHEDULE_EVENING_START] = settings.schedule.eveningStartMinutes
        this[LumaSettingsKeys.SCHEDULE_EVENING_PROFILE] = settings.schedule.eveningProfile

        this[LumaSettingsKeys.ONBOARDING_COMPLETED] = settings.onboarding.completed
        this[LumaSettingsKeys.ONBOARDING_VERSION] = settings.onboarding.completedVersion
    }
}
