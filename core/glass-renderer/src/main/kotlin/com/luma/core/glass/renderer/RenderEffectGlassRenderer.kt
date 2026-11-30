package com.luma.core.glass.renderer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.saturation
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Offset
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaPalette
import com.luma.core.glass.FlatGlassRenderer
import com.luma.core.glass.GlassMaterial
import com.luma.core.glass.GlassRenderer
import com.luma.core.glass.GlassSceneMetrics
import com.luma.core.glass.LocalGlassBackdrop
import com.luma.core.glass.LocalGlassSceneMetrics
import com.luma.core.glass.glassSurfaceChrome
import kotlin.math.roundToInt

/**
 * The high-quality renderer: real backdrop blur via `RenderEffect`.
 *
 * Requires Android 12+ with hardware acceleration. A surface whose material resolves
 * to `usesBackdrop == false` (LITE profile, battery saver, blur dial at zero) is
 * handed straight to [FlatGlassRenderer], so the expensive path is never taken on a
 * device that cannot pay for it.
 *
 * ### How the backdrop is sampled
 * A composable cannot read pixels drawn by a sibling, so this renderer re-draws the
 * scene's backdrop painter inside the surface — sized to the *scene*, not the surface
 * — and translates it by the surface's offset within the scene. The parent clip cuts
 * it to the surface shape. The result lines up with the real backdrop behind the
 * surface, which is what makes the blur read as refraction instead of as a frosted
 * sticker.
 *
 * The backdrop node reports a `0 x 0` measured size, so it never stretches the
 * surface it decorates: only [content] decides how big a `GlassSurface` is.
 *
 * ### Cost
 * One (BALANCED) or two (ULTRA) extra backdrop draws per visible surface. This is the
 * single most expensive thing Luma OS does, which is why it is gated on capability
 * and dropped entirely under the LITE profile. Caching the backdrop into a bitmap is
 * a planned Phase 2 optimisation and is **not** implemented yet.
 */
class RenderEffectGlassRenderer : GlassRenderer {

    @Composable
    override fun render(
        material: GlassMaterial,
        shape: Shape,
        modifier: Modifier,
        content: @Composable () -> Unit,
    ) {
        val params = material.params

        if (!params.usesBackdrop || params.blurRadiusPx <= 0) {
            FlatGlassRenderer.render(material = material, shape = shape, modifier = modifier, content = content)
            return
        }

        val metrics: GlassSceneMetrics = LocalGlassSceneMetrics.current
        val backdrop = LocalGlassBackdrop.current
        val density = LocalDensity.current
        val blurRadius: Dp = with(density) { params.blurRadiusPx.toDp() }

        var surfaceOrigin by remember { mutableStateOf(Offset.Unspecified) }

        Box(
            modifier
                .onGloballyPositioned { coordinates -> surfaceOrigin = coordinates.positionInRoot() }
                .then(
                    if (material.effectiveElevation > 0.dp) {
                        Modifier.shadow(
                            elevation = material.effectiveElevation,
                            shape = shape,
                            clip = false,
                            ambientColor = ShadowTint,
                            spotColor = ShadowTint,
                        )
                    } else {
                        Modifier
                    },
                )
                .clip(shape),
            propagateMinConstraints = true,
        ) {
            if (metrics.isMeasured && surfaceOrigin.isSpecified) {
                BackdropLayer(
                    material = material,
                    metrics = metrics,
                    surfaceOrigin = surfaceOrigin,
                    backdrop = backdrop,
                    blurRadius = blurRadius,
                    magnification = 1f,
                    layerAlpha = 1f,
                )

                // ULTRA only: a slightly magnified, softer second copy. It displaces the
                // sampled backdrop the way a convex glass edge refracts what is behind it.
                if (params.backdropLayers > 1 && params.refraction > 0f) {
                    BackdropLayer(
                        material = material,
                        metrics = metrics,
                        surfaceOrigin = surfaceOrigin,
                        backdrop = backdrop,
                        blurRadius = blurRadius * 1.6f,
                        magnification = 1f + params.refraction * REFRACTION_MAGNIFICATION,
                        layerAlpha = REFRACTION_LAYER_ALPHA,
                    )
                }
            }

            Box(
                Modifier
                    .matchParentSize()
                    .background(material.tint.copy(alpha = params.tintAlpha)),
            )
            Box(Modifier.matchParentSize().glassSurfaceChrome(material = material, shape = shape))

            content()
        }
    }

    @Composable
    private fun BackdropLayer(
        material: GlassMaterial,
        metrics: GlassSceneMetrics,
        surfaceOrigin: Offset,
        backdrop: @Composable (Modifier) -> Unit,
        blurRadius: Dp,
        magnification: Float,
        layerAlpha: Float,
    ) {
        val deltaX = (metrics.origin.x - surfaceOrigin.x).roundToInt()
        val deltaY = (metrics.origin.y - surfaceOrigin.y).roundToInt()
        val sceneWidth = metrics.size.width
        val sceneHeight = metrics.size.height

        Box(
            Modifier
                // Report 0x0 to the parent so this decorative layer never affects the
                // surface's size, while still measuring the backdrop at scene size.
                .layout { measurable, _ ->
                    val placeable = measurable.measure(Constraints.fixed(sceneWidth, sceneHeight))
                    layout(0, 0) { placeable.placeRelative(deltaX, deltaY) }
                }
                .graphicsLayer {
                    scaleX = magnification
                    scaleY = magnification
                    // Magnify away from the top-left corner so the sampled region shifts.
                    transformOrigin = TransformOrigin(0f, 0f)
                    alpha = layerAlpha
                }
                .blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                .saturation(saturation = material.params.saturation),
        ) {
            backdrop(Modifier.fillMaxSize())
        }
    }

    private companion object {
        const val REFRACTION_MAGNIFICATION = 0.035f
        const val REFRACTION_LAYER_ALPHA = 0.55f
        val ShadowTint: Color = LumaPalette.Ink
    }
}
