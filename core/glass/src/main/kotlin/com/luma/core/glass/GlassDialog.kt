package com.luma.core.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.luma.core.design.LumaMotion
import com.luma.core.design.LumaPalette
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing
import com.luma.core.design.LocalMotionProfile

/**
 * Modal glass dialog: a large-radius `GlassSurface` centred over a dimmed, blurred world.
 *
 * Runs in its own window (Compose `Dialog`), so back, outside-taps and focus are handled
 * by the platform. The surface still samples the scene backdrop — see
 * [GlassWindowBackdrop] for how, and for the one case where the sampling is approximate.
 *
 * Enter (fade + scale) and exit (fade + scale) run on the Luma curve under the active
 * motion profile; with animations disabled both are immediate.
 *
 * @param confirmButton primary action; typically a [GlassButton] or [GlassTextButton].
 * @param dismissButton secondary action, rendered before [confirmButton].
 */
@Composable
fun GlassDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    icon: (@Composable () -> Unit)? = null,
    dismissButton: @Composable () -> Unit = {},
    dismissOnClickOutside: Boolean = true,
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
                contentAlignment = Alignment.Center,
            ) {
                AnimatedVisibility(
                    visibleState = window.transition,
                    enter = fadeIn(motion.spec(LumaMotion.DurationMedium)) +
                        scaleIn(initialScale = 0.92f, animationSpec = motion.spec(LumaMotion.DurationMedium)),
                    exit = fadeOut(motion.spec(LumaMotion.DurationMedium)) +
                        scaleOut(targetScale = 0.96f, animationSpec = motion.spec(LumaMotion.DurationMedium)),
                ) {
                    GlassDialogSurface(
                        title = title,
                        text = text,
                        icon = icon,
                        dismissButton = dismissButton,
                        confirmButton = confirmButton,
                        modifier = modifier
                            .widthIn(max = 480.dp)
                            .fillMaxWidth()
                            .systemBarsPadding()
                            .padding(LumaSpacing.xxl),
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassDialogSurface(
    title: String,
    text: String?,
    icon: (@Composable () -> Unit)?,
    dismissButton: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier,
) {
    val material = LocalGlassMaterial.current

    GlassSurface(
        modifier = modifier.consumeTaps(),
        shape = LumaShapes.large,
    ) {
        Column(Modifier.padding(LumaSpacing.xl)) {
            if (icon != null) {
                Box(Modifier.padding(bottom = LumaSpacing.md)) { icon() }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = material.contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!text.isNullOrEmpty()) {
                Spacer(Modifier.height(LumaSpacing.sm))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = material.mutedContentColor,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(LumaSpacing.lg))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LumaSpacing.xs, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                dismissButton()
                confirmButton()
            }
        }
    }
}

private val SCRIM = LumaPalette.Ink.copy(alpha = 0.45f)
