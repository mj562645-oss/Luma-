package com.luma.core.glass

import com.luma.core.device.DeviceClass
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassProfileSpec
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.GlassTokens
import com.luma.core.glass.capabilities.RenderingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val EPS = 0.0001f

private fun capabilities(
    supportsBackdropBlur: Boolean = true,
    supportsShadows: Boolean = true,
    isLowRamDevice: Boolean = false,
) = GlassCapabilities(
    sdkInt = if (supportsBackdropBlur) 34 else 30,
    supportsBackdropBlur = supportsBackdropBlur,
    supportsCrossWindowBlur = false,
    supportsSaturationFilter = supportsBackdropBlur,
    supportsShadows = supportsShadows,
    isHardwareAccelerated = true,
    isLowRamDevice = isLowRamDevice,
    isPowerSaveMode = false,
    memoryClassMb = 512,
    densityDpi = 420,
    deviceClass = DeviceClass.HIGH,
    maxSupportedProfile = if (supportsBackdropBlur) RenderingProfile.BALANCED else RenderingProfile.LITE,
)

/**
 * The numeric core of the Glass Engine: how the six user dials and a device's real
 * capabilities become concrete rendering parameters.
 *
 * These tests are the guard rail for the product's most important promise — the numbers
 * handed to a renderer are never above what the device can honour.
 */
class GlassMaterialMathTest {

    @Test
    fun `balanced profile produces a real blur radius`() {
        val params = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.BALANCED,
            capabilities = capabilities(),
            tuning = GlassTuning.DEFAULT,
        )

        assertTrue(params.usesBackdrop)
        assertTrue(params.blurRadiusPx > 0)
        assertEquals(GlassProfileSpec.BALANCED.backdropPasses, params.backdropLayers)
        assertFalse(params.usesSimulatedDepth)
    }

    @Test
    fun `device without backdrop blur falls back to simulated depth`() {
        val params = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.BALANCED,
            capabilities = capabilities(supportsBackdropBlur = false),
            tuning = GlassTuning.DEFAULT,
        )

        assertFalse(params.usesBackdrop)
        assertEquals(0, params.blurRadiusPx)
        assertTrue(params.usesSimulatedDepth)
    }

    @Test
    fun `lite profile never uses the backdrop even on a capable device`() {
        val params = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.LITE,
            capabilities = capabilities(),
            tuning = GlassTuning.DEFAULT,
        )

        assertFalse(params.usesBackdrop)
        assertEquals(0, params.blurRadiusPx)
        assertTrue(params.usesSimulatedDepth)
    }

    @Test
    fun `blur dial at zero disables backdrop sampling`() {
        val params = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.BALANCED,
            capabilities = capabilities(),
            tuning = GlassTuning.DEFAULT.copy(blur = 0f),
        )

        assertFalse(params.usesBackdrop)
    }

    @Test
    fun `zero blur request maps to radius zero not the profile minimum`() {
        // BALANCED.minBlurRadiusPx is 8: a dial parked at zero must not be "rounded up"
        // into a backdrop pass the user did not ask for.
        val params = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.BALANCED,
            capabilities = capabilities(),
            tuning = GlassTuning.DEFAULT.copy(blur = 0f),
        )

        assertEquals(0, params.blurRadiusPx)
        assertEquals(1, params.backdropLayers)
    }

    @Test
    fun `non zero blur requests stay inside the profile radius range`() {
        val spec = GlassProfileSpec.ULTRA
        for (blur in listOf(0.01f, 0.25f, 0.5f, 1f)) {
            for (intensity in listOf(0f, 0.5f, 1f)) {
                val params = GlassMaterialMath.resolve(
                    spec = spec,
                    capabilities = capabilities(),
                    tuning = GlassTuning(intensity = intensity, blur = blur),
                )
                assertTrue(
                    "blur=$blur intensity=${intensity} → ${params.blurRadiusPx}",
                    params.blurRadiusPx in spec.minBlurRadiusPx..spec.maxBlurRadiusPx,
                )
            }
        }
    }

    @Test
    fun `more transparency means a more transparent tint`() {
        val opaque = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.BALANCED,
            capabilities = capabilities(),
            tuning = GlassTuning.DEFAULT.copy(transparency = GlassTokens.MinTransparency),
        )
        val clear = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.BALANCED,
            capabilities = capabilities(),
            tuning = GlassTuning.DEFAULT.copy(transparency = GlassTokens.MaxTransparency),
        )

        assertTrue(clear.tintAlpha < opaque.tintAlpha)
    }

    @Test
    fun `tint alpha always stays inside the legibility band`() {
        (0..10).forEach { transparencyStep ->
            (0..10).forEach { intensityStep ->
                val params = GlassMaterialMath.resolve(
                    spec = GlassProfileSpec.ULTRA,
                    capabilities = capabilities(),
                    tuning = GlassTuning(
                        intensity = intensityStep / 10f,
                        transparency = (transparencyStep / 10f) * GlassTokens.MaxTransparency,
                    ),
                )
                assertTrue(
                    "tintAlpha ${params.tintAlpha} left the legal band",
                    params.tintAlpha in GlassTokens.MinTintAlpha..GlassTokens.MaxTintAlpha,
                )
            }
        }
    }

    @Test
    fun `edge highlight dial at zero removes highlight and border`() {
        val params = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.BALANCED,
            capabilities = capabilities(),
            tuning = GlassTuning.DEFAULT.copy(edgeHighlights = 0f),
        )

        assertEquals(0f, params.highlightAlpha, EPS)
        assertEquals(0f, params.borderAlpha, EPS)
    }

    @Test
    fun `refraction is only offered by profiles that support it`() {
        val lite = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.LITE,
            capabilities = capabilities(),
            tuning = GlassTuning.DEFAULT.copy(refraction = 1f),
        )
        val ultra = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.ULTRA,
            capabilities = capabilities(),
            tuning = GlassTuning.DEFAULT.copy(refraction = 1f),
        )

        assertEquals(0f, lite.refraction, EPS)
        assertTrue(ultra.refraction > 0f)
    }

    @Test
    fun `shadows are disabled when the device cannot render them`() {
        val params = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.BALANCED,
            capabilities = capabilities(supportsShadows = false),
            tuning = GlassTuning.DEFAULT,
        )

        assertEquals(0f, params.shadowOpacity, EPS)
    }

    @Test
    fun `higher intensity yields a larger blur radius for the same dial`() {
        val spec = GlassProfileSpec.BALANCED
        val low = GlassMaterialMath.resolve(spec, capabilities(), GlassTuning(intensity = 0.2f))
        val high = GlassMaterialMath.resolve(spec, capabilities(), GlassTuning(intensity = 1f))

        assertTrue(high.blurRadiusPx >= low.blurRadiusPx)
    }

    @Test
    fun `saturation is neutral at zero intensity`() {
        val params = GlassMaterialMath.resolve(
            spec = GlassProfileSpec.ULTRA,
            capabilities = capabilities(),
            tuning = GlassTuning(intensity = 0f, blur = 1f),
        )

        assertEquals(1f, params.saturation, EPS)
    }

    // ---- GlassMaterialParams.derive: the discrete decisions, shared by resolve() and the animator ----

    @Test
    fun `derive hands over to simulated depth exactly when the radius reaches zero`() {
        val almost = GlassMaterialParams.derive(0.5f, 1, 1f, 0.1f, 0.1f, 0.5f, 0.2f, maxBackdropLayers = 2)
        val zero = GlassMaterialParams.derive(0.5f, 0, 1f, 0.1f, 0.1f, 0.5f, 0.2f, maxBackdropLayers = 2)

        assertTrue(almost.usesBackdrop)
        assertFalse(almost.usesSimulatedDepth)
        assertFalse(zero.usesBackdrop)
        assertTrue(zero.usesSimulatedDepth)
    }

    @Test
    fun `derive never draws a second backdrop layer without refraction to justify it`() {
        val noRefraction = GlassMaterialParams.derive(0.5f, 20, 1f, 0.1f, 0.1f, 0f, 0.2f, maxBackdropLayers = 2)
        val withRefraction = GlassMaterialParams.derive(0.5f, 20, 1f, 0.1f, 0.1f, 0.4f, 0.2f, maxBackdropLayers = 2)

        assertEquals(1, noRefraction.backdropLayers)
        assertEquals(2, withRefraction.backdropLayers)
    }

    @Test
    fun `derive caps backdrop layers at the hard maximum and never below one`() {
        assertEquals(2, GlassMaterialParams.derive(0.5f, 20, 1f, 0.1f, 0.1f, 0.4f, 0.2f, maxBackdropLayers = 7).backdropLayers)
        assertEquals(1, GlassMaterialParams.derive(0.5f, 20, 1f, 0.1f, 0.1f, 0.4f, 0.2f, maxBackdropLayers = 1).backdropLayers)
        assertEquals(1, GlassMaterialParams.derive(0.5f, 20, 1f, 0.1f, 0.1f, 0.4f, 0.2f, maxBackdropLayers = 0).backdropLayers)
    }

    @Test
    fun `derive clamps every alpha and a negative radius`() {
        val params = GlassMaterialParams.derive(1.7f, -5, 1f, -0.2f, 2f, 1.5f, -1f, maxBackdropLayers = 2)

        assertEquals(1f, params.tintAlpha, EPS)
        assertEquals(0, params.blurRadiusPx)
        assertEquals(0f, params.highlightAlpha, EPS)
        assertEquals(1f, params.borderAlpha, EPS)
        assertEquals(1f, params.refraction, EPS)
        assertEquals(0f, params.shadowOpacity, EPS)
        assertTrue(params.usesSimulatedDepth)
    }

    @Test
    fun `resolve and derive agree on the discrete flags for the same numbers`() {
        val resolved = GlassMaterialMath.resolve(GlassProfileSpec.BALANCED, capabilities(), GlassTuning.DEFAULT)

        val derived = GlassMaterialParams.derive(
            tintAlpha = resolved.tintAlpha,
            blurRadiusPx = resolved.blurRadiusPx,
            saturation = resolved.saturation,
            highlightAlpha = resolved.highlightAlpha,
            borderAlpha = resolved.borderAlpha,
            refraction = resolved.refraction,
            shadowOpacity = resolved.shadowOpacity,
            maxBackdropLayers = GlassProfileSpec.BALANCED.backdropPasses,
        )

        assertEquals(resolved, derived)
    }
}
