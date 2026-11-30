package com.luma.core.glass

import com.luma.core.device.DeviceClass
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassProfileSpec
import com.luma.core.glass.capabilities.GlassTokens
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val EPS = 0.0001f

private fun capabilities(supportsBackdropBlur: Boolean = true) = GlassCapabilities(
    sdkInt = if (supportsBackdropBlur) 34 else 30,
    supportsBackdropBlur = supportsBackdropBlur,
    supportsCrossWindowBlur = false,
    supportsSaturationFilter = supportsBackdropBlur,
    supportsShadows = true,
    isHardwareAccelerated = true,
    isLowRamDevice = false,
    isPowerSaveMode = false,
    memoryClassMb = 512,
    densityDpi = 420,
    deviceClass = DeviceClass.HIGH,
    maxSupportedProfile = if (supportsBackdropBlur) RenderingProfile.ULTRA else RenderingProfile.LITE,
)

private fun params(preset: GlassPreset, spec: GlassProfileSpec = GlassProfileSpec.BALANCED) =
    GlassMaterialMath.resolve(spec, capabilities(), preset.apply(GlassTuning.DEFAULT))

/**
 * What the five presets actually do to the rendered material — checked at the maths
 * layer, where the numbers are pure and the claims in the settings UI can be pinned:
 * "Clear" really is clearer, "Prominent" really is the most opaque, "Frosted" really
 * blurs more, and none of them can break the legibility band or the LITE contract.
 */
class GlassPresetMaterialTest {

    @Test
    fun `regular renders exactly the unmodified dials`() {
        val regular = GlassMaterialMath.resolve(GlassProfileSpec.BALANCED, capabilities(), GlassTuning.DEFAULT)

        assertEquals(regular, params(GlassPreset.REGULAR))
    }

    @Test
    fun `clear is more transparent than every other preset`() {
        val clear = params(GlassPreset.CLEAR).tintAlpha
        GlassPreset.entries.forEach { preset ->
            assertTrue("${preset.name} not more opaque than CLEAR", params(preset).tintAlpha >= clear - EPS)
        }
    }

    @Test
    fun `prominent is more opaque than every other preset`() {
        val prominent = params(GlassPreset.PROMINENT).tintAlpha
        GlassPreset.entries.forEach { preset ->
            assertTrue("${preset.name} not less opaque than PROMINENT", params(preset).tintAlpha <= prominent + EPS)
        }
    }

    @Test
    fun `frosted blurs more than regular on a device that can blur`() {
        assertTrue(params(GlassPreset.FROSTED).blurRadiusPx > params(GlassPreset.REGULAR).blurRadiusPx)
    }

    @Test
    fun `tinted pulls more of the wallpaper colour into the surface`() {
        val seed = Color(0xFF3366FF)
        val regular = GlassMaterialResolver.resolve(
            profile = RenderingProfile.BALANCED,
            capabilities = capabilities(),
            tuning = GlassPreset.REGULAR.apply(GlassTuning.DEFAULT),
            darkTheme = false,
            dynamicTint = seed,
        )
        val tinted = GlassMaterialResolver.resolve(
            profile = RenderingProfile.BALANCED,
            capabilities = capabilities(),
            tuning = GlassPreset.TINTED.apply(GlassTuning.DEFAULT),
            darkTheme = false,
            dynamicTint = seed,
        )
        val plain = GlassMaterialResolver.resolve(
            profile = RenderingProfile.BALANCED,
            capabilities = capabilities(),
            tuning = GlassTuning.DEFAULT.copy(dynamicTint = 0f),
            darkTheme = false,
            dynamicTint = seed,
        )

        // The seed is blue-heavy, so pulling it in lowers red and raises blue. Each step
        // toward a stronger dynamic tint must move further than the last — plain (dial 0)
        // → REGULAR (0.5) → TINTED (0.8).
        assertTrue(regular.tint.red < plain.tint.red)
        assertTrue(tinted.tint.red < regular.tint.red)
        assertTrue(regular.tint.blue > plain.tint.blue)
        assertTrue(tinted.tint.blue > regular.tint.blue)
    }

    @Test
    fun `every preset stays inside the legibility band on every profile`() {
        for (spec in listOf(GlassProfileSpec.ULTRA, GlassProfileSpec.BALANCED, GlassProfileSpec.LITE)) {
            for (preset in GlassPreset.entries) {
                val alpha = params(preset, spec).tintAlpha
                assertTrue("${preset.name} on ${spec.profile}: $alpha", alpha in GlassTokens.MinTintAlpha..GlassTokens.MaxTintAlpha)
            }
        }
    }

    @Test
    fun `no preset makes a LITE surface sample the backdrop`() {
        for (preset in GlassPreset.entries) {
            val p = params(preset, GlassProfileSpec.LITE)
            assertFalse("${preset.name} on LITE used the backdrop", p.usesBackdrop)
            assertTrue(p.usesSimulatedDepth)
            assertEquals(0, p.blurRadiusPx)
        }
    }

    @Test
    fun `no preset can switch backdrop sampling on for a device that cannot blur`() {
        val noBlur = capabilities(supportsBackdropBlur = false)
        for (preset in GlassPreset.entries) {
            val p = GlassMaterialMath.resolve(GlassProfileSpec.BALANCED, noBlur, preset.apply(GlassTuning.DEFAULT))
            assertFalse("${preset.name} forced backdrop on an incapable device", p.usesBackdrop)
        }
    }

    @Test
    fun `presets keep the profile's backdrop pass budget`() {
        assertEquals(GlassProfileSpec.BALANCED.backdropPasses, params(GlassPreset.FROSTED).backdropLayers)
        val ultraProminent = params(GlassPreset.PROMINENT, GlassProfileSpec.ULTRA)
        assertTrue(ultraProminent.backdropLayers <= GlassProfileSpec.ULTRA.backdropPasses)
    }
}
