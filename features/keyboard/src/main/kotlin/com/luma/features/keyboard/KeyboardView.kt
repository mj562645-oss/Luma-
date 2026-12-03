package com.luma.features.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luma.features.keyboard.model.Key
import com.luma.features.keyboard.model.KeyLayout
import com.luma.features.keyboard.model.KeyLayouts
import com.luma.features.keyboard.model.KeyboardUiState

/**
 * The keyboard as a pure surface: given state and callbacks, no Android input plumbing.
 *
 * Rendered with plain Compose primitives rather than the glass components on purpose:
 * an IME window has no backdrop to blur, and every extra layer costs frame time on
 * the one surface where the user is waiting for a letter to appear.
 */
@Composable
fun LumaKeyboardView(
    state: KeyboardUiState,
    onKey: (Key) -> Unit,
    onSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SuggestionRow(state.suggestions, onSuggestion)
        when (state.layout) {
            KeyLayout.LETTERS, KeyLayout.SYMBOLS -> {
                val rows = if (state.layout == KeyLayout.LETTERS) KeyLayouts.letters() else KeyLayouts.symbols()
                rows.forEach { row -> KeyRow(row, state.shifted, onKey) }
            }
            KeyLayout.EMOJI -> KeyLayouts.emoji.forEach { row -> EmojiRow(row, onKey) }
            KeyLayout.CLIPBOARD -> ClipboardPanel(state.clipboard, onKey)
        }
    }
}

@Composable
private fun SuggestionRow(words: List<String>, onSuggestion: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(40.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (words.isEmpty()) {
            Spacer(Modifier.weight(1f))
            Text(
                text = "Suggestions appear here once you have learned words",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(8f),
            )
            Spacer(Modifier.weight(1f))
        } else {
            words.forEach { word ->
                KeyCap(word, modifier = Modifier.weight(1f)) { onSuggestion(word) }
            }
        }
    }
}

@Composable
private fun KeyRow(row: List<Key>, shifted: Boolean, onKey: (Key) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        row.forEach { key ->
            val weight = when (key) {
                is Key.Character -> 1f
                Key.Space -> 4f
                else -> 2f
            }
            KeyCap(label(key, shifted), modifier = Modifier.weight(weight)) { onKey(key) }
        }
    }
}

@Composable
private fun EmojiRow(row: List<Key>, onKey: (Key) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        row.forEach { key ->
            KeyCap(label(key, shifted = false), modifier = Modifier.weight(1f), fontSize = 22.sp) { onKey(key) }
        }
    }
}

@Composable
private fun ClipboardPanel(clipboard: String?, onKey: (Key) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KeyCap(
            label = clipboard?.take(60)?.ifBlank { null } ?: "Clipboard is empty",
            modifier = Modifier.fillMaxWidth().height(56.dp),
            fontSize = 16.sp,
        ) { if (clipboard != null) onKey(Key.Paste) }
        KeyCap("Back to letters", modifier = Modifier.fillMaxWidth().height(44.dp)) { onKey(Key.ClipboardToggle) }
    }
}

internal fun label(key: Key, shifted: Boolean): String = when (key) {
    is Key.Character -> if (shifted) key.upper.toString() else key.lower.toString()
    Key.Shift -> "⇧"
    Key.Backspace -> "⌫"
    Key.Space -> "space"
    Key.LayoutToggle -> "?123"
    Key.EmojiToggle -> "🙂"
    Key.ClipboardToggle -> "📋"
    is Key.Emoji -> key.glyph
    Key.Paste -> "Paste"
    Key.Enter -> "↵"
}

@Composable
private fun KeyCap(
    label: String,
    modifier: Modifier,
    fontSize: androidx.compose.ui.unit.TextUnit = 20.sp,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            fontSize = fontSize,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
