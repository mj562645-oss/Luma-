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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.geometry.Offset
import com.luma.core.design.LocalMotionProfile
import com.luma.core.design.MotionProfile
import com.luma.core.design.rememberMotionProfile
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile

/**
 * Layout geometry of the enclosing [GlassScene], shared with every surface.
 *
 * A composable cannot sample "whatever happens to be underneath it" — Android gives it no
 * access to pixels drawn by its siblings. So a `GlassScene` records its own backdrop
 * painter into one [GraphicsLayer] at scene size and publishes that layer plus its
 * measured size/origin; each surface then draws the *same* recorded layer, offset so it
 * lines up exactly with the real backdrop, and blurs it. That yields true, *aligned*
 * backdrop blur using only public Compose APIs — and the backdrop is rasterised once per
 * scene, not once per surface.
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

/**
 * The scene backdrop, already rasterised. `null` outside a `GlassScene` (or inside a
 * secondary window that has not recorded yet) — surfaces then render without backdrop
 * sampling rather than guessing.
 */
val LocalGlassBackdropLayer: ProvidableCompositionLocal<GraphicsLayer?> =
    staticCompositionLocalOf { null }

/** Geometry of the enclosing [GlassScene]. Empty when no scene is installed. */
val LocalGlassSceneMetrics: ProvidableCompositionLocal<GlassSceneMetrics> =
    staticCompositionLocalOf { GlassSceneMetrics() }

/** The material every `GlassSurface` in this subtree uses unless overridden. */
val LocalGlassMaterial: ProvidableCompositionLocal<GlassMaterial> =
    staticCompositionLocalOf { GlassMaterial.Fallback }

/**
 * Installs a glass scene: one backdrop, one resolved material, one motion profile,
 * many surfaces.
 *
 * Everything inside [content] can then use `GlassSurface`, `GlassCard`, `GlassButton`
 * and friends without threading capabilities or colours through every call site.
 *
 * Material changes (a dial moved, a preset chosen, a profile pinned) are *animated* on
 * the Luma curve under the active [MotionProfile]; when the user has disabled animations
 * system-wide the material snaps instead. Nothing here animates at idle — an animation
 * only exists while a target value is in flight.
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
    val motion: MotionProfile = rememberMotionProfile(
        isLowRamDevice = capabilities.isLowRamDevice,
        isPowerSaveMode = capabilities.isPowerSaveMode,
    )
    val target = rememberGlassMaterial(
        capabilities = capabilities,
        profile = profile,
        tuning = tuning,
        darkTheme = darkTheme,
        dynamicTint = dynamicTint,
    )
    val material = animateGlassMaterialAsState(target = target, motion = motion)

    GlassBackdropSource(
        backdrop = backdrop,
        metrics = metrics,
        paint = true,
        modifier = modifier.fillMaxSize(),
    ) {
        CompositionLocalProvider(
            LocalGlassMaterial provides material,
            LocalMotionProfile provides motion,
            content = content,
        )
    }
}

/**
 * Records [backdrop] into a shared [GraphicsLayer] and provides everything a surface
 * needs to sample it: [LocalGlassBackdropLayer], [LocalGlassSceneMetrics] and the painter
 * itself (so a secondary window can re-record the same backdrop — see `GlassDialog`).
 *
 * The recorder sits inside its own `graphicsLayer()` so that invalidation elsewhere in
 * the scene — a slider moving, text changing — never re-runs the recording. The backdrop
 * is re-recorded only when the backdrop itself changes (size, theme, wallpaper).
 *
 * @param paint `true` for the real scene (the recorded layer is also what the user sees
 *   as the wallpaper). `false` for secondary windows that only need the recording: the
 *   painter is composed and recorded but nothing is painted, so the window stays
 *   transparent apart from what the caller draws on top.
 */
@Composable
internal fun GlassBackdropSource(
    backdrop: @Composable (Modifier) -> Unit,
    metrics: GlassSceneMetrics,
    paint: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val layer = rememberGraphicsLayer()

    Box(
        modifier.onGloballyPositioned { coordinates ->
            if (metrics.size != coordinates.size) metrics.size = coordinates.size
            metrics.origin = coordinates.positionInRoot()
        },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer()
                .drawWithCache {
                    onDrawWithContent {
                        // `record` retargets this scope's canvas into the layer for the
                        // duration of the block, so drawContent() lands in the layer.
                        layer.record { this@onDrawWithContent.drawContent() }
                        if (paint) drawLayer(layer)
                    }
                },
        ) {
            backdrop(Modifier.fillMaxSize())
        }

        CompositionLocalProvider(
            LocalGlassBackdrop provides backdrop,
            LocalGlassBackdropLayer provides layer,
            LocalGlassSceneMetrics provides metrics,
            content = content,
        )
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
