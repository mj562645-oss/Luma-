package com.luma.core.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.luma.core.design.LocalMotionProfile
import com.luma.core.design.LumaMotion

/**
 * Press feedback shared by every interactive glass component.
 *
 * Liquid Glass responds to touch by very slightly shrinking the whole surface — a
 * physical cue rather than a ripple, which keeps the material looking like glass
 * instead of like a flat button. The scale is animated on the Luma curve for a short
 * beat, scaled by the active [com.luma.core.design.MotionProfile]; when the user has
 * disabled animations the pressed scale still applies, it just snaps.
 */
@Composable
internal fun Modifier.glassPressFeedback(
    interactionSource: MutableInteractionSource,
    enabled: Boolean,
): Modifier {
    val motion = LocalMotionProfile.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) PRESSED_SCALE else 1f,
        animationSpec = motion.spec(LumaMotion.DurationShort),
        label = "glassPressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (enabled) 1f else DISABLED_ALPHA
    }
}

private const val PRESSED_SCALE = 0.97f
private const val DISABLED_ALPHA = 0.55f
