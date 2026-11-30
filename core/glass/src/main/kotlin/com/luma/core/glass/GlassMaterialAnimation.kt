package com.luma.core.glass

import androidx.compose.animation.core.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import com.luma.core.design.LocalMotionProfile
import com.luma.core.design.LumaMotion
import com.luma.core.design.MotionProfile

/**
 * Animates between two [GlassMaterial]s.
 *
 * This is what makes Luma feel like a physical material rather than a set of presets:
 * dragging a dial or switching a rendering profile glides the tint, blur, saturation,
 * highlight, border, refraction and shadow together on one curve instead of snapping.
 *
 * The discrete decisions (`usesBackdrop`, backdrop layer count) are re-derived from the
 * *animated* continuous values by [GlassMaterialParams.derive], so a material sliding to
 * zero blur hands over to simulated depth at exactly the moment the radius reaches zero.
 * `profile` and `spec` are the *target's* from the first frame — they are the envelope
 * the animation is allowed to move within, not something to interpolate.
 *
 * ### Cost, honestly
 * While a value is in flight every visible glass surface re-renders its backdrop blur
 * each frame. That is the most expensive thing Luma does, and it is bounded three ways:
 * it only runs while a value is actually changing (never at idle), it is shortened by
 * the active [MotionProfile], and it does not run at all when the user has disabled
 * animations system-wide — then every spec is `snap()` and the material changes in a
 * single frame.
 */
@Composable
fun animateGlassMaterialAsState(
    target: GlassMaterial,
    motion: MotionProfile = LocalMotionProfile.current,
): GlassMaterial {
    val floatSpec = motion.spec<Float>(LumaMotion.DurationMedium)
    val colorSpec = motion.spec<androidx.compose.ui.graphics.Color>(LumaMotion.DurationMedium)

    val tintAlpha by animateFloatAsState(target.params.tintAlpha, floatSpec, label = "glassTintAlpha")
    val blurRadius by animateFloatAsState(
        target.params.blurRadiusPx.toFloat(),
        floatSpec,
        label = "glassBlurRadius",
    )
    val saturation by animateFloatAsState(target.params.saturation, floatSpec, label = "glassSaturation")
    val highlightAlpha by animateFloatAsState(target.params.highlightAlpha, floatSpec, label = "glassHighlight")
    val borderAlpha by animateFloatAsState(target.params.borderAlpha, floatSpec, label = "glassBorder")
    val refraction by animateFloatAsState(target.params.refraction, floatSpec, label = "glassRefraction")
    val shadowOpacity by animateFloatAsState(target.params.shadowOpacity, floatSpec, label = "glassShadow")
    val elevation by animateFloatAsState(target.shadowElevation.value, floatSpec, label = "glassElevation")

    val tint by animateColorAsState(target.tint, colorSpec, label = "glassTint")
    val contentColor by animateColorAsState(target.contentColor, colorSpec, label = "glassContent")
    val mutedContentColor by animateColorAsState(
        target.mutedContentColor,
        colorSpec,
        label = "glassMutedContent",
    )
    val accentColor by animateColorAsState(target.accentColor, colorSpec, label = "glassAccent")

    val params = GlassMaterialParams.derive(
        tintAlpha = tintAlpha,
        blurRadiusPx = blurRadius.toInt(),
        saturation = saturation,
        highlightAlpha = highlightAlpha,
        borderAlpha = borderAlpha,
        refraction = refraction,
        shadowOpacity = shadowOpacity,
        maxBackdropLayers = target.params.backdropLayers,
    )

    return GlassMaterial(
        profile = target.profile,
        spec = target.spec,
        tint = tint,
        contentColor = contentColor,
        mutedContentColor = mutedContentColor,
        accentColor = accentColor,
        params = params,
        shadowElevation = Dp(elevation),
    )
}
