package com.luma.os.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.luma.core.actions.SettingsDestination
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassIconButton
import com.luma.core.glass.GlassSectionHeader
import com.luma.core.glass.GlassToolbar

/** One entry of the Luma settings hub. */
data class SettingsEntry(
    val destination: SettingsDestination,
    val title: String,
    val subtitle: String,
    /** When set, a line of truth the user should know before relying on it. */
    val caveat: String? = null,
)

/**
 * Luma's own settings hub: the Phase 5 surfaces and their entry points. Each row opens
 * the real screen; nothing here is a placeholder.
 */
@Composable
fun LumaSettingsScreen(
    entries: List<SettingsEntry>,
    onOpen: (SettingsDestination) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LumaSpacing.lg),
    ) {
        Spacer(Modifier.height(LumaSpacing.lg))
        GlassToolbar(
            title = "Luma settings",
            navigationIcon = {
                GlassIconButton(icon = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", onClick = onBack)
            },
        )
        Spacer(Modifier.height(LumaSpacing.lg))
        GlassCard {
            GlassSectionHeader(title = "Home and device")
            entries.forEach { entry ->
                GlassCard(
                    onClick = { onOpen(entry.destination) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = LumaSpacing.xs),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(LumaSpacing.md),
                ) {
                    Text(text = entry.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = entry.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    entry.caveat?.let { caveat ->
                        Text(
                            text = caveat,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(LumaSpacing.xxl))
    }
}
