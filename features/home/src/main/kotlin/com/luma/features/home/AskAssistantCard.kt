package com.luma.features.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassDialog
import com.luma.core.glass.GlassSectionHeader
import com.luma.core.glass.GlassSearchBar
import com.luma.core.glass.LocalGlassMaterial

/** What the Playground needs to know about the assistant APK; the app maps its connection state onto this. */
enum class AssistantAvailability(val note: String) {
    NOT_INSTALLED("Luma Assistant is not installed, or is not signed to pair with this build. Nothing is sent anywhere."),
    CONNECTING("Connecting to Luma Assistant…"),
    READY("Runs on this device through Luma Assistant. Nothing is sent anywhere."),
    VERSION_MISMATCH("Luma Assistant speaks a different contract version; update it."),
    ERROR("Luma Assistant is unavailable right now."),
}

/**
 * Ask the separate Luma Assistant APK with a typed command. Honest about the two ways it
 * cannot work: the APK missing/unpaired, and a command the assistant refuses — both are
 * shown as the reply, never as success. A sensitive reply (a call) asks the user here,
 * and only a confirmation re-sends the request with the confirmation flag.
 */
@Composable
fun AskAssistantCard(
    availability: AssistantAvailability,
    reply: String?,
    pendingConfirmation: String?,
    busy: Boolean,
    onAsk: (String) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val material = LocalGlassMaterial.current
    var query by rememberSaveable { mutableStateOf("") }

    // Keep the input field honest while the assistant is unavailable.
    LaunchedEffect(availability) { if (availability != AssistantAvailability.READY) query = "" }

    GlassCard(modifier = modifier.fillMaxWidth()) {
        GlassSectionHeader("Ask Luma Assistant")
        Text(
            text = availability.note,
            style = MaterialTheme.typography.bodySmall,
            color = material.mutedContentColor,
        )
        Spacer(Modifier.height(LumaSpacing.sm))
        val ready = availability == AssistantAvailability.READY
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GlassSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = if (ready) "flashlight off · alarm 7:30 · open WhatsApp" else "Assistant unavailable",
                enabled = ready && !busy,
                onSearch = { if (query.isNotBlank()) onAsk(query.trim()) },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.padding(LumaSpacing.xs))
            GlassButton(
                onClick = { if (query.isNotBlank()) onAsk(query.trim()) },
                enabled = ready && !busy && query.isNotBlank(),
            ) { Text(if (busy) "…" else "Ask") }
        }
        reply?.let {
            Spacer(Modifier.height(LumaSpacing.sm))
            Text(text = it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(LumaSpacing.xs))
        }
    }

    pendingConfirmation?.let { question ->
        GlassDialog(
            visible = true,
            onDismissRequest = onCancel,
            title = "Luma Assistant asks",
            text = "$question — continue?",
            confirmButton = { GlassButton(onClick = onConfirm) { Text("Confirm") } },
            dismissButton = { GlassButton(onClick = onCancel) { Text("Cancel") } },
        )
    }
}
