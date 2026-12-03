package com.luma.core.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaPalette

/**
 * Renders a Liquid Glass surface.
 *
 * Implementations are swappable so the same composable tree can run on a flagship
 * (real backdrop blur) and on an Android 8 device (simulated depth) without the
 * callers knowing or caring.
 *
 * Contract for implementations:
 *  - respect [GlassMaterial.effectiveElevation] — do not draw shadows on devices
 *    that cannot blur them;
 *  - never let a decorative child influence the surface's measured size (use
 *    `matchParentSize`, not `fillMaxSize`, inside the surface Box);
 *  - always call [content] last so it sits above the material.
 */
interface GlassRenderer {

    @Composable
    fun render(
        material: GlassMaterial,
        shape: Shape,
        modifier: Modifier,
        content: @Composable () -> Unit,
    )
}

/**
 * Renderer installed by the composition root.
 *
 * Defaults to [FlatGlassRenderer], which has no platform requirements and always
 * works, so a `GlassSurface` is never broken just because a scene forgot to install
 * a renderer.
 */
val LocalGlassRenderer: ProvidableCompositionLocal<GlassRenderer> =
    staticCompositionLocalOf { FlatGlassRenderer }

/**
 * The always-available renderer: translucent gradient tint, simulated depth,
 * hairline highlight, soft shadow. No backdrop sampling at all.
 *
 * This is the LITE path *and* the API < 31 fallback *and* the safe default — one
 * code path that cannot overdraw or crash.
 */
object FlatGlassRenderer : GlassRenderer {

    @Composable
    override fun render(
        material: GlassMaterial,
        shape: Shape,
        modifier: Modifier,
        content: @Composable () -> Unit,
    ) {
        val alpha = material.params.tintAlpha
        val tint = material.tint

        Box(
            modifier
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
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            tint.copy(alpha = alpha),
                            tint.copy(alpha = (alpha * 0.86f).coerceIn(0f, 1f)),
                        ),
                    ),
                ),
            propagateMinConstraints = true,
        ) {
            Box(Modifier.matchParentSize().glassSurfaceChrome(material = material, shape = shape))
            content()
        }
    }

    private val ShadowTint: Color = LumaPalette.Ink
}

private val HighlightColor: Color = LumaPalette.Highlight
private val DepthShadeColor: Color = Color(0xFF000000)

/**
 * Shared surface "chrome": the specular top highlight, the hairline border and — when
 * the material cannot blur — the gradient that fakes internal depth.
 *
 * Built with `drawWithCache` so the gradient brushes are created once per size change
 * rather than on every frame. `drawContent()` runs first so the chrome is painted
 * above whatever the modifier is attached to.
 */
fun Modifier.glassSurfaceChrome(material: GlassMaterial, shape: Shape): Modifier =
    drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val params = material.params

        val highlight = if (params.highlightAlpha > 0f) {
            Brush.verticalGradient(
                colors = listOf(
                    HighlightColor.copy(alpha = params.highlightAlpha),
                    HighlightColor.copy(alpha = params.highlightAlpha * 0.22f),
                    Color.Transparent,
                ),
                startY = 0f,
                endY = size.height * 0.6f,
            )
        } else {
            null
        }

        val border = if (params.borderAlpha > 0f) {
            Brush.verticalGradient(
                colors = listOf(
                    HighlightColor.copy(alpha = params.borderAlpha),
                    HighlightColor.copy(alpha = params.borderAlpha * 0.12f),
                ),
            )
        } else {
            null
        }

        val depthShade = if (params.usesSimulatedDepth) {
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.55f to Color.Transparent,
                1f to DepthShadeColor.copy(alpha = 0.16f),
            )
        } else {
            null
        }

        onDrawWithContent {
            drawContent()
            depthShade?.let { drawOutline(outline, brush = it, style = Fill) }
            highlight?.let { drawOutline(outline, brush = it, style = Fill) }
            border?.let { drawOutline(outline, brush = it, style = Stroke(width = 1.dp.toPx())) }
        }
    }
