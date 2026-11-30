package com.luma.core.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaMotion
import com.luma.core.design.LumaPalette
import com.luma.core.design.LocalMotionProfile

/**
 * The Luma toggle: a glass pill with a sliding thumb.
 *
 * Drawn from the active material rather than Material's `Switch`, so the track and thumb
 * sit on the surface like everything else. The whole control has `Role.Switch` semantics
 * and a 48dp minimum touch target; the visible pill is 52 x 32dp.
 *
 * The thumb travel and both colours animate on the Luma curve under the active
 * [com.luma.core.design.MotionProfile] and snap when animations are disabled.
 *
 * @param onCheckedChange pass `null` when the switch is purely the visual state of a row
 *   that handles the tap itself ([GlassSwitchRow]). The switch then drops out of the
 *   semantics tree entirely so the row is the single accessibility node — one control,
 *   one focus stop — instead of a second, inert switch nested inside it.
 */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val material = LocalGlassMaterial.current
    val motion = LocalMotionProfile.current
    val interactionSource = remember { MutableInteractionSource() }

    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            material.accentColor.copy(alpha = 0.55f)
        } else {
            material.contentColor.copy(alpha = 0.14f)
        },
        animationSpec = motion.spec(LumaMotion.DurationShort),
        label = "switchTrack",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) LumaPalette.PaperElevated else material.contentColor.copy(alpha = 0.85f),
        animationSpec = motion.spec(LumaMotion.DurationShort),
        label = "switchThumb",
    )
    val thumbOffset: Dp by animateDpAsState(
        targetValue = if (checked) TRACK_WIDTH - THUMB_SIZE - THUMB_INSET * 2 else 0.dp,
        animationSpec = motion.spec(LumaMotion.DurationShort),
        label = "switchThumbOffset",
    )

    Box(
        modifier
            // `toggleable` first so the touch target is the full 48dp-high interactive
            // area, not just the 32dp pill drawn inside it. No ripple: glass has its own
            // feedback, and the thumb's slide *is* the feedback here.
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = onCheckedChange,
                    )
                } else {
                    Modifier.clearAndSetSemantics { }
                },
            )
            .minimumInteractiveComponentSize()
            .size(TRACK_WIDTH, TRACK_HEIGHT)
            .clip(CircleShape)
            .background(trackColor)
            .padding(THUMB_INSET),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = thumbOffset)
                .size(THUMB_SIZE)
                .shadow(elevation = 2.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

private val TRACK_WIDTH = 52.dp
private val TRACK_HEIGHT = 32.dp
private val THUMB_SIZE = 26.dp
private val THUMB_INSET = 3.dp
