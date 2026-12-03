package com.luma.core.preferences

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

/**
 * Every DataStore key Luma OS writes.
 *
 * Keys live in one object so a rename is a single, greppable change and so the
 * mapping code cannot silently invent a new key that nothing else reads.
 */
internal object LumaSettingsKeys {
    val SCHEMA_VERSION: Preferences.Key<Int> = intPreferencesKey("schema_version")

    // App Glass
    val APP_GLASS_ENABLED: Preferences.Key<Boolean> = booleanPreferencesKey("app_glass_enabled")
    val APP_GLASS_PROFILE: Preferences.Key<String> = stringPreferencesKey("app_glass_profile")
    /** Schema v2. Absent in a v1 document → [GlassPreset.REGULAR]. */
    val APP_GLASS_PRESET: Preferences.Key<String> = stringPreferencesKey("app_glass_preset")
    val GLASS_INTENSITY: Preferences.Key<Float> = floatPreferencesKey("glass_intensity")
    val GLASS_BLUR: Preferences.Key<Float> = floatPreferencesKey("glass_blur")
    val GLASS_TRANSPARENCY: Preferences.Key<Float> = floatPreferencesKey("glass_transparency")
    val GLASS_REFRACTION: Preferences.Key<Float> = floatPreferencesKey("glass_refraction")
    val GLASS_EDGE_HIGHLIGHTS: Preferences.Key<Float> = floatPreferencesKey("glass_edge_highlights")
    val GLASS_DYNAMIC_TINT: Preferences.Key<Float> = floatPreferencesKey("glass_dynamic_tint")
    val APP_GLASS_EXCLUDED_PACKAGES: Preferences.Key<Set<String>> =
        stringSetPreferencesKey("app_glass_excluded_packages")
    /** Schema v3. Absent in a v1/v2 document → floating controls off, no per-app presets. */
    val APP_GLASS_FLOATING_CONTROLS: Preferences.Key<Boolean> =
        booleanPreferencesKey("app_glass_floating_controls")
    /** Schema v3. Entries are `package=PRESET_NAME`; anything unparsable is dropped on read. */
    val APP_GLASS_PER_APP_PRESETS: Preferences.Key<Set<String>> =
        stringSetPreferencesKey("app_glass_per_app_presets")

    // Appearance
    val THEME_MODE: Preferences.Key<String> = stringPreferencesKey("theme_mode")
    val DYNAMIC_COLOR: Preferences.Key<Boolean> = booleanPreferencesKey("dynamic_color")
    /** Schema v4. Absent in a v1–v3 document → [WallpaperMode.LUMA]. */
    val LAUNCHER_WALLPAPER: Preferences.Key<String> = stringPreferencesKey("launcher_wallpaper")

    // Onboarding
    /** Phase 5. `AmbientBackground` name; missing/unknown reads as PLAIN. */
    val AMBIENT_BACKGROUND: Preferences.Key<String> = stringPreferencesKey("ambient_background")
    val AMBIENT_KEEP_SCREEN_ON: Preferences.Key<Boolean> = booleanPreferencesKey("ambient_keep_screen_on")
    /** Schema v8. Absent in a v1–v7 document → the Ambient clock does not show over the lock screen. */
    val AMBIENT_SHOW_OVER_LOCK: Preferences.Key<Boolean> = booleanPreferencesKey("ambient_show_over_lock")

    /** Phase 5. Keyboard; missing keys read as [KeyboardSettings] defaults. */
    val KEYBOARD_HEIGHT_DP: Preferences.Key<Int> = intPreferencesKey("keyboard_height_dp")
    val KEYBOARD_HAPTICS: Preferences.Key<Boolean> = booleanPreferencesKey("keyboard_haptics")
    val KEYBOARD_SOUND: Preferences.Key<Boolean> = booleanPreferencesKey("keyboard_sound")
    val KEYBOARD_LEARN_WORDS: Preferences.Key<Boolean> = booleanPreferencesKey("keyboard_learn_words")
    val KEYBOARD_CLIPBOARD_KEY: Preferences.Key<Boolean> = booleanPreferencesKey("keyboard_clipboard_key")

    /** Phase 6. Scheduled rendering profile; missing keys read as [RenderingSchedule] defaults (off). */
    val SCHEDULE_ENABLED: Preferences.Key<Boolean> = booleanPreferencesKey("schedule_enabled")
    val SCHEDULE_DAY_START: Preferences.Key<Int> = intPreferencesKey("schedule_day_start")
    val SCHEDULE_DAY_PROFILE: Preferences.Key<String> = stringPreferencesKey("schedule_day_profile")
    val SCHEDULE_EVENING_START: Preferences.Key<Int> = intPreferencesKey("schedule_evening_start")
    val SCHEDULE_EVENING_PROFILE: Preferences.Key<String> = stringPreferencesKey("schedule_evening_profile")

    val ONBOARDING_COMPLETED: Preferences.Key<Boolean> = booleanPreferencesKey("onboarding_completed")
    val ONBOARDING_VERSION: Preferences.Key<Int> = intPreferencesKey("onboarding_version")

    /** Marker for "follow the device recommendation" rather than a pinned profile. */
    const val PROFILE_AUTO = "AUTO"
}
