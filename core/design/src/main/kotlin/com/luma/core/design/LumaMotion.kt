package com.luma.core.design

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Motion + spacing tokens.
 *
 * Animation quality is a *capability* decision: [MotionProfile] carries a duration
 * multiplier that the caller scales down for LITE devices or battery saver, so a
 * low-end phone never animates at Ultra cost.
 */
object LumaMotion {

    /** "Emphasised decelerate" — the signature Luma curve. */
    val Standard: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    /** "Emphasised accelerate" — used for exits. */
    val Exit: Easing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    /** Gentle overshoot for playful confirmations only. */
    val Overshoot: Easing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1.0f)

    const val DurationShort = 140
    const val DurationMedium = 260
    const val DurationLong = 420
}

object LumaSpacing {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
    val xxxl: Dp = 48.dp

    /** Minimum touch target mandated by the design system. */
    val TouchTarget: Dp = 48.dp
}

/**
 * How much animation the device should be asked to render.
 *
 * Created from [com.luma.core.device.PowerRestrictions] and the active rendering
 * profile; never from a hard-coded guess.
 */
data class MotionProfile(
    val scale: Float,
    val respectsReducedMotion: Boolean,
) {
    fun duration(baseMillis: Int): Int = (baseMillis * scale).toInt().coerceAtLeast(1)

    companion object {
        val Full = MotionProfile(scale = 1f, respectsReducedMotion = true)
        val Reduced = MotionProfile(scale = 0.6f, respectsReducedMotion = true)
        val Minimal = MotionProfile(scale = 0.25f, respectsReducedMotion = true)
    }
}
