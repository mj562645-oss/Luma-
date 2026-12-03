package com.luma.core.preferences

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.device.DeviceClass
import com.luma.core.glass.capabilities.GlassCapabilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LumaSettingsMapperTest {

    @Test
    fun `empty preferences map to defaults`() {
        val settings = LumaSettingsMapper.fromPreferences(mutablePreferencesOf())

        assertEquals(LumaSettings(), settings)
        assertTrue(settings.appGlass.enabled)
        assertNull(settings.appGlass.profileOverride)
        assertEquals(ThemeMode.SYSTEM, settings.appearance.themeMode)
        assertFalse(settings.onboarding.completed)
    }

    @Test
    fun `round trip preserves every field`() {
        val original = LumaSettings(
            appGlass = AppGlassSettings(
                enabled = false,
                profileOverride = RenderingProfile.ULTRA,
                preset = GlassPreset.FROSTED,
                tuning = GlassTuning(
                    intensity = 0.9f,
                    blur = 0.1f,
                    transparency = 0.7f,
                    refraction = 0.25f,
                    edgeHighlights = 0.4f,
                    dynamicTint = 0.85f,
                ),
                excludedPackages = setOf("com.example.one", "com.example.two"),
                floatingControlsEnabled = true,
                perAppPresets = mapOf("com.example.reader" to GlassPreset.PROMINENT),
            ),
            appearance = AppearanceSettings(
                themeMode = ThemeMode.DARK,
                dynamicColor = false,
                launcherWallpaper = WallpaperMode.SYSTEM,
            ),
            onboarding = OnboardingState(completed = true, completedVersion = 3),
        )

        val restored = LumaSettingsMapper.fromPreferences(
            LumaSettingsMapper.toPreferences(original),
        )

        assertEquals(original, restored)
    }

    @Test
    fun `unknown profile name degrades to auto instead of crashing`() {
        val preferences = mutablePreferencesOf(
            LumaSettingsKeys.APP_GLASS_PROFILE to "TURBO",
        )

        val settings = LumaSettingsMapper.fromPreferences(preferences)

        assertNull(settings.appGlass.profileOverride)
    }

    @Test
    fun `profile auto marker maps to a null override`() {
        val preferences = mutablePreferencesOf(
            LumaSettingsKeys.APP_GLASS_PROFILE to LumaSettingsKeys.PROFILE_AUTO,
        )

        assertNull(LumaSettingsMapper.fromPreferences(preferences).appGlass.profileOverride)
    }

    @Test
    fun `unknown theme mode degrades to system`() {
        val preferences = mutablePreferencesOf(LumaSettingsKeys.THEME_MODE to "OLED")

        assertEquals(ThemeMode.SYSTEM, LumaSettingsMapper.fromPreferences(preferences).appearance.themeMode)
    }

    @Test
    fun `out of range glass dials are clamped on read`() {
        val preferences = mutablePreferencesOf(
            LumaSettingsKeys.GLASS_INTENSITY to 5f,
            LumaSettingsKeys.GLASS_BLUR to -3f,
            LumaSettingsKeys.GLASS_TRANSPARENCY to 12f,
        )

        val tuning = LumaSettingsMapper.fromPreferences(preferences).appGlass.tuning

        assertEquals(1f, tuning.intensity, 0.0001f)
        assertEquals(0f, tuning.blur, 0.0001f)
        assertEquals(0.8f, tuning.transparency, 0.0001f)
    }

    @Test
    fun `future schema version is not misread as current`() {
        val preferences = mutablePreferencesOf(LumaSettingsKeys.SCHEMA_VERSION to 99)

        val settings = LumaSettingsMapper.fromPreferences(preferences)

        assertTrue(settings.schemaVersion <= LumaSettings.CURRENT_SCHEMA_VERSION)
    }

    @Test
    fun `toPreferences writes the schema version marker`() {
        val preferences = LumaSettingsMapper.toPreferences(LumaSettings())

        assertEquals(LumaSettings.CURRENT_SCHEMA_VERSION, preferences[LumaSettingsKeys.SCHEMA_VERSION])
    }

    // ---- Material presets (schema v2) ----

    @Test
    fun `default preset is regular and round trips by name`() {
        assertEquals(GlassPreset.REGULAR, LumaSettingsMapper.fromPreferences(mutablePreferencesOf()).appGlass.preset)

        val preferences = LumaSettingsMapper.toPreferences(LumaSettings(appGlass = AppGlassSettings(preset = GlassPreset.PROMINENT)))
        assertEquals("PROMINENT", preferences[LumaSettingsKeys.APP_GLASS_PRESET])
        assertEquals(
            GlassPreset.PROMINENT,
            LumaSettingsMapper.fromPreferences(preferences).appGlass.preset,
        )
    }

    @Test
    fun `a schema v1 document without a preset key reads as regular`() {
        val v1 = mutablePreferencesOf(
            LumaSettingsKeys.SCHEMA_VERSION to 1,
            LumaSettingsKeys.APP_GLASS_ENABLED to true,
            LumaSettingsKeys.GLASS_BLUR to 0.9f,
        )

        val settings = LumaSettingsMapper.fromPreferences(v1)

        assertEquals(1, settings.schemaVersion)
        assertEquals(GlassPreset.REGULAR, settings.appGlass.preset)
        assertEquals(0.9f, settings.appGlass.tuning.blur, 0.0001f)
    }

    @Test
    fun `writing a v1 document upgrades the stored schema version`() {
        val v1 = mutablePreferencesOf(LumaSettingsKeys.SCHEMA_VERSION to 1)
        val upgraded = LumaSettingsMapper.toPreferences(LumaSettingsMapper.fromPreferences(v1))

        assertEquals(LumaSettings.CURRENT_SCHEMA_VERSION, upgraded[LumaSettingsKeys.SCHEMA_VERSION])
        assertEquals("REGULAR", upgraded[LumaSettingsKeys.APP_GLASS_PRESET])
    }

    @Test
    fun `unknown preset name degrades to regular instead of crashing`() {
        val preferences = mutablePreferencesOf(LumaSettingsKeys.APP_GLASS_PRESET to "CRYSTAL")

        assertEquals(GlassPreset.REGULAR, LumaSettingsMapper.fromPreferences(preferences).appGlass.preset)
    }

    @Test
    fun `a schema v2 document without the phase 3 keys reads as floating controls off`() {
        val v2 = mutablePreferencesOf(
            LumaSettingsKeys.SCHEMA_VERSION to 2,
            LumaSettingsKeys.APP_GLASS_PRESET to "CLEAR",
        )

        val appGlass = LumaSettingsMapper.fromPreferences(v2).appGlass

        assertEquals(2, LumaSettingsMapper.fromPreferences(v2).schemaVersion)
        assertFalse(appGlass.floatingControlsEnabled)
        assertTrue(appGlass.perAppPresets.isEmpty())
        assertEquals(GlassPreset.CLEAR, appGlass.preset)
    }

    @Test
    fun `per app presets round trip by name`() {
        val preferences = LumaSettingsMapper.toPreferences(
            LumaSettings(appGlass = AppGlassSettings(perAppPresets = mapOf("com.example.reader" to GlassPreset.PROMINENT))),
        )

        assertEquals(setOf("com.example.reader=PROMINENT"), preferences[LumaSettingsKeys.APP_GLASS_PER_APP_PRESETS])
        val restored = LumaSettingsMapper.fromPreferences(preferences).appGlass.perAppPresets
        assertEquals(mapOf("com.example.reader" to GlassPreset.PROMINENT), restored)
    }

    @Test
    fun `malformed per app preset entries are dropped instead of crashing`() {
        val entries = setOf(
            "com.example.ok=CLEAR",
            "com.example.unknown=CRYSTAL",
            "no-delimiter",
            "=PROMINENT",
            "com.example.empty=",
        )

        val decoded = LumaSettingsMapper.decodePerAppPresets(entries)

        assertEquals(mapOf("com.example.ok" to GlassPreset.CLEAR), decoded)
        assertTrue(LumaSettingsMapper.decodePerAppPresets(null).isEmpty())
        assertTrue(LumaSettingsMapper.decodePerAppPresets(emptySet()).isEmpty())
    }

    @Test
    fun `writing a v2 document upgrades the stored schema version and writes the phase 3 defaults`() {
        val v2 = mutablePreferencesOf(LumaSettingsKeys.SCHEMA_VERSION to 2)
        val upgraded = LumaSettingsMapper.toPreferences(LumaSettingsMapper.fromPreferences(v2))

        assertEquals(LumaSettings.CURRENT_SCHEMA_VERSION, upgraded[LumaSettingsKeys.SCHEMA_VERSION])
        assertEquals(false, upgraded[LumaSettingsKeys.APP_GLASS_FLOATING_CONTROLS])
        assertEquals(emptySet<String>(), upgraded[LumaSettingsKeys.APP_GLASS_PER_APP_PRESETS])
    }

    @Test
    fun `a schema v3 document without the wallpaper key reads as the luma backdrop`() {
        val v3 = mutablePreferencesOf(LumaSettingsKeys.SCHEMA_VERSION to 3, LumaSettingsKeys.THEME_MODE to "LIGHT")

        val appearance = LumaSettingsMapper.fromPreferences(v3).appearance

        assertEquals(WallpaperMode.LUMA, appearance.launcherWallpaper)
        assertEquals(ThemeMode.LIGHT, appearance.themeMode)
        assertEquals(LumaSettings.CURRENT_SCHEMA_VERSION, LumaSettingsMapper.toPreferences(LumaSettingsMapper.fromPreferences(v3))[LumaSettingsKeys.SCHEMA_VERSION])
    }

    @Test
    fun `unknown wallpaper mode degrades to luma instead of crashing`() {
        val preferences = mutablePreferencesOf(LumaSettingsKeys.LAUNCHER_WALLPAPER to "PARALLAX")

        assertEquals(WallpaperMode.LUMA, LumaSettingsMapper.fromPreferences(preferences).appearance.launcherWallpaper)
        assertEquals("SYSTEM", LumaSettingsMapper.toPreferences(LumaSettings(appearance = AppearanceSettings(launcherWallpaper = WallpaperMode.SYSTEM)))[LumaSettingsKeys.LAUNCHER_WALLPAPER])
    }

    @Test
    fun `effective profile clamps the override or follows the recommendation`() {
        val liteOnly = GlassCapabilities(
            sdkInt = 30,
            supportsBackdropBlur = false,
            supportsCrossWindowBlur = false,
            supportsSaturationFilter = false,
            supportsShadows = true,
            isHardwareAccelerated = true,
            isLowRamDevice = false,
            isPowerSaveMode = false,
            memoryClassMb = 256,
            densityDpi = 420,
            deviceClass = DeviceClass.MID,
            maxSupportedProfile = RenderingProfile.LITE,
        )

        // An override the device cannot honour is clamped, never passed through.
        assertEquals(
            RenderingProfile.LITE,
            AppGlassSettings(profileOverride = RenderingProfile.ULTRA).effectiveProfile(liteOnly, RenderingProfile.LITE),
        )
        // "Auto" follows the recommendation.
        assertEquals(
            RenderingProfile.BALANCED,
            AppGlassSettings(profileOverride = null).effectiveProfile(liteOnly, RenderingProfile.BALANCED),
        )
    }

    @Test
    fun `effective tuning applies the preset on top of the dials when enabled`() {
        val settings = AppGlassSettings(preset = GlassPreset.CLEAR, tuning = GlassTuning.DEFAULT)

        assertEquals(GlassPreset.CLEAR.apply(GlassTuning.DEFAULT), settings.effectiveTuning())
    }

    @Test
    fun `effective tuning is a flat panel when app glass is off whatever the preset`() {
        val settings = AppGlassSettings(enabled = false, preset = GlassPreset.PROMINENT)

        assertEquals(GlassTuning.DISABLED, settings.effectiveTuning())
        assertTrue(settings.effectiveTuning().isEffectivelyDisabled)
    }

    @Test
    fun `regular preset leaves the dials untouched`() {
        assertEquals(GlassTuning.DEFAULT, AppGlassSettings().effectiveTuning())
    }

    @Test
    fun `a v4 document reads ambient defaults and v5 round trips`() {
        val v4 = documentWithout(
            LumaSettingsKeys.AMBIENT_BACKGROUND,
            LumaSettingsKeys.AMBIENT_KEEP_SCREEN_ON,
        )
        val read = LumaSettingsMapper.fromPreferences(v4)
        assertEquals(AmbientBackground.PLAIN, read.ambient.background)
        assertFalse(read.ambient.keepScreenOn)

        val unknown = v4.toMutable().apply {
            this[LumaSettingsKeys.AMBIENT_BACKGROUND] = "AURORA_ANIMATED"
        }
        assertEquals(AmbientBackground.PLAIN, LumaSettingsMapper.fromPreferences(unknown).ambient.background)

        val stored = LumaSettingsMapper.toPreferences(
            LumaSettings(ambient = AmbientSettings(background = AmbientBackground.DIM_GRADIENT, keepScreenOn = true)),
        )
        val restored = LumaSettingsMapper.fromPreferences(stored)
        assertEquals(AmbientBackground.DIM_GRADIENT, restored.ambient.background)
        assertTrue(restored.ambient.keepScreenOn)
        assertEquals(LumaSettings.CURRENT_SCHEMA_VERSION, restored.schemaVersion)
    }

    @Test
    fun `a v7 document keeps the ambient clock off the lock screen and v8 round trips`() {
        // v7 predates `ambient.showOverLock`; the key is simply absent, and absent means off.
        val v7 = documentWithout(LumaSettingsKeys.AMBIENT_SHOW_OVER_LOCK)
        assertFalse(LumaSettingsMapper.fromPreferences(v7).ambient.showOverLock)

        val stored = LumaSettingsMapper.toPreferences(
            LumaSettings(ambient = AmbientSettings(background = AmbientBackground.PLAIN, keepScreenOn = false, showOverLock = true)),
        )
        assertTrue(stored[LumaSettingsKeys.AMBIENT_SHOW_OVER_LOCK] == true)
        val restored = LumaSettingsMapper.fromPreferences(stored)
        assertTrue(restored.ambient.showOverLock)
        assertEquals(8, LumaSettings.CURRENT_SCHEMA_VERSION)
        assertEquals(LumaSettings.CURRENT_SCHEMA_VERSION, restored.schemaVersion)
    }

    @Test
    fun `a v5 document reads keyboard defaults and v6 clamps the height`() {
        val v5 = documentWithout(
            LumaSettingsKeys.KEYBOARD_HEIGHT_DP,
            LumaSettingsKeys.KEYBOARD_HAPTICS,
            LumaSettingsKeys.KEYBOARD_LEARN_WORDS,
        )
        val read = LumaSettingsMapper.fromPreferences(v5)
        assertEquals(KeyboardSettings(), read.keyboard)
        assertFalse("learning must be opt-in", read.keyboard.learnWords)

        val absurd = LumaSettingsMapper.toPreferences(LumaSettings(keyboard = KeyboardSettings(heightDp = 9_999, learnWords = true)))
        val restored = LumaSettingsMapper.fromPreferences(absurd)
        assertEquals(KeyboardSettings.MAX_HEIGHT_DP, restored.keyboard.heightDp)
        assertTrue(restored.keyboard.learnWords)
    }

    /** A document as an older build would have left it: current shape minus the given keys. */
    private fun documentWithout(vararg keys: androidx.datastore.preferences.core.Preferences.Key<*>): androidx.datastore.preferences.core.Preferences =
        LumaSettingsMapper.toPreferences(LumaSettings()).toMutable().apply {
            keys.forEach { remove(it) }
        }

    /** A writable copy. DataStore exposes no conversion, and `set` needs a concrete key type, hence the cast. */
    private fun androidx.datastore.preferences.core.Preferences.toMutable(): androidx.datastore.preferences.core.MutablePreferences =
        androidx.datastore.preferences.core.mutablePreferencesOf().also { copy ->
            asMap().forEach { (key, value) ->
                @Suppress("UNCHECKED_CAST")
                val typed = key as androidx.datastore.preferences.core.Preferences.Key<Any>
                copy[typed] = value
            }
        }

    @Test
    fun `a v6 document reads the schedule as disabled and v7 round-trips it`() {
        val v6 = documentWithout(
            LumaSettingsKeys.SCHEDULE_ENABLED,
            LumaSettingsKeys.SCHEDULE_DAY_START,
            LumaSettingsKeys.SCHEDULE_EVENING_PROFILE,
        )
        val read = LumaSettingsMapper.fromPreferences(v6)
        assertEquals(RenderingSchedule(), read.schedule)
        org.junit.Assert.assertFalse("scheduling must be opt-in", read.schedule.enabled)

        val on = LumaSettings(
            schedule = RenderingSchedule(enabled = true, dayStartMinutes = 6 * 60 + 30, dayProfile = "ULTRA", eveningStartMinutes = 21 * 60, eveningProfile = "LITE"),
        )
        val restored = LumaSettingsMapper.fromPreferences(LumaSettingsMapper.toPreferences(on))
        assertEquals(on.schedule, restored.schedule)
        assertEquals(LumaSettings.CURRENT_SCHEMA_VERSION, restored.schemaVersion)

        val clamped = LumaSettingsMapper.fromPreferences(
            LumaSettingsMapper.toPreferences(LumaSettings()).toMutable().apply {
                this[LumaSettingsKeys.SCHEDULE_DAY_START] = 99_999
            },
        )
        assertEquals(RenderingSchedule.MINUTES_PER_DAY, clamped.schedule.dayStartMinutes)
    }
}
