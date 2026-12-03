package com.luma.features.gestures

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalContext
import com.luma.core.actions.GestureKind
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassChoiceGroup
import com.luma.core.glass.GlassChoiceOption
import com.luma.core.glass.GlassIconButton
import com.luma.core.glass.GlassSectionHeader
import com.luma.core.glass.GlassToolbar
import com.luma.integrations.android.SystemIntents

private const val NONE = "none"

/**
 * Gesture settings: what a swipe down or a double tap on Luma's Home does. Every option
 * is an allowlisted, non-sensitive action; a target that needs notification access says
 * so and links to the real system screen that grants it.
 */
@Composable
fun GesturesScreen(
    state: GesturesUiState,
    onBind: (GestureKind, targetId: String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LumaSpacing.lg),
    ) {
        Spacer(Modifier.height(LumaSpacing.lg))
        GlassToolbar(
            title = "Gestures",
            navigationIcon = {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                )
            },
        )
        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard {
            Text(
                text = "Luma's Home recognises two free gestures. Swipe up is always the app drawer and left/right change pages; " +
                    "Android keeps the screen edges for its own gestures, which Luma cannot and does not intercept.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(LumaSpacing.lg))

        state.rows.forEach { row ->
            GlassCard {
                GlassSectionHeader(title = row.title)
                Text(
                    text = row.hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(LumaSpacing.sm))
                GlassChoiceGroup(
                    options = listOf(GlassChoiceOption(id = NONE, title = "Nothing", subtitle = "The gesture does nothing")) +
                        state.targets.map { target ->
                            GlassChoiceOption(id = target.id, title = target.title, subtitle = target.subtitle)
                        },
                    selectedId = row.target?.id ?: NONE,
                    onSelect = { option -> onBind(row.gesture, option.id.takeIf { it != NONE }) },
                )
                row.missingPermission?.let { permission ->
                    Spacer(Modifier.height(LumaSpacing.sm))
                    Text(
                        text = "${row.target?.title} needs ${permission.title}. Until it is granted, this gesture does nothing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(LumaSpacing.xs))
                    GlassButton(onClick = { SystemIntents.openPermissionScreen(context, permission) }) {
                        Text(text = "Open ${permission.title}")
                    }
                }
            }
            Spacer(Modifier.height(LumaSpacing.md))
        }
        Spacer(Modifier.height(LumaSpacing.lg))
    }
}
