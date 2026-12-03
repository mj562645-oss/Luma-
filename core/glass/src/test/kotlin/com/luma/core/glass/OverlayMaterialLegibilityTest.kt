package com.luma.core.glass

import com.luma.core.device.DeviceClass
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassProfileSpec
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.GlassTokens
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.glass.layer.OverlayConfig
import com.luma.core.glass.layer.OverlayMaterialPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val EPS = 0.0001f

private val capable = GlassCapabilities(
    sdkInt = 34,
    supportsBackdropBlur = true,
    supportsCrossWindowBlur = false,
    supportsSaturationFilter = true,
    supportsShadows = true,
    isHardwareAccelerated = true,
    isLowRamDevice = false,
    isPowerSaveMode = false,
    memoryClassMb = 512,
    densityDpi = 420,
    deviceClass = DeviceClass.HIGH,
    maxSupportedProfile = RenderingProfile.ULTRA,
)

/**
 * The Glass Layer promises floating controls that are (a) never blurred — an overlay
 * cannot sample another app's window — and (b) legible over content Luma cannot see.
 * This checks those promises at the material maths, with the user's dials at their most
 * hostile settings, on every profile and every preset.
 */
class OverlayMaterialLegibilityTest {

    @Test
    fun `overlay material never samples a backdrop even on an ultra device with blur dialled up`() {
        val config = OverlayConfig(enabled = true, overlayPermissionGranted = true, tuning = GlassTuning.DEFAULT.copy(blur = 1f, intensity = 1f))
        for (spec in listOf(GlassProfileSpec.ULTRA, GlassProfileSpec.BALANCED, GlassProfileSpec.LITE)) {
            val params = GlassMaterialMath.resolve(spec, capable, OverlayMaterialPolicy.tuningFor(config, "com.any"))
            assertFalse("${spec.profile} used the backdrop", params.usesBackdrop)
            assertEquals(0, params.blurRadiusPx)
            assertTrue(params.usesSimulatedDepth)
            assertEquals(1, params.backdropLayers)
        }
    }

    @Test
    fun `overlay tint stays legible for every preset and profile at the most hostile dials`() {
        val hostile = GlassTuning(intensity = 0f, blur = 1f, transparency = GlassTokens.MaxTransparency, refraction = 0f, edgeHighlights = 0f, dynamicTint = 0f)
        for (preset in GlassPreset.entries) {
            val config = OverlayConfig(enabled = true, overlayPermissionGranted = true, tuning = hostile, preset = preset)
            for (spec in listOf(GlassProfileSpec.ULTRA, GlassProfileSpec.BALANCED, GlassProfileSpec.LITE)) {
                val alpha = GlassMaterialMath.resolve(spec, capable, OverlayMaterialPolicy.tuningFor(config, null)).tintAlpha
                assertTrue("$preset on ${spec.profile}: tintAlpha $alpha below the overlay legibility floor", alpha >= OVERLAY_MIN_TINT_ALPHA - EPS)
                assertTrue(alpha <= GlassTokens.MaxTintAlpha + EPS)
            }
        }
    }

    @Test
    fun `prominent over an app is more opaque than clear everywhere else`() {
        val config = OverlayConfig(
            enabled = true,
            overlayPermissionGranted = true,
            preset = GlassPreset.CLEAR,
            perAppPresets = mapOf("com.example.reader" to GlassPreset.PROMINENT),
        )
        val spec = GlassProfileSpec.BALANCED
        val overReader = GlassMaterialMath.resolve(spec, capable, OverlayMaterialPolicy.tuningFor(config, "com.example.reader")).tintAlpha
        val elsewhere = GlassMaterialMath.resolve(spec, capable, OverlayMaterialPolicy.tuningFor(config, "com.other")).tintAlpha
        assertTrue(overReader > elsewhere)
    }

    private companion object {
        /** 0.30 transparency × 0.78 intensity gain = 0.734 opacity; well clear of the global 0.22 floor. */
        const val OVERLAY_MIN_TINT_ALPHA = 0.55f
    }
}
