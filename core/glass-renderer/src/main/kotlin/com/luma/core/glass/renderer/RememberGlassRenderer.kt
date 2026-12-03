package com.luma.core.glass.renderer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.luma.core.glass.FlatGlassRenderer
import com.luma.core.glass.GlassRenderer
import com.luma.core.glass.capabilities.GlassCapabilities

/**
 * Chooses and remembers the renderer a composition should install.
 *
 * The decision is capability-driven: a device that cannot blur gets
 * [FlatGlassRenderer] and never constructs the expensive path at all. Because the
 * result is remembered against [capabilities], it is created once per composition
 * rather than once per surface.
 */
@Composable
fun rememberLumaGlassRenderer(capabilities: GlassCapabilities): GlassRenderer =
    remember(capabilities) {
        if (capabilities.supportsBackdropBlur) RenderEffectGlassRenderer() else FlatGlassRenderer
    }
