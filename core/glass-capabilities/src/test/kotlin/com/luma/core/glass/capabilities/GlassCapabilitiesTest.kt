package com.luma.core.glass.capabilities

import com.luma.core.device.DeviceCapabilities
import com.luma.core.device.DeviceClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val EPS = 0.0001f

/** Local device fixture — mirrors the one in :core:device tests (test sources are not shared). */
private fun device(
    sdkInt: Int = 34,
    isLowRamDevice: Boolean = false,
    memoryClassMb: Int = 512,
    abis: List<String> = listOf("arm64-v8a", "armeabi-v7a"),
    isHardwareAccelerated: Boolean = true,
    crossWindowBlurEnabled: Boolean = false,
    isPowerSaveMode: Boolean = false,
    smallestScreenWidthDp: Int = 360,
) = DeviceCapabilities(
    sdkInt = sdkInt,
    release = "test",
    manufacturer = "test",
    model = "test-device",
    supportedAbis = abis,
    isLowRamDevice = isLowRamDevice,
    isLargeHeap = false,
    memoryClassMb = memoryClassMb,
    largeMemoryClassMb = memoryClassMb * 2,
    totalRamMb = memoryClassMb * 8L,
    isSystemLowMemory = isLowRamDevice,
    densityDpi = 420,
    screenWidthPx = 1080,
    screenHeightPx = 2400,
    smallestScreenWidthDp = smallestScreenWidthDp,
    isHardwareAccelerated = isHardwareAccelerated,
    glEsVersion = 0x00030002,
    gpuRenderer = "Adreno (TM) 740",
    gpuVendor = "Qualcomm",
    isIgnoringBatteryOptimizations = true,
    isPowerSaveMode = isPowerSaveMode,
    isTouchDevice = true,
    crossWindowBlurEnabled = crossWindowBlurEnabled,
)

class GlassTuningTest {

    @Test
    fun `constructor represents a corrupt stored value so coerced can repair it`() {
        // The value object is also the shape untrusted input arrives in: throwing here would
        // turn one bad dial into a crash on the settings read. The gate is coerced().
        val corrupt = GlassTuning(intensity = 1.4f, blur = -0.1f)
        val repaired = corrupt.coerced()
        assertEquals(1f, repaired.intensity, EPS)
        assertEquals(0f, repaired.blur, EPS)
        assertEquals(GlassTokens.DefaultTransparency, repaired.transparency, EPS)
    }

    @Test
    fun `NaN and infinite dials never reach the renderer`() {
        val coerced = GlassTuning(
            intensity = Float.NaN,
            blur = Float.POSITIVE_INFINITY,
            transparency = Float.NEGATIVE_INFINITY,
            refraction = Float.NaN,
            edgeHighlights = Float.NaN,
            dynamicTint = Float.NaN,
        ).coerced()

        assertEquals(GlassTokens.DefaultIntensity, coerced.intensity, EPS)
        assertEquals(GlassTokens.MaxBlur, coerced.blur, EPS)
        assertEquals(GlassTokens.MinTransparency, coerced.transparency, EPS)
        assertEquals(GlassTokens.DefaultRefraction, coerced.refraction, EPS)
        assertEquals(GlassTokens.DefaultEdgeHighlight, coerced.edgeHighlights, EPS)
        assertEquals(GlassTokens.DefaultDynamicTint, coerced.dynamicTint, EPS)
        assertFalse(coerced.intensity.isNaN())
    }

    @Test
    fun `coerced clamps untrusted stored values`() {
        val coerced = GlassTuning(
            intensity = 4f,
            blur = -2f,
            transparency = 9f,
            refraction = -1f,
            edgeHighlights = 12f,
            dynamicTint = -3f,
        ).coerced()

        assertEquals(1f, coerced.intensity, EPS)
        assertEquals(0f, coerced.blur, EPS)
        assertEquals(GlassTokens.MaxTransparency, coerced.transparency, EPS)
        assertEquals(0f, coerced.refraction, EPS)
        assertEquals(1f, coerced.edgeHighlights, EPS)
        assertEquals(0f, coerced.dynamicTint, EPS)
    }

    @Test
    fun `defaults are inside every legal range`() {
        val defaults = GlassTuning.DEFAULT

        assertTrue(defaults.intensity in GlassTokens.MinIntensity..GlassTokens.MaxIntensity)
        assertTrue(defaults.blur in GlassTokens.MinBlur..GlassTokens.MaxBlur)
        assertTrue(defaults.transparency in GlassTokens.MinTransparency..GlassTokens.MaxTransparency)
    }

    @Test
    fun `disabled tuning reports itself as effectively disabled`() {
        assertTrue(GlassTuning.DISABLED.isEffectivelyDisabled)
        assertFalse(GlassTuning.DEFAULT.isEffectivelyDisabled)
    }
}

class GlassProfileSpecTest {

    @Test
    fun `blur radius grows monotonically with intensity for blurring profiles`() {
        val spec = GlassProfileSpec.BALANCED

        var previous = -1
        (0..10).forEach { step ->
            val radius = spec.blurRadiusFor(step / 10f)
            assertTrue("radius must not decrease at step $step", radius >= previous)
            previous = radius
        }

        assertEquals(spec.minBlurRadiusPx, spec.blurRadiusFor(0f))
        assertEquals(spec.maxBlurRadiusPx, spec.blurRadiusFor(1f))
    }

    @Test
    fun `lite profile never blurs`() {
        val lite = GlassProfileSpec.LITE

        assertEquals(0, lite.maxBlurRadiusPx)
        assertEquals(0, lite.blurRadiusFor(1f))
        assertTrue(lite.simulatedDepth)
        assertFalse(lite.supportsRefraction)
    }

    @Test
    fun `blurRadiusFor clamps out of range intensity`() {
        val spec = GlassProfileSpec.ULTRA

        assertEquals(spec.minBlurRadiusPx, spec.blurRadiusFor(-1f))
        assertEquals(spec.maxBlurRadiusPx, spec.blurRadiusFor(2f))
    }

    @Test
    fun `ultra is strictly more expensive than balanced which is more than lite`() {
        assertTrue(GlassProfileSpec.ULTRA.maxBlurRadiusPx > GlassProfileSpec.BALANCED.maxBlurRadiusPx)
        assertTrue(GlassProfileSpec.BALANCED.maxBlurRadiusPx > GlassProfileSpec.LITE.maxBlurRadiusPx)
        assertTrue(GlassProfileSpec.ULTRA.backdropPasses >= GlassProfileSpec.BALANCED.backdropPasses)
        assertTrue(GlassProfileSpec.ULTRA.maxLiveSurfaces < GlassProfileSpec.LITE.maxLiveSurfaces)
    }

    @Test
    fun `forProfile returns the matching spec`() {
        RenderingProfile.entries.forEach { profile ->
            assertEquals(profile, GlassProfileSpec.forProfile(profile).profile)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid spec envelope is rejected`() {
        GlassProfileSpec(
            profile = RenderingProfile.LITE,
            minBlurRadiusPx = 20,
            maxBlurRadiusPx = 5,
            saturation = 1f,
            backdropPasses = 1,
            simulatedDepth = false,
            supportsRefraction = false,
            dithersBackdrop = false,
            maxLiveSurfaces = 1,
        )
    }
}

class RenderingProfileTest {

    @Test
    fun `fromNameOrNull is case insensitive and rejects junk`() {
        assertEquals(RenderingProfile.ULTRA, RenderingProfile.fromNameOrNull("ultra"))
        assertEquals(RenderingProfile.BALANCED, RenderingProfile.fromNameOrNull("Balanced"))
        assertNull(RenderingProfile.fromNameOrNull("TURBO"))
        assertNull(RenderingProfile.fromNameOrNull(null))
        assertNull(RenderingProfile.fromNameOrNull(""))
    }

    @Test
    fun `cheaper walks down the ladder and stops at lite`() {
        assertEquals(RenderingProfile.BALANCED, RenderingProfile.ULTRA.cheaper())
        assertEquals(RenderingProfile.LITE, RenderingProfile.BALANCED.cheaper())
        assertNull(RenderingProfile.LITE.cheaper())
    }
}

class GlassCapabilityResolverTest {

    @Test
    fun `android 11 and below cannot blur`() {
        val capabilities = GlassCapabilityResolver.resolve(device(sdkInt = 30))

        assertFalse(capabilities.supportsBackdropBlur)
        assertFalse(capabilities.supportsSaturationFilter)
        assertEquals(RenderingProfile.LITE, capabilities.maxSupportedProfile)
    }

    @Test
    fun `android 12 with hardware acceleration can blur its own layers`() {
        val capabilities = GlassCapabilityResolver.resolve(device(sdkInt = 31))

        assertTrue(capabilities.supportsBackdropBlur)
        assertTrue(capabilities.supportsSaturationFilter)
        assertFalse(capabilities.supportsCrossWindowBlur)
    }

    @Test
    fun `no hardware acceleration means no blur even on android 14`() {
        val capabilities = GlassCapabilityResolver.resolve(device(sdkInt = 34, isHardwareAccelerated = false))

        assertFalse(capabilities.supportsBackdropBlur)
        assertEquals(RenderingProfile.LITE, capabilities.maxSupportedProfile)
    }

    @Test
    fun `low ram device is capped at lite`() {
        val capabilities = GlassCapabilityResolver.resolve(device(sdkInt = 34, isLowRamDevice = true))

        assertEquals(RenderingProfile.LITE, capabilities.maxSupportedProfile)
        assertTrue(capabilities.isLowRamDevice)
    }

    @Test
    fun `power saver caps the recommended profile at lite`() {
        val capabilities = GlassCapabilityResolver.resolve(device(sdkInt = 34, isPowerSaveMode = true))

        assertEquals(RenderingProfile.LITE, RenderingProfileRecommender.recommend(capabilities))
    }

    @Test
    fun `high end device with cross window blur reaches ultra`() {
        val capabilities = GlassCapabilityResolver.resolve(
            device(sdkInt = 34, memoryClassMb = 512, crossWindowBlurEnabled = true),
        )

        assertEquals(DeviceClass.HIGH, capabilities.deviceClass)
        assertEquals(RenderingProfile.ULTRA, capabilities.maxSupportedProfile)
        assertTrue(capabilities.supportsCrossWindowBlur)
    }

    @Test
    fun `supports and clamp agree for every profile`() {
        val capabilities = GlassCapabilityResolver.resolve(device(sdkInt = 30))

        RenderingProfile.entries.forEach { profile ->
            assertTrue(capabilities.supports(capabilities.clamp(profile)))
        }
        assertEquals(RenderingProfile.LITE, capabilities.clamp(RenderingProfile.ULTRA))
    }

    @Test
    fun `minimal capabilities support lite only`() {
        assertTrue(GlassCapabilities.MINIMAL.supports(RenderingProfile.LITE))
        assertFalse(GlassCapabilities.MINIMAL.supports(RenderingProfile.BALANCED))
        assertFalse(GlassCapabilities.MINIMAL.supports(RenderingProfile.ULTRA))
    }
}

class RenderingProfileRecommenderTest {

    @Test
    fun `recommends the highest honest profile`() {
        val flagship = GlassCapabilityResolver.resolve(
            device(sdkInt = 35, memoryClassMb = 512, crossWindowBlurEnabled = true),
        )
        val midRange = GlassCapabilityResolver.resolve(device(sdkInt = 33, memoryClassMb = 256))
        val legacy = GlassCapabilityResolver.resolve(device(sdkInt = 29))

        assertEquals(RenderingProfile.ULTRA, RenderingProfileRecommender.recommend(flagship))
        assertEquals(RenderingProfile.BALANCED, RenderingProfileRecommender.recommend(midRange))
        assertEquals(RenderingProfile.LITE, RenderingProfileRecommender.recommend(legacy))
    }

    @Test
    fun `minimal capabilities never recommend blur`() {
        assertEquals(RenderingProfile.LITE, RenderingProfileRecommender.recommend(GlassCapabilities.MINIMAL))
    }

    @Test
    fun `explain never returns an empty reason`() {
        val capabilities = GlassCapabilityResolver.resolve(device(sdkInt = 31))

        RenderingProfile.entries.forEach { profile ->
            assertTrue(RenderingProfileRecommender.explain(capabilities, profile).isNotBlank())
        }
    }
}
