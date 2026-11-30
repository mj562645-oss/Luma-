package com.luma.core.glass

import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassProfileSpec
import com.luma.core.glass.capabilities.GlassTokens
import com.luma.core.glass.capabilities.GlassTuning

/**
 * The numeric output of material resolution — no Compose types.
 *
 * Splitting the maths from the colour work keeps the interesting part (how dials
 * become pixels) unit-testable on the JVM with no Android or Compose runtime.
 */
data class GlassMaterialParams(
    /** Alpha of the tint layer drawn over the backdrop. Higher = more opaque. */
    val tintAlpha: Float,
    /** Backdrop blur radius in physical pixels. `0` means "do not blur". */
    val blurRadiusPx: Int,
    /** Colour saturation multiplier applied to the backdrop copy. */
    val saturation: Float,
    /** Alpha of the specular highlight along the top edge. */
    val highlightAlpha: Float,
    /** Alpha of the hairline border. */
    val borderAlpha: Float,
    /** 0..1 strength of the refraction simulation. */
    val refraction: Float,
    /** 0..1 strength of the drop shadow. */
    val shadowOpacity: Float,
    /** How many backdrop layers the renderer may composite. */
    val backdropLayers: Int,
    /** True when a real blurred backdrop copy should be drawn. */
    val usesBackdrop: Boolean,
    /** True when depth must be faked with gradients (LITE / API < 31). */
    val usesSimulatedDepth: Boolean,
)

/**
 * Pure material maths.
 *
 * Every value is derived from (a) the [RenderingProfile][com.luma.core.glass.capabilities.RenderingProfile]
 * envelope, (b) what the device can do and (c) the user's dials — never from a
 * hard-coded constant, and never above the device's ceiling.
 */
object GlassMaterialMath {

    fun resolve(
        spec: GlassProfileSpec,
        capabilities: GlassCapabilities,
        tuning: GlassTuning,
    ): GlassMaterialParams {
        val t = tuning.coerced()

        // Real blur is only attempted when the platform can blur and the user asked for some.
        val canBlur = capabilities.supportsBackdropBlur && spec.maxBlurRadiusPx > 0
        val blurRadiusPx = if (canBlur) spec.blurRadiusFor(t.blur * lerp(0.45f, 1f, t.intensity)) else 0
        val usesBackdrop = canBlur && blurRadiusPx > 0

        // Transparency lowers opacity; intensity raises it. Both stay inside the legibility band.
        val opacityFromTransparency = lerp(0.92f, 0.30f, t.transparency)
        val intensityGain = lerp(0.78f, 1f, t.intensity)
        val tintAlpha = (opacityFromTransparency * intensityGain)
            .coerceIn(GlassTokens.MinTintAlpha, GlassTokens.MaxTintAlpha)

        val saturation = 1f + (spec.saturation - 1f) * t.intensity

        val highlightAlpha = if (t.edgeHighlights <= 0f) {
            0f
        } else {
            lerp(0.04f, 0.42f, t.edgeHighlights) * lerp(0.6f, 1f, t.intensity)
        }

        val borderAlpha = if (t.edgeHighlights <= 0f) {
            0f
        } else {
            lerp(0.02f, 0.26f, t.edgeHighlights)
        }

        val refraction = if (spec.supportsRefraction) t.refraction * t.intensity else 0f

        val shadowOpacity = if (capabilities.supportsShadows) lerp(0f, 0.55f, t.intensity) else 0f

        return GlassMaterialParams(
            tintAlpha = tintAlpha,
            blurRadiusPx = blurRadiusPx,
            saturation = saturation,
            highlightAlpha = highlightAlpha,
            borderAlpha = borderAlpha,
            refraction = refraction,
            shadowOpacity = shadowOpacity,
            backdropLayers = if (usesBackdrop) spec.backdropPasses else 1,
            usesBackdrop = usesBackdrop,
            usesSimulatedDepth = !usesBackdrop,
        )
    }

    private fun lerp(start: Float, stop: Float, fraction: Float): Float =
        start + (stop - start) * fraction.coerceIn(0f, 1f)
}
