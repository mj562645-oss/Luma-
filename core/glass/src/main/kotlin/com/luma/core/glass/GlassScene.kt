package com.luma.core.glass

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Offset
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile

/**
 * Layout geometry of the enclosing [GlassScene], shared with every surface.
 *
 * A composable cannot sample "whatever happens to be underneath it" — Android gives
 * it no access to pixels drawn by its siblings. So a `GlassScene` publishes its own
 * backdrop painter plus its measured size/origin, and each surface re-draws that same
 * backdrop, offset so it lines up exactly with the real one, then blurs it. That
 * yields true, *aligned* backdrop blur using only public Compose APIs.
 */
@Stable
class GlassSceneMetrics {
    var size: IntSize by mutableStateOf(IntSize.Zero)
        internal set

    var origin: Offset by mutableStateOf(Offset.Zero)
        internal set

    val isMeasured: Boolean get() = size.width > 0 && size.height > 0
}

/** Painter for the scene backdrop. Typically the wallpaper, drawn full-bleed. */
val LocalGlassBackdrop: ProvidableCompositionLocal<@Composable (Modifier) -> Unit> =
    staticCompositionLocalOf { { } }

/** Geometry of the enclosing [GlassScene]. Empty when no scene is installed. */
val LocalGlassSceneMetrics: ProvidableCompositionLocal<GlassSceneMetrics> =
    staticCompositionLocalOf { GlassSceneMetrics() }

/** The material every `GlassSurface` in this subtree uses unless overridden. */
val LocalGlassMaterial: ProvidableCompositionLocal<GlassMaterial> =
    staticCompositionLocalOf { GlassMaterial.Fallback }

/**
 * Installs a glass scene: one backdrop, one resolved material, many surfaces.
 *
 * Everything inside [content] can then use `GlassSurface`, `GlassCard`, `GlassButton`
 * and friends without threading capabilities or colours through every call site.
 */
@Composable
fun GlassScene(
    capabilities: GlassCapabilities,
    profile: RenderingProfile,
    backdrop: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    tuning: GlassTuning = GlassTuning.DEFAULT,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicTint: Color? = null,
    content: @Composable () -> Unit,
) {
    val metrics = remember { GlassSceneMetrics() }
    val material = rememberGlassMaterial(
        capabilities = capabilities,
        profile = profile,
        tuning = tuning,
        darkTheme = darkTheme,
        dynamicTint = dynamicTint,
    )

    Box(
        modifier.onGloballyPositioned { coordinates ->
            if (metrics.size != coordinates.size) metrics.size = coordinates.size
            metrics.origin = coordinates.positionInRoot()
        },
    ) {
        backdrop(Modifier.fillMaxSize())
        CompositionLocalProvider(
            LocalGlassSceneMetrics provides metrics,
            LocalGlassBackdrop provides backdrop,
            LocalGlassMaterial provides material,
        ) {
            content()
        }
    }
}

/**
 * Resolves (and remembers) a [GlassMaterial] without installing a scene — for
 * previews, tests and one-off surfaces rendered outside a `GlassScene`.
 */
@Composable
fun rememberGlassMaterial(
    capabilities: GlassCapabilities,
    profile: RenderingProfile,
    tuning: GlassTuning = GlassTuning.DEFAULT,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicTint: Color? = null,
): GlassMaterial = remember(capabilities, profile, tuning, darkTheme, dynamicTint) {
    GlassMaterialResolver.resolve(
        profile = profile,
        capabilities = capabilities,
        tuning = tuning,
        darkTheme = darkTheme,
        dynamicTint = dynamicTint,
    )
}
