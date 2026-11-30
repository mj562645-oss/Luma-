package com.luma.core.design

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * How much animation the device should be asked to render.
 *
 * Created from measured device facts and the user's own system animation setting — never
 * from a hard-coded guess, and never above what the device was measured to handle.
 */
data class MotionProfile(
    val scale: Float,
) {
    /**
     * `false` when the user has turned animations off at the OS level
     * (`ANIMATOR_DURATION_SCALE == 0`) or when the profile has been reduced to nothing.
     * Components use this to skip transitions entirely rather than running a 0ms one —
     * including work Compose's own duration scaling cannot reach (extra windows, custom
     * draw loops, staggered enter choreography).
     */
    val isAnimationEnabled: Boolean get() = scale > 0f

    /** Scales a base duration; `0` means "snap". */
    fun duration(baseMillis: Int): Int =
        if (!isAnimationEnabled) 0 else (baseMillis * scale).toInt().coerceAtLeast(1)

    /**
     * The one way Luma builds an animation spec: the signature curve, scaled by this
     * profile, or [snap] when animation is disabled.
     *
     * Every component goes through here so "how long does a press take?" has a single
     * answer and so a disabled profile really produces a `snap()` (one frame, no
     * animation object ticking) rather than a 0ms tween.
     *
     * The return type is deliberately [FiniteAnimationSpec]: it is what the
     * `fadeIn` / `slideInVertically` / `scaleIn` family demands, and it is accepted
     * wherever `AnimationSpec` is (`animate*AsState`, `Animatable.animateTo`).
     */
    fun <T> spec(baseMillis: Int, easing: Easing = LumaMotion.Standard): FiniteAnimationSpec<T> =
        if (isAnimationEnabled) {
            tween(durationMillis = duration(baseMillis), easing = easing)
        } else {
            snap()
        }

    companion object {
        val Full = MotionProfile(scale = 1f)
        val Reduced = MotionProfile(scale = 0.6f)
        val Minimal = MotionProfile(scale = 0.25f)

        /** Animations disabled at the OS level. Everything snaps. */
        val Disabled = MotionProfile(scale = 0f)
    }
}

/**
 * Motion policy.
 *
 * Pure, so the degradation ladder is a unit test instead of a device experiment:
 *
 *  1. the user disabled animations system-wide → [MotionProfile.Disabled];
 *  2. low-RAM device → [MotionProfile.Reduced];
 *  3. battery saver → [MotionProfile.Reduced];
 *  4. otherwise → [MotionProfile.Full].
 *
 * A device never gets more motion than it was measured to afford, and never gets motion
 * the user explicitly switched off.
 *
 * Compose already multiplies every `AnimationSpec` duration by the system animator scale
 * (that is what makes "remove animations" work for any Compose app). This resolver sits
 * *on top* of that: it adds the two reductions Compose does not know about — low RAM and
 * battery saver — and exposes an [MotionProfile.isAnimationEnabled] flag the UI can show
 * the user honestly. A stale read can therefore never re-enable an animation the OS has
 * switched off; it can only leave Luma's own reduction unapplied until the next composition.
 */
object MotionProfileResolver {

    fun resolve(
        isLowRamDevice: Boolean,
        isPowerSaveMode: Boolean,
        systemAnimationScale: Float,
    ): MotionProfile = when {
        systemAnimationScale <= 0f -> MotionProfile.Disabled
        isLowRamDevice -> MotionProfile.Reduced
        isPowerSaveMode -> MotionProfile.Reduced
        else -> MotionProfile.Full
    }
}

/** Motion profile for the current composition. Provided by `GlassScene`. */
val LocalMotionProfile: ProvidableCompositionLocal<MotionProfile> =
    staticCompositionLocalOf { MotionProfile.Full }

/**
 * Reads the system animation scale and resolves the motion profile once per composition.
 *
 * `Settings.Global.ANIMATOR_DURATION_SCALE` is 0 when the user has disabled animations in
 * accessibility or developer settings. Luma respects it rather than animating anyway.
 * Reading it needs no permission and falls back to `1` if the device refuses.
 */
@Composable
fun rememberMotionProfile(
    isLowRamDevice: Boolean,
    isPowerSaveMode: Boolean,
): MotionProfile {
    val context: Context = LocalContext.current
    val systemScale = remember(context) { readSystemAnimationScale(context) }
    return remember(isLowRamDevice, isPowerSaveMode, systemScale) {
        MotionProfileResolver.resolve(
            isLowRamDevice = isLowRamDevice,
            isPowerSaveMode = isPowerSaveMode,
            systemAnimationScale = systemScale,
        )
    }
}

private fun readSystemAnimationScale(context: Context): Float = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
}.getOrDefault(1f)
