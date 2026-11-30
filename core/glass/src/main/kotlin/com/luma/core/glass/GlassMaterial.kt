package com.luma.core.glass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaPalette
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassProfileSpec
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile

/**
 * A fully resolved Liquid Glass material.
 *
 * This is what a renderer consumes: colours plus the [GlassMaterialParams] numbers.
 * It is [Immutable] so a `GlassScene` can hand the same instance to hundreds of
 * surfaces without invalidating them.
 */
@Immutable
data class GlassMaterial(
    val profile: RenderingProfile,
    val spec: GlassProfileSpec,
    /** Base surface colour; alpha comes from [params]. */
    val tint: Color,
    /** Colour for text/icons drawn on this material. */
    val contentColor: Color,
    /** Muted variant of [contentColor] for secondary text. */
    val mutedContentColor: Color,
    /** Accent colour for interactive affordances (thumb, focus ring, selected item). */
    val accentColor: Color,
    val params: GlassMaterialParams,
    val shadowElevation: Dp,
) {
    /** Elevation actually handed to the shadow renderer; `0.dp` when shadows are unsupported. */
    val effectiveElevation: Dp
        get() = if (params.shadowOpacity <= 0f) 0.dp else shadowElevation

    companion object {
        /**
         * Material used when a `GlassSurface` is rendered outside a `GlassScene`
         * (previews, tests, isolated component demos). Always flat, always safe.
         */
        val Fallback = GlassMaterial(
            profile = RenderingProfile.LITE,
            spec = GlassProfileSpec.LITE,
            tint = LumaPalette.glassTint(darkTheme = false),
            contentColor = LumaPalette.OnPaper,
            mutedContentColor = LumaPalette.OnPaperMuted,
            accentColor = LumaPalette.Accent,
            params = GlassMaterialParams(
                tintAlpha = 0.86f,
                blurRadiusPx = 0,
                saturation = 1f,
                highlightAlpha = 0.18f,
                borderAlpha = 0.12f,
                refraction = 0f,
                shadowOpacity = 0.18f,
                backdropLayers = 1,
                usesBackdrop = false,
                usesSimulatedDepth = true,
            ),
            shadowElevation = 6.dp,
        )
    }
}

/**
 * Builds a [GlassMaterial] from capabilities + dials.
 *
 * The colour side lives here (it needs Compose's [Color]); the numeric side is
 * delegated to [GlassMaterialMath] so it stays unit-testable without a UI runtime.
 */
object GlassMaterialResolver {

    fun resolve(
        profile: RenderingProfile,
        capabilities: GlassCapabilities,
        tuning: GlassTuning = GlassTuning.DEFAULT,
        darkTheme: Boolean = false,
        dynamicTint: Color? = null,
    ): GlassMaterial {
        val effectiveProfile = capabilities.clamp(profile)
        val spec = GlassProfileSpec.forProfile(effectiveProfile)
        val params = GlassMaterialMath.resolve(spec, capabilities, tuning)

        val base = LumaPalette.glassTint(darkTheme)
        val tint = dynamicTint?.let { seed ->
            blend(base, seed, strength = tuning.dynamicTint.coerceIn(0f, 1f) * 0.35f)
        } ?: base

        val contentColor = if (darkTheme) LumaPalette.OnInk else LumaPalette.OnPaper
        val muted = if (darkTheme) LumaPalette.OnInkMuted else LumaPalette.OnPaperMuted
        val accent = dynamicTint ?: LumaPalette.Accent

        val elevation = when (effectiveProfile) {
            RenderingProfile.ULTRA -> 18.dp
            RenderingProfile.BALANCED -> 12.dp
            RenderingProfile.LITE -> 6.dp
        }

        return GlassMaterial(
            profile = effectiveProfile,
            spec = spec,
            tint = tint,
            contentColor = contentColor,
            mutedContentColor = muted,
            accentColor = accent,
            params = params,
            shadowElevation = elevation,
        )
    }

    /**
     * Linear blend in sRGB space. Good enough for a subtle tint shift and — unlike a
     * proper colour-space conversion — impossible to get wrong at runtime.
     */
    private fun blend(from: Color, to: Color, strength: Float): Color {
        val s = strength.coerceIn(0f, 1f)
        return Color(
            red = from.red + (to.red - from.red) * s,
            green = from.green + (to.green - from.green) * s,
            blue = from.blue + (to.blue - from.blue) * s,
            alpha = from.alpha + (to.alpha - from.alpha) * s,
        )
    }
}
