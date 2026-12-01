package com.luma.features.appglass

import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.layer.AppGlassSupport
import com.luma.core.glass.layer.InstalledAppInfo
import com.luma.core.preferences.AppGlassSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppGlassRegistryTest {

    private fun app(
        pkg: String = "com.example.app",
        support: AppGlassSupport = AppGlassSupport.PARTIAL_COMPATIBILITY,
    ) = InstalledAppInfo(
        packageName = pkg,
        label = "App",
        isSystemApp = false,
        isLaunchable = support != AppGlassSupport.UNSUPPORTED,
        lumaSdkVersion = if (support == AppGlassSupport.NATIVE_INTEGRATION) "1.0" else null,
        support = support,
        reason = "r",
    )

    private val on = AppGlassSettings(floatingControlsEnabled = true)

    @Test
    fun `unsupported apps stay unsupported whatever the settings say`() {
        val mode = AppGlassRegistry.mode(app(support = AppGlassSupport.UNSUPPORTED), on, overlayPermissionGranted = true)
        assertEquals(AppGlassMode.UNSUPPORTED, mode)
        assertFalse(AppGlassRegistry.entry(app(support = AppGlassSupport.UNSUPPORTED), on, true).canExclude)
    }

    @Test
    fun `native apps render their own glass and cannot be excluded from outside`() {
        val native = app(support = AppGlassSupport.NATIVE_INTEGRATION)
        assertEquals(AppGlassMode.NATIVE, AppGlassRegistry.mode(native, on, true))
        assertEquals(AppGlassMode.NATIVE, AppGlassRegistry.mode(native, on.copy(excludedPackages = setOf("com.example.app")), true))
        assertFalse(AppGlassRegistry.entry(native, on, true).canExclude)
    }

    @Test
    fun `exclusion beats every floating controls state`() {
        val excluded = on.copy(excludedPackages = setOf("com.example.app"))
        assertEquals(AppGlassMode.EXCLUDED, AppGlassRegistry.mode(app(), excluded, overlayPermissionGranted = true))
        assertEquals(AppGlassMode.EXCLUDED, AppGlassRegistry.mode(app(), excluded, overlayPermissionGranted = false))
    }

    @Test
    fun `switch off then missing permission then floating - in that order`() {
        val app = app()
        assertEquals(AppGlassMode.FLOATING_CONTROLS_OFF, AppGlassRegistry.mode(app, on.copy(floatingControlsEnabled = false), false))
        assertEquals(AppGlassMode.NEEDS_OVERLAY_PERMISSION, AppGlassRegistry.mode(app, on, overlayPermissionGranted = false))
        assertEquals(AppGlassMode.FLOATING_CONTROLS, AppGlassRegistry.mode(app, on, overlayPermissionGranted = true))
    }

    @Test
    fun `defaults never promise floating controls`() {
        assertEquals(AppGlassMode.FLOATING_CONTROLS_OFF, AppGlassRegistry.mode(app(), AppGlassSettings(), overlayPermissionGranted = true))
    }

    @Test
    fun `per app preset override is attached to the right entry`() {
        val settings = on.copy(perAppPresets = mapOf("com.example.app" to GlassPreset.PROMINENT))
        val entry = AppGlassRegistry.entry(app(), settings, true)
        assertEquals(GlassPreset.PROMINENT, entry.presetOverride)
        assertNull(AppGlassRegistry.entry(app("com.other"), settings, true).presetOverride)
    }

    @Test
    fun `merge keeps scanner order and summary counts by mode`() {
        val apps = listOf(
            app("a", AppGlassSupport.NATIVE_INTEGRATION),
            app("b"),
            app("c", AppGlassSupport.UNSUPPORTED),
            app("d"),
        )
        val settings = on.copy(excludedPackages = setOf("d"))
        val entries = AppGlassRegistry.merge(apps, settings, overlayPermissionGranted = true)

        assertEquals(listOf("a", "b", "c", "d"), entries.map { it.app.packageName })
        val summary = AppGlassRegistry.summary(entries)
        assertEquals(4, summary.total)
        assertEquals(1, summary.native)
        assertEquals(1, summary.floating)
        assertEquals(1, summary.excluded)
        assertEquals(1, summary.unsupported)
        assertEquals(2, summary.floatingOrNative)
        assertTrue(AppGlassRegistry.summary(emptyList()).floatingOrNative == 0)
    }
}
