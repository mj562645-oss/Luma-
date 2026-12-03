package com.luma.core.glass

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import com.luma.core.design.LumaMotion
import com.luma.core.design.MotionProfile
import kotlinx.coroutines.delay

/**
 * Lifecycle of a glass overlay window ([GlassDialog], [GlassBottomSheet]).
 *
 * The window has to outlive `visible == false` long enough for the exit transition to
 * play; otherwise the window vanishes mid-animation. With animations disabled the exit
 * is zero-length and the window closes on the next frame, exactly like a plain `if`.
 *
 * The enter transition is driven by a [MutableTransitionState] that starts `false` and is
 * retargeted to `true` *after* the window's first composition — the documented way to
 * make `AnimatedVisibility` animate in on first appearance rather than pop.
 */
@Stable
internal class GlassWindowState internal constructor(
    /** Whether the window should be composed at all. */
    val isOpen: Boolean,
    /** Drives the `AnimatedVisibility` inside the window. */
    val transition: MutableTransitionState<Boolean>,
)

@Composable
internal fun rememberGlassWindowState(visible: Boolean, motion: MotionProfile): GlassWindowState {
    val exitMillis = motion.duration(LumaMotion.DurationMedium)
    var isOpen by remember { mutableStateOf(visible) }
    val transition = remember { MutableTransitionState(false) }

    LaunchedEffect(visible) {
        if (visible) {
            isOpen = true
            transition.targetState = true
        } else {
            transition.targetState = false
            if (exitMillis > 0) delay(exitMillis.toLong())
            isOpen = false
        }
    }

    return remember(isOpen, transition) { GlassWindowState(isOpen = isOpen, transition = transition) }
}

/**
 * Backdrop source for a secondary window.
 *
 * A `Dialog` is a new window with its own root, so it cannot reuse the activity's
 * [LocalGlassBackdropLayer]: the recorded pixels belong to another coordinate space.
 * Instead the same painter ([LocalGlassBackdrop]) is composed again and recorded into a
 * fresh layer *for this window*, with this window's own [GlassSceneMetrics]. Nothing is
 * painted — the window stays transparent — but every `GlassSurface` inside now samples a
 * backdrop recorded at exactly this window's size and origin.
 *
 * This lines up with the wallpaper behind the window only while two things hold, both of
 * which are true for Luma's own shell: the activity draws edge-to-edge with the same
 * full-size window, and the backdrop painter is deterministic for a given size
 * (`AuroraBackdrop` is). Under those conditions the two recordings are pixel-identical.
 * Where they do not hold (a host app that is letterboxed, a non-deterministic painter)
 * the glass still renders — the blur is simply offset by the difference. That is a
 * visual approximation, documented as one, never a crash.
 */
@Composable
internal fun GlassWindowBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val backdrop = LocalGlassBackdrop.current
    val metrics = remember { GlassSceneMetrics() }
    GlassBackdropSource(
        backdrop = backdrop,
        metrics = metrics,
        paint = false,
        modifier = modifier.fillMaxSize(),
        content = content,
    )
}

/** Scrim behind an overlay window; tapping it dismisses when [onDismiss] is non-null. */
@Composable
internal fun Modifier.glassWindowScrim(onDismiss: (() -> Unit)?): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return this
        .then(
            if (onDismiss != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onDismiss,
                )
            } else {
                Modifier
            },
        )
}

/**
 * Swallows taps so they do not fall through to the scrim behind a dialog or sheet. A
 * `GlassSurface` with no click handler of its own does not consume pointer input, and
 * without this a tap on the dialog's text would read as a tap outside.
 */
internal fun Modifier.consumeTaps(): Modifier = pointerInput(Unit) {
    detectTapGestures { }
}
