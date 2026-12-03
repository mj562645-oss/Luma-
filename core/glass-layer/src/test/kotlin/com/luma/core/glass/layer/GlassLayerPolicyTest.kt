package com.luma.core.glass.layer

import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassTuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Glass Layer's rules are promises the settings screen makes in words ("hidden over
 * an app you excluded", "waiting for the permission"). These tests pin the precedence
 * order so the words stay true.
 */
class OverlayVisibilityPolicyTest {

    private val on = OverlayConfig(
        enabled = true,
        overlayPermissionGranted = true,
        usageAccessGranted = true,
        excludedPackages = setOf("com.example.blocked"),
        hiddenPackages = setOf("com.example.launcher", "com.example.keyboard"),
    )

    @Test
    fun `switched off means never`() {
        val decision = OverlayVisibilityPolicy.decide(on.copy(enabled = false), lumaInForeground = false, foregroundPackage = null)
        assertEquals(OverlayDecision.Hide(OverlayHideReason.DISABLED), decision)
    }

    @Test
    fun `missing overlay permission means never regardless of everything else`() {
        for (fg in listOf(null, "com.example.blocked", "com.other")) {
            val decision = OverlayVisibilityPolicy.decide(on.copy(overlayPermissionGranted = false), false, fg)
            assertEquals(OverlayDecision.Hide(OverlayHideReason.NO_OVERLAY_PERMISSION), decision)
        }
    }

    @Test
    fun `hidden while luma itself is in front`() {
        val decision = OverlayVisibilityPolicy.decide(on, lumaInForeground = true, foregroundPackage = "com.luma.os")
        assertEquals(OverlayDecision.Hide(OverlayHideReason.LUMA_IN_FOREGROUND), decision)
    }

    @Test
    fun `hidden over an excluded app`() {
        val decision = OverlayVisibilityPolicy.decide(on, false, "com.example.blocked")
        assertEquals(OverlayDecision.Hide(OverlayHideReason.APP_EXCLUDED), decision)
    }

    @Test
    fun `shown over any other app`() {
        val decision = OverlayVisibilityPolicy.decide(on, false, "com.example.browser")
        assertEquals(OverlayDecision.Show(overPackage = "com.example.browser"), decision)
    }

    @Test
    fun `hidden over launchers and keyboards whoever enabled the controls`() {
        for (pkg in listOf("com.example.launcher", "com.example.keyboard")) {
            assertEquals(
                OverlayDecision.Hide(OverlayHideReason.UNSUPPORTED_APP),
                OverlayVisibilityPolicy.decide(on, false, pkg),
            )
        }
    }

    @Test
    fun `unknown foreground is shown - unknown is not the same as excluded`() {
        val decision = OverlayVisibilityPolicy.decide(on, false, null)
        assertEquals(OverlayDecision.Show(overPackage = null), decision)
    }

    @Test
    fun `permission beats luma foreground beats exclusion in precedence`() {
        assertEquals(
            OverlayHideReason.NO_OVERLAY_PERMISSION,
            (OverlayVisibilityPolicy.decide(on.copy(overlayPermissionGranted = false), true, "com.example.blocked") as OverlayDecision.Hide).reason,
        )
        assertEquals(
            OverlayHideReason.LUMA_IN_FOREGROUND,
            (OverlayVisibilityPolicy.decide(on, true, "com.example.blocked") as OverlayDecision.Hide).reason,
        )
    }

    @Test
    fun `explanations never claim the controls are shown when they are hidden`() {
        val hidden = listOf(
            OverlayVisibilityPolicy.decide(on.copy(enabled = false), false, null),
            OverlayVisibilityPolicy.decide(on.copy(overlayPermissionGranted = false), false, null),
            OverlayVisibilityPolicy.decide(on, true, null),
            OverlayVisibilityPolicy.decide(on, false, "com.example.blocked"),
            OverlayVisibilityPolicy.decide(on, false, "com.example.launcher"),
        )
        hidden.forEach { decision ->
            val text = OverlayVisibilityPolicy.explain(decision, on)
            assertTrue("$decision → $text", !text.startsWith("Shown"))
        }
        assertEquals(
            "Shown — currently over com.example.browser.",
            OverlayVisibilityPolicy.explain(OverlayVisibilityPolicy.decide(on, false, "com.example.browser"), on),
        )
    }

    @Test
    fun `without usage access the explanation offers it instead of implying exclusion works`() {
        val noUsage = on.copy(usageAccessGranted = false)
        val text = OverlayVisibilityPolicy.explain(OverlayVisibilityPolicy.decide(noUsage, false, null), noUsage)
        assertTrue(text, text.contains("Usage access"))
    }
}

class OverlayMaterialPolicyTest {

    private val config = OverlayConfig(
        enabled = true,
        overlayPermissionGranted = true,
        tuning = GlassTuning.DEFAULT.copy(blur = 1f, transparency = 0.8f),
        preset = GlassPreset.CLEAR,
        perAppPresets = mapOf("com.example.reader" to GlassPreset.PROMINENT),
    )

    @Test
    fun `floating controls never blur - there is nothing they are allowed to sample`() {
        for (fg in listOf(null, "com.example.reader", "com.other")) {
            assertEquals(0f, OverlayMaterialPolicy.tuningFor(config, fg).blur, 0f)
        }
    }

    @Test
    fun `transparency is capped so the tint stays legible over unseen content`() {
        for (preset in GlassPreset.entries) {
            for (fg in listOf(null, "x")) {
                val tuning = OverlayMaterialPolicy.tuningFor(config.copy(preset = preset), fg)
                assertTrue("${preset.name}: ${tuning.transparency}", tuning.transparency <= OverlayMaterialPolicy.MaxTransparency)
            }
        }
    }

    @Test
    fun `per app preset wins over the global preset`() {
        assertEquals(GlassPreset.PROMINENT, OverlayMaterialPolicy.presetFor(config, "com.example.reader"))
        assertEquals(GlassPreset.CLEAR, OverlayMaterialPolicy.presetFor(config, "com.other"))
        assertEquals(GlassPreset.CLEAR, OverlayMaterialPolicy.presetFor(config, null))
    }

    @Test
    fun `user dials other than blur and transparency are respected`() {
        val tuning = OverlayMaterialPolicy.tuningFor(config.copy(preset = GlassPreset.REGULAR), null)
        assertEquals(GlassTuning.DEFAULT.intensity, tuning.intensity, 0.0001f)
        assertEquals(GlassTuning.DEFAULT.refraction, tuning.refraction, 0.0001f)
        assertEquals(GlassTuning.DEFAULT.edgeHighlights, tuning.edgeHighlights, 0.0001f)
    }

    @Test
    fun `result is always a legal tuning`() {
        // Constructing GlassTuning would throw otherwise; exercise every preset × extreme dials.
        val extremes = listOf(
            GlassTuning.DEFAULT.copy(transparency = 0.8f, intensity = 1f),
            GlassTuning.DEFAULT.copy(transparency = 0f, intensity = 0f),
        )
        for (tuning in extremes) {
            for (preset in GlassPreset.entries) {
                val result = OverlayMaterialPolicy.tuningFor(config.copy(tuning = tuning, preset = preset), "x")
                assertTrue(result.transparency in 0f..OverlayMaterialPolicy.MaxTransparency)
                assertEquals(0f, result.blur, 0f)
            }
        }
    }
}

class OverlayPollingPolicyTest {

    private val shown: OverlayDecision = OverlayDecision.Show(overPackage = "x")
    private val hidden: OverlayDecision = OverlayDecision.Hide(OverlayHideReason.DISABLED)

    @Test
    fun `no periodic work unless the controls are shown and the foreground app matters`() {
        assertEquals(0L, OverlayPollingPolicy.intervalMs(hidden, needsForeground = true, usageAccessGranted = true, powerSave = false))
        assertEquals(0L, OverlayPollingPolicy.intervalMs(shown, needsForeground = false, usageAccessGranted = true, powerSave = false))
        assertEquals(0L, OverlayPollingPolicy.intervalMs(shown, needsForeground = true, usageAccessGranted = false, powerSave = false))
    }

    @Test
    fun `polls slowly and slower under battery saver when it is needed`() {
        assertEquals(OverlayPollingPolicy.DEFAULT_INTERVAL_MS, OverlayPollingPolicy.intervalMs(shown, true, true, powerSave = false))
        assertEquals(OverlayPollingPolicy.POWER_SAVE_INTERVAL_MS, OverlayPollingPolicy.intervalMs(shown, true, true, powerSave = true))
        assertTrue(OverlayPollingPolicy.DEFAULT_INTERVAL_MS >= 1_000L)
    }
}

class ForegroundEventReducerTest {

    private val now = 1_000_000L

    @Test
    fun `newest foreground event inside the window wins`() {
        val events = listOf(
            ForegroundEvent("com.a", now - 5_000, isForeground = true),
            ForegroundEvent("com.a", now - 4_000, isForeground = false),
            ForegroundEvent("com.b", now - 3_000, isForeground = true),
        )
        assertEquals("com.b", ForegroundEventReducer.latestForegroundPackage(events, now))
    }

    @Test
    fun `events older than the window are ignored`() {
        val events = listOf(ForegroundEvent("com.a", now - 60_000, isForeground = true))
        assertNull(ForegroundEventReducer.latestForegroundPackage(events, now))
    }

    @Test
    fun `future events are ignored`() {
        val events = listOf(ForegroundEvent("com.a", now + 1_000, isForeground = true))
        assertNull(ForegroundEventReducer.latestForegroundPackage(events, now))
    }

    @Test
    fun `background events alone tell you nothing`() {
        val events = listOf(ForegroundEvent("com.a", now - 100, isForeground = false))
        assertNull(ForegroundEventReducer.latestForegroundPackage(events, now))
    }

    @Test
    fun `empty input is unknown`() {
        assertNull(ForegroundEventReducer.latestForegroundPackage(emptyList(), now))
    }
}

class GlassLayerContractTest {

    @Test
    fun `sdk metadata means native integration`() {
        val (tier, reason) = GlassLayerContract.classify(sdkVersion = "1.0", isLaunchable = false)
        assertEquals(AppGlassSupport.NATIVE_INTEGRATION, tier)
        assertTrue(reason.contains("1.0"))
    }

    @Test
    fun `launchable without the sdk is partial compatibility`() {
        assertEquals(AppGlassSupport.PARTIAL_COMPATIBILITY, GlassLayerContract.classify(null, true).first)
    }

    @Test
    fun `nothing to attach to is unsupported`() {
        assertEquals(AppGlassSupport.UNSUPPORTED, GlassLayerContract.classify(null, false).first)
    }

    @Test
    fun `the metadata key is a luma namespaced name`() {
        assertTrue(GlassLayerContract.SDK_VERSION_METADATA.startsWith("com.luma."))
    }
}
