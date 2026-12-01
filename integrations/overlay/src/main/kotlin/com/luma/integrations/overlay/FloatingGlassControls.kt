package com.luma.integrations.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaShapes
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassIconButton
import com.luma.core.glass.GlassSurface
import com.luma.core.glass.GlassSwitchRow
import com.luma.core.glass.GlassTextButton
import com.luma.core.glass.LocalGlassMaterial
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile

/**
 * Everything the floating controls display, derived by the coordinator from live state.
 * Kept free of Android types so the settings screen can show a faithful preview of the
 * exact same composable the overlay window hosts.
 */
data class FloatingControlsUi(
    /** `false` = resting bubble, `true` = expanded panel. */
    val expanded: Boolean = false,
    /** Label of the app in front, or `null` when it is unknown (no Usage access yet). */
    val overAppLabel: String? = null,
    /** Whether a per-app "prominent" override is set for the app in front. */
    val prominentHere: Boolean = false,
    /** The overlay material dials — already blur-free and transparency-capped by policy. */
    val tuning: GlassTuning = GlassTuning.DEFAULT,
    val profile: RenderingProfile = RenderingProfile.LITE,
    val darkTheme: Boolean = false,
    /** Whether the overlay follows the system's dynamic colour, as Luma's own UI does. */
    val dynamicColor: Boolean = true,
)

/**
 * What the controls can do. The coordinator wires each one to a real effect; the drag
 * callbacks are the window's, so the composables never touch `WindowManager`.
 */
class FloatingControlsActions(
    val onToggleExpand: () -> Unit,
    val onDismiss: () -> Unit,
    val onDragBy: (dxPx: Float, dyPx: Float) -> Unit,
    val onDragEnd: () -> Unit,
    val onOpenLuma: () -> Unit,
    val onHideOverThisApp: () -> Unit,
    val onToggleProminentHere: () -> Unit,
    val onTurnOff: () -> Unit,
) {
    companion object {
        /** For previews inside Luma's own UI, where nothing should happen. */
        val Preview = FloatingControlsActions(
            onToggleExpand = {},
            onDismiss = {},
            onDragBy = { _, _ -> },
            onDragEnd = {},
            onOpenLuma = {},
            onHideOverThisApp = {},
            onToggleProminentHere = {},
            onTurnOff = {},
        )
    }
}

/**
 * Luma's floating glass controls: a small resting bubble that expands into a panel of
 * Luma-owned actions. Only these controls exist in the overlay window — the window
 * never covers more of the screen than they do, and every touch outside it passes
 * straight through to the app below (`FLAG_NOT_TOUCH_MODAL`).
 */
@Composable
fun FloatingGlassControls(
    ui: FloatingControlsUi,
    actions: FloatingControlsActions,
    modifier: Modifier = Modifier,
    /**
     * `false` for the settings preview: no tap or drag handlers are installed, so the
     * preview never swallows scroll gestures and can never move anything.
     */
    interactive: Boolean = true,
) {
    if (ui.expanded) {
        FloatingGlassPanel(ui = ui, actions = actions, modifier = modifier, interactive = interactive)
    } else {
        FloatingGlassBubble(ui = ui, actions = actions, modifier = modifier, interactive = interactive)
    }
}

/** Tap-to-expand plus drag; the window moves by the same delta so the finger stays put. */
private fun Modifier.bubbleGestures(actions: FloatingControlsActions): Modifier = this
    .pointerInput(actions) { detectTapGestures(onTap = { actions.onToggleExpand() }) }
    .pointerInput(actions) {
        detectDragGestures(
            onDrag = { _, drag -> actions.onDragBy(drag.x, drag.y) },
            onDragEnd = { actions.onDragEnd() },
            onDragCancel = { actions.onDragEnd() },
        )
    }

private fun Modifier.dragHandle(actions: FloatingControlsActions): Modifier = this
    .pointerInput(actions) {
        detectDragGestures(
            onDrag = { _, drag -> actions.onDragBy(drag.x, drag.y) },
            onDragEnd = { actions.onDragEnd() },
            onDragCancel = { actions.onDragEnd() },
        )
    }

@Composable
private fun FloatingGlassBubble(
    ui: FloatingControlsUi,
    actions: FloatingControlsActions,
    modifier: Modifier,
    interactive: Boolean,
) {
    val material = LocalGlassMaterial.current
    val description = if (ui.overAppLabel != null) {
        "Luma floating controls over ${ui.overAppLabel}"
    } else {
        "Luma floating controls"
    }
    GlassSurface(
        modifier = modifier
            .size(BUBBLE_SIZE)
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .then(if (interactive) Modifier.bubbleGestures(actions) else Modifier),
        shape = CircleShape,
    ) {
        Box(contentAlignment = Alignment.Center) {
            LumaGlyph(color = material.accentColor)
        }
    }
}

@Composable
private fun FloatingGlassPanel(
    ui: FloatingControlsUi,
    actions: FloatingControlsActions,
    modifier: Modifier,
    interactive: Boolean,
) {
    val material = LocalGlassMaterial.current
    val overApp = ui.overAppLabel

    GlassSurface(
        modifier = modifier
            .width(PANEL_WIDTH)
            .semantics { contentDescription = "Luma floating controls panel" },
        shape = LumaShapes.large,
    ) {
        Column(Modifier.padding(LumaSpacing.md)) {
            // Header doubles as the drag handle for the panel.
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (interactive) Modifier.dragHandle(actions) else Modifier)
                    .padding(end = LumaSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LumaGlyph(color = material.accentColor)
                Spacer(Modifier.width(LumaSpacing.sm))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Luma",
                        style = MaterialTheme.typography.titleSmall,
                        color = material.contentColor,
                        maxLines = 1,
                    )
                    Text(
                        text = if (overApp != null) "Over $overApp" else "Over another app",
                        style = MaterialTheme.typography.bodySmall,
                        color = material.mutedContentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                GlassIconButton(
                    icon = Icons.Filled.Close,
                    contentDescription = "Collapse to bubble",
                    onClick = actions.onDismiss,
                )
            }

            Spacer(Modifier.height(LumaSpacing.sm))
            Text(
                text = "Luma's own controls. They never restyle this app, read its screen " +
                    "or cover its own buttons.",
                style = MaterialTheme.typography.bodySmall,
                color = material.mutedContentColor,
            )
            Spacer(Modifier.height(LumaSpacing.md))

            GlassButton(onClick = actions.onOpenLuma, modifier = Modifier.fillMaxWidth()) {
                Text(text = "Open Luma", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(LumaSpacing.xs))
            GlassSwitchRow(
                checked = ui.prominentHere,
                onCheckedChange = { actions.onToggleProminentHere() },
                title = "Prominent here",
                subtitle = if (overApp != null) {
                    "More opaque controls whenever you are in $overApp"
                } else {
                    "Needs Usage access — Luma cannot see which app is in front"
                },
                enabled = overApp != null,
            )
            Spacer(Modifier.height(LumaSpacing.xs))
            GlassTextButton(
                onClick = actions.onHideOverThisApp,
                modifier = Modifier.fillMaxWidth(),
                enabled = overApp != null,
            ) {
                Text(
                    text = "Hide over this app",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (overApp != null) material.contentColor else material.mutedContentColor,
                )
            }
            GlassTextButton(
                onClick = actions.onTurnOff,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Turn floating controls off",
                    style = MaterialTheme.typography.labelLarge,
                    color = material.contentColor,
                )
            }
        }
    }
}

/** The small two-drop mark that identifies the controls as Luma's. */
@Composable
private fun LumaGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(GLYPH_SIZE)) {
        val radius = size.minDimension / 3f
        drawCircle(color = color, radius = radius, center = Offset(size.width * 0.38f, size.height * 0.5f), alpha = 0.95f)
        drawCircle(color = color, radius = radius, center = Offset(size.width * 0.62f, size.height * 0.5f), alpha = 0.55f)
    }
}

private val BUBBLE_SIZE = 56.dp
private val GLYPH_SIZE = 22.dp
private val PANEL_WIDTH = 296.dp
