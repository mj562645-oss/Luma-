package com.luma.core.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.luma.core.design.LumaMotion
import com.luma.core.design.LumaPalette
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing
import com.luma.core.design.LocalMotionProfile
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Modal glass bottom sheet: slides up from the bottom edge, drag or tap outside to
 * dismiss.
 *
 * Runs in its own window (Compose `Dialog`) so back and outside-focus behave like any
 * modal; the surface samples the scene backdrop through [GlassWindowBackdrop].
 *
 * ### Dismissal is a real gesture
 * The whole sheet can be dragged down. It settles back if released under
 * [DISMISS_DRAG_DP] of travel (and slower than [FLING_VELOCITY_DP_PER_SECOND]); past
 * either threshold it reports [onDismissRequest] and the exit transition plays before
 * the window closes. Back, scrim tap and (for callers that want one) a handle tap all
 * route through the same [onDismissRequest] — the sheet never closes itself, so the
 * caller's `visible` state stays the single source of truth.
 *
 * ### Motion
 * Slide and fade durations come from the active motion profile; disabled animations make
 * the sheet appear and disappear in one frame.
 */
@Composable
fun GlassBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissOnClickOutside: Boolean = true,
    showDragHandle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = LocalMotionProfile.current
    val window = rememberGlassWindowState(visible = visible, motion = motion)

    if (!window.isOpen) return

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        GlassWindowBackdrop(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(SCRIM)
                    .glassWindowScrim(onDismiss = if (dismissOnClickOutside) onDismissRequest else null),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AnimatedVisibility(
                    visibleState = window.transition,
                    enter = slideInVertically(animationSpec = motion.spec(LumaMotion.DurationLong)) { it } +
                        fadeIn(motion.spec(LumaMotion.DurationLong)),
                    exit = slideOutVertically(animationSpec = motion.spec(LumaMotion.DurationMedium)) { it } +
                        fadeOut(motion.spec(LumaMotion.DurationMedium)),
                ) {
                    GlassBottomSheetContent(
                        onDismissRequest = onDismissRequest,
                        showDragHandle = showDragHandle,
                        modifier = modifier,
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassBottomSheetContent(
    onDismissRequest: () -> Unit,
    showDragHandle: Boolean,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = LocalMotionProfile.current
    val material = LocalGlassMaterial.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val dragOffset = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { DISMISS_DRAG_DP.toPx() }
    val flingThresholdPx = with(density) { FLING_VELOCITY_DP_PER_SECOND.toPx() }

    GlassSurface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = LumaSpacing.sm, vertical = LumaSpacing.sm)
            .offset { IntOffset(0, dragOffset.value.roundToInt()) }
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                    scope.launch { dragOffset.snapTo((dragOffset.value + delta).coerceAtLeast(0f)) }
                },
                onDragStopped = { velocity ->
                    if (dragOffset.value > dismissThresholdPx || velocity > flingThresholdPx) {
                        onDismissRequest()
                    } else {
                        scope.launch {
                            dragOffset.animateTo(0f, motion.spec(LumaMotion.DurationMedium))
                        }
                    }
                },
            )
            .consumeTaps()
            .fillMaxWidth(),
        shape = LumaShapes.large,
    ) {
        Column(Modifier.padding(bottom = LumaSpacing.md)) {
            if (showDragHandle) {
                SheetDragHandle(onDismiss = onDismissRequest)
                Spacer(Modifier.height(LumaSpacing.xs))
            }
            content()
        }
    }
}

/**
 * The grabber. Tapping it is a documented shortcut for "close", in addition to dragging
 * the sheet — useful one-handed and for switch-access users, who cannot perform a drag.
 */
@Composable
private fun SheetDragHandle(onDismiss: () -> Unit) {
    val material = LocalGlassMaterial.current
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        Modifier
            .fillMaxWidth()
            .height(LumaSpacing.xxl)
            .clip(LumaShapes.pill)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(40.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(material.contentColor.copy(alpha = 0.35f)),
        )
    }
}

private val SCRIM: Color = LumaPalette.Ink.copy(alpha = 0.45f)
private val DISMISS_DRAG_DP = 120.dp
private val FLING_VELOCITY_DP_PER_SECOND = 600.dp
