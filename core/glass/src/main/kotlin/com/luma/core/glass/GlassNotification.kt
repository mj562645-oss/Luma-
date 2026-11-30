package com.luma.core.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaMotion
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing
import com.luma.core.design.LocalMotionProfile

/** One action on a [GlassNotification]. */
data class GlassNotificationAction(
    val label: String,
    val onClick: () -> Unit,
)

/**
 * A notification rendered as glass.
 *
 * This is Luma's notification *component* — what the in-app notification centre, the
 * Control Center preview and future Luma widgets draw. It is not, and does not claim to
 * be, a way to post into the system shade: that requires a notification listener or a
 * privileged integration and is a later phase. Nothing here touches the system
 * notification service at all.
 *
 * Set [visible] to `false` to play the exit transition; the component then takes no
 * space, so it can sit in a list or at the top of a column without leaving a hole.
 *
 * @param meta short trailing line — a time ("now", "2m"), a source, a count.
 * @param onDismiss shows a dismiss affordance; Luma never removes a notification the
 *   user cannot also dismiss.
 */
@Composable
fun GlassNotification(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    meta: String? = null,
    icon: ImageVector? = null,
    actions: List<GlassNotificationAction> = emptyList(),
    onDismiss: (() -> Unit)? = null,
    visible: Boolean = true,
) {
    val motion = LocalMotionProfile.current
    val material = LocalGlassMaterial.current

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(motion.spec(LumaMotion.DurationMedium)) +
            slideInVertically(animationSpec = motion.spec(LumaMotion.DurationMedium)) { -it / 3 },
        exit = fadeOut(motion.spec(LumaMotion.DurationShort)) +
            slideOutVertically(animationSpec = motion.spec(LumaMotion.DurationShort)) { -it / 3 },
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = LumaShapes.medium,
            contentPadding = PaddingValues(LumaSpacing.md),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LumaSpacing.md),
            ) {
                if (icon != null) {
                    GlassIconContainer(
                        icon = icon,
                        containerSize = 40.dp,
                        iconSize = 20.dp,
                        tint = material.accentColor,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LumaSpacing.sm),
                    ) {
                        // fill = false: the title takes the remaining space but may be
                        // narrower, so a short title sits next to the meta instead of
                        // pushing it to the far edge.
                        Text(
                            text = title,
                            modifier = Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.titleSmall,
                            color = material.contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (meta != null) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = material.mutedContentColor,
                                maxLines = 1,
                            )
                        }
                    }
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = material.mutedContentColor,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onDismiss != null) {
                    GlassIconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = "Dismiss",
                        onClick = onDismiss,
                        iconSize = 16.dp,
                        tint = material.mutedContentColor,
                    )
                }
            }
            if (actions.isNotEmpty()) {
                Spacer(Modifier.height(LumaSpacing.xs))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(LumaSpacing.xs, Alignment.End),
                ) {
                    actions.forEach { action ->
                        GlassTextButton(onClick = action.onClick) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = material.accentColor,
                            )
                        }
                    }
                }
            }
        }
    }
}
