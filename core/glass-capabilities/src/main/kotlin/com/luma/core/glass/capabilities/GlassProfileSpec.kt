package com.luma.core.glass.capabilities

/**
 * The concrete tuning envelope of a [RenderingProfile].
 *
 * These are the numbers the renderer is allowed to spend. Keeping them in a
 * Compose-free module means the preferences layer, the database and the renderer all
 * agree on what "BALANCED" means without depending on the UI toolkit.
 *
 * @param minBlurRadiusPx smallest backdrop blur radius in pixels
 * @param maxBlurRadiusPx largest backdrop blur radius in pixels
 * @param saturation colour saturation boost applied to the backdrop copy
 * @param backdropPasses how many backdrop layers a single surface may composite
 * @param simulatedDepth true when depth is faked with gradients instead of real blur
 * @param supportsRefraction whether the refraction simulation is drawn at all
 * @param dithersBackdrop whether a subtle noise/dither pass is applied to hide banding
 * @param maxLiveSurfaces how many glass surfaces should be visible at once before the
 *   layout is expected to fall back to flat panels
 */
data class GlassProfileSpec(
    val profile: RenderingProfile,
    val minBlurRadiusPx: Int,
    val maxBlurRadiusPx: Int,
    val saturation: Float,
    val backdropPasses: Int,
    val simulatedDepth: Boolean,
    val supportsRefraction: Boolean,
    val dithersBackdrop: Boolean,
    val maxLiveSurfaces: Int,
) {
    init {
        require(minBlurRadiusPx >= 0) { "minBlurRadiusPx must be >= 0" }
        require(maxBlurRadiusPx >= minBlurRadiusPx) { "maxBlurRadiusPx must be >= minBlurRadiusPx" }
        require(backdropPasses >= 1) { "backdropPasses must be >= 1" }
    }

    /** Maps a 0..1 user intensity value onto the profile's blur radius range. */
    fun blurRadiusFor(intensity: Float): Int {
        val clamped = intensity.coerceIn(0f, 1f)
        return (minBlurRadiusPx + (maxBlurRadiusPx - minBlurRadiusPx) * clamped).toInt()
    }

    companion object {
        val ULTRA = GlassProfileSpec(
            profile = RenderingProfile.ULTRA,
            minBlurRadiusPx = 12,
            maxBlurRadiusPx = 64,
            saturation = 1.28f,
            backdropPasses = 2,
            simulatedDepth = false,
            supportsRefraction = true,
            dithersBackdrop = true,
            maxLiveSurfaces = 12,
        )

        val BALANCED = GlassProfileSpec(
            profile = RenderingProfile.BALANCED,
            minBlurRadiusPx = 8,
            maxBlurRadiusPx = 40,
            saturation = 1.14f,
            backdropPasses = 1,
            simulatedDepth = false,
            supportsRefraction = true,
            dithersBackdrop = false,
            maxLiveSurfaces = 16,
        )

        val LITE = GlassProfileSpec(
            profile = RenderingProfile.LITE,
            minBlurRadiusPx = 0,
            maxBlurRadiusPx = 0,
            saturation = 1f,
            backdropPasses = 1,
            simulatedDepth = true,
            supportsRefraction = false,
            dithersBackdrop = false,
            maxLiveSurfaces = 24,
        )

        fun forProfile(profile: RenderingProfile): GlassProfileSpec = when (profile) {
            RenderingProfile.ULTRA -> ULTRA
            RenderingProfile.BALANCED -> BALANCED
            RenderingProfile.LITE -> LITE
        }
    }
}
