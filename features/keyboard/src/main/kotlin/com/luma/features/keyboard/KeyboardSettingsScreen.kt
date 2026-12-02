package com.luma.features.keyboard

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassIconButton
import com.luma.core.glass.GlassSlider
import com.luma.core.glass.GlassSwitchRow
import com.luma.core.glass.GlassToolbar
import com.luma.core.preferences.KeyboardSettings

/**
 * Luma Keyboard's settings: the height, feedback and learning switches, and the two
 * system screens Luma cannot replace — enabling the keyboard and picking it.
 */
@Composable
fun KeyboardSettingsScreen(
    source: KeyboardSettingsSource,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings by source.settings.collectAsStateWithLifecycle(initialValue = KeyboardSettings())
    var pendingClear by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val update: ((KeyboardSettings) -> KeyboardSettings) -> Unit = { transform ->
        scope.launch { source.update(transform) }
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LumaSpacing.lg),
    ) {
        Spacer(Modifier.height(LumaSpacing.lg))
        GlassToolbar(
            title = "Keyboard",
            navigationIcon = {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                )
            },
            actions = {
                GlassIconButton(
                    icon = Icons.Filled.Settings,
                    contentDescription = "Open input method settings",
                    onClick = { context.startActivity(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS.let { android.content.Intent(it) }) },
                )
            },
        )
        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard {
            Text(
                text = "Luma Keyboard is an input method Android binds only after you enable it in " +
                    "system settings and select it. Luma never enables itself as your keyboard.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard {
            GlassSlider(
                value = (settings.heightDp - KeyboardSettings.MIN_HEIGHT_DP).toFloat() /
                    (KeyboardSettings.MAX_HEIGHT_DP - KeyboardSettings.MIN_HEIGHT_DP),
                onValueChange = { fraction ->
                    val dp = KeyboardSettings.MIN_HEIGHT_DP + (fraction * (KeyboardSettings.MAX_HEIGHT_DP - KeyboardSettings.MIN_HEIGHT_DP)).toInt()
                    update { it.copy(heightDp = dp) }
                },
                label = "Height",
                valueText = { "${settings.heightDp} dp" },
            )
        }
        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard {
            GlassSwitchRow(
                checked = settings.hapticFeedback,
                onCheckedChange = { value -> update { it.copy(hapticFeedback = value) } },
                title = "Haptic feedback",
                subtitle = "A light tap on each key",
            )
            GlassSwitchRow(
                checked = settings.soundOnKeyPress,
                onCheckedChange = { value -> update { it.copy(soundOnKeyPress = value) } },
                title = "Sound on key press",
            )
        }
        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard {
            GlassSwitchRow(
                checked = settings.learnWords,
                onCheckedChange = { value -> update { it.copy(learnWords = value) } },
                title = "Learn my words",
                subtitle = "Suggestions from words you commit. Stored only on this device; nothing is sent anywhere.",
            )
            GlassSwitchRow(
                checked = settings.showClipboardKey,
                onCheckedChange = { value -> update { it.copy(showClipboardKey = value) } },
                title = "Clipboard key",
                subtitle = "Paste the first line of the system clipboard",
            )
            if (settings.learnWords) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (pendingClear) "Cleared." else "",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    GlassButton(onClick = {
                        scope.launch { source.clearLearnedWords() }
                        pendingClear = true
                    }) { Text("Clear learned words") }
                }
            }
        }
        Spacer(Modifier.height(LumaSpacing.lg))
    }
}
