package com.luma.core.glass

import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassProfileSpec
import com.luma.core.glass.capabilities.GlassTokens
import com.luma.core.glass.capabilities.GlassTuning

/**
 * The numeric output of material resolution — no Compose types.
 *
 * Splitting the maths from the colour work keeps the interesting part (how dials become
 * pixels) unit-testable on the JVM with no Android or Compose runtime.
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
) {
    companion object {

        /**
         * The single place that derives the *discrete* rendering decisions from the
         * continuous values.
         *
         * Both `GlassMaterialMath.resolve` and the material animator go through here, so
         * "when do we sample the backdrop, and how many passes do we get?" is defined once.
         * In particular a material animating towards zero blur flips out of backdrop
         * sampling exactly when the radius reaches zero — never before, never after.
         *
         * @param maxBackdropLayers the profile's backdrop pass budget
         */
        fun derive(
            tintAlpha: Float,
            blurRadiusPx: Int,
            saturation: Float,
            highlightAlpha: Float,
            borderAlpha: Float,
            refraction: Float,
            shadowOpacity: Float,
            maxBackdropLayers: Int,
        ): GlassMaterialParams {
            val radius = blurRadiusPx.coerceAtLeast(0)
            val usesBackdrop = radius > 0
            // The second (refraction) pass only makes sense when there is something to
            // magnify and the user asked for some refraction.
            val layers = if (usesBackdrop && refraction > 0f) {
                maxBackdropLayers.coerceIn(1, MAX_BACKDROP_LAYERS)
            } else {
                1
            }
            return GlassMaterialParams(
                tintAlpha = tintAlpha.coerceIn(0f, 1f),
                blurRadiusPx = radius,
                saturation = saturation,
                highlightAlpha = highlightAlpha.coerceIn(0f, 1f),
                borderAlpha = borderAlpha.coerceIn(0f, 1f),
                refraction = refraction.coerceIn(0f, 1f),
                shadowOpacity = shadowOpacity.coerceIn(0f, 1f),
                backdropLayers = layers,
                usesBackdrop = usesBackdrop,
                usesSimulatedDepth = !usesBackdrop,
            )
        }

        /** Hard cap on backdrop passes; ULTRA is the only profile that uses two. */
        const val MAX_BACKDROP_LAYERS = 2
    }
}

/**
 * Pure material maths.
 *
 * Every value is derived from (a) the [GlassProfileSpec] envelope, (b) what the device can
 * do and (c) the user's dials — never from a hard-coded constant, and never above the
 * device's ceiling.
 */
object GlassMaterialMath {

    fun resolve(
        spec: GlassProfileSpec,
        capabilities: GlassCapabilities,
        tuning: GlassTuning,
    ): GlassMaterialParams {
        val t = tuning.coerced()

        // Real blur is only attempted when the platform can blur and the user asked for some.
        // The effective request combines the blur dial with intensity; it maps onto the
        // profile's [min, max] radius range, except that exactly zero means zero — a user
        // who parks the blur dial at 0 (or an overlay that has no backdrop to sample)
        // must get no backdrop pass at all, not the profile's minimum radius.
        val canBlur = capabilities.supportsBackdropBlur && spec.maxBlurRadiusPx > 0
        val blurRequest = t.blur * lerp(0.45f, 1f, t.intensity)
        val blurRadiusPx = if (canBlur && blurRequest > 0f) spec.blurRadiusFor(blurRequest) else 0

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

        return GlassMaterialParams.derive(
            tintAlpha = tintAlpha,
            blurRadiusPx = blurRadiusPx,
            saturation = saturation,
            highlightAlpha = highlightAlpha,
            borderAlpha = borderAlpha,
            refraction = refraction,
            shadowOpacity = shadowOpacity,
            maxBackdropLayers = spec.backdropPasses,
        )
    }

    private fun lerp(start: Float, stop: Float, fraction: Float): Float =
        start + (stop - start) * fraction.coerceIn(0f, 1f)
}
