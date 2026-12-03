package com.luma.core.glass

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import com.luma.core.design.LumaShapes

/**
 * The core Liquid Glass surface — and the single component every other glass
 * component in Luma OS is built from.
 *
 * It draws, back to front:
 *  1. a soft environmental shadow (only when the device can render one),
 *  2. the blurred backdrop copy, offset to align with the real scene backdrop,
 *  3. the adaptive tint,
 *  4. the specular top highlight + hairline border,
 *  5. [content].
 *
 * Steps 2–4 are the renderer's job; [LocalGlassRenderer] decides whether the device
 * gets real backdrop blur or the simulated-depth fallback.
 *
 * @param shape continuous rounded geometry; defaults to [LumaShapes.glass]
 * @param material resolved material; defaults to the enclosing `GlassScene`'s
 * @param renderer pluggable renderer; defaults to [LocalGlassRenderer]
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = LumaShapes.glass,
    material: GlassMaterial = LocalGlassMaterial.current,
    renderer: GlassRenderer = LocalGlassRenderer.current,
    content: @Composable () -> Unit,
) {
    renderer.render(material = material, shape = shape, modifier = modifier, content = content)
}
