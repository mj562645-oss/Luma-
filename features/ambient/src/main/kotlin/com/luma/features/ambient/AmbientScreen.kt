package com.luma.features.ambient

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.luma.core.preferences.AmbientBackground

/**
 * Luma's ambient clock: black, a large dim time, the date, battery and whatever is
 * playing. Drawn with the cheapest possible material — no glass, no blur, no animation —
 * and updated once a minute, at the minute boundary.
 *
 * This is not an always-on display: Android gives an app nothing once the screen is off.
 * It is for a device lying on a desk or charging, where the user wants the time at a
 * glance. "Keep screen on" sets a window flag while this screen is visible; it is a
 * choice the user makes here, not a wake lock Luma holds in the background.
 *
 * Phase 10: "Over lock screen" keeps this screen visible on top of Android's keyguard
 * (8.1+) while it is open — the keyguard itself stays the system's, and unlocking stays
 * Android's own step. The activity applies the flag; the screen only shows the choice.
 */
@Composable
fun AmbientScreen(
    state: AmbientUiState,
    onToggleKeepScreenOn: () -> Unit,
    onCycleBackground: () -> Unit,
    onToggleShowOverLock: () -> Unit = {},
    canShowOverLock: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when (state.background) {
            // A static gradient, drawn once: cheap, and still far darker than any glass.
            AmbientBackground.DIM_GRADIENT -> Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0A0D14), Color(0xFF141A2A), Color(0xFF070810)),
                        ),
                    ),
            )
            AmbientBackground.PLAIN -> Unit
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = state.timeText,
                style = MaterialTheme.typography.displayLarge,
                color = Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.dateText,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.48f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                state.battery?.let { battery ->
                    Text(
                        text = buildString {
                            append(battery.level)
                            append("%")
                            if (battery.isCharging) append(" · charging")
                            if (battery.isPowerSaveMode) append(" · battery saver")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.55f),
                    )
                }
                if (state.keepScreenOn) {
                    Text(
                        text = "screen stays on",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.40f),
                    )
                }
            }
        }

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AmbientPill(
                label = if (state.keepScreenOn) "Keep screen on: yes" else "Keep screen on: no",
                onClick = onToggleKeepScreenOn,
            )
            AmbientPill(
                label = "Background: ${if (state.background == AmbientBackground.PLAIN) "black" else "dim gradient"}",
                onClick = onCycleBackground,
            )
            if (canShowOverLock) {
                AmbientPill(
                    label = if (state.showOverLock) "Over lock screen: yes" else "Over lock screen: no",
                    onClick = onToggleShowOverLock,
                )
            }
        }
    }
}

/** A barely-there control: a dim outline and dim text, nothing that glows. */
@Composable
private fun AmbientPill(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick),
        color = Color.White.copy(alpha = 0.06f),
        contentColor = Color.White.copy(alpha = 0.55f),
        shape = CircleShape,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
