package com.luma.features.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luma.core.device.DeviceCapabilities
import com.luma.core.design.LumaSpacing
import com.luma.core.design.LocalMotionProfile
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassChoiceGroup
import com.luma.core.glass.GlassChoiceOption
import com.luma.core.glass.GlassDialog
import com.luma.core.glass.GlassBottomSheet
import com.luma.core.glass.GlassIconButton
import com.luma.core.glass.GlassIconContainer
import com.luma.core.glass.GlassInfoCard
import com.luma.core.glass.GlassNotification
import com.luma.core.glass.GlassNotificationAction
import com.luma.core.glass.GlassSearchBar
import com.luma.core.glass.GlassSectionHeader
import com.luma.core.glass.GlassSegmentedControl
import com.luma.core.glass.GlassSegmentedOption
import com.luma.core.glass.GlassSlider
import com.luma.core.glass.GlassSwitchRow
import com.luma.core.glass.GlassTextButton
import com.luma.core.glass.GlassToolbar
import com.luma.core.glass.GlassWidget
import com.luma.core.glass.GlassWidgetSize
import com.luma.core.glass.GlassWidgetStat
import com.luma.core.glass.LocalGlassMaterial
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.GlassTokens
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.glass.capabilities.RenderingProfileRecommender
import com.luma.core.preferences.RenderingSchedule
import com.luma.integrations.alarms.ExactAlarmCapability
import kotlinx.coroutines.delay

private const val NOTICE_MILLIS = 5_000L

/**
 * Glass Playground — the live demonstration screen.
 *
 * Everything on it is live: the dials and presets write straight to DataStore and the
 * whole screen re-renders on the resulting material, so the user sees the actual
 * material the rest of Luma OS uses. Nothing here is a mock-up — every control performs
 * the action it names, including the ones whose only purpose is to show a component.
 *
 * It also acts as the capability readout: the profile selector disables options the
 * device cannot honestly run and explains why, instead of silently falling back.
 */
@Composable
fun HomeScreen(
    device: DeviceCapabilities,
    capabilities: GlassCapabilities,
    recommendedProfile: RenderingProfile,
    selectedProfile: RenderingProfile,
    tuning: GlassTuning,
    preset: GlassPreset,
    onSelectProfile: (RenderingProfile) -> Unit,
    onTuningChange: (GlassTuning) -> Unit,
    onPresetChange: (GlassPreset) -> Unit,
    onOpenHome: () -> Unit,
    /** Phase 6: the time-of-day profile switch; `null` hides the card on a host without it. */
    schedule: RenderingSchedule? = null,
    exactAlarms: ExactAlarmCapability = ExactAlarmCapability.INEXACT_ONLY,
    onScheduleChange: ((RenderingSchedule) -> Unit)? = null,
    onRequestExactAlarms: () -> Unit = {},
    /** Phase 6.2: the assistant card; `null` hides it on a host without an assistant connection. */
    onAskAssistant: ((String) -> Unit)? = null,
    assistantAvailability: AssistantAvailability = AssistantAvailability.NOT_INSTALLED,
    assistantReply: String? = null,
    assistantConfirmation: String? = null,
    assistantBusy: Boolean = false,
    onAssistantConfirm: () -> Unit = {},
    onAssistantCancel: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val material = LocalGlassMaterial.current
    var query by remember { mutableStateOf("") }

    var showPresetSheet by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var accentWidget by remember { mutableStateOf(true) }
    var previousPreset by remember { mutableStateOf(preset) }
    var notice by remember { mutableStateOf<GlassPreset?>(null) }
    // The body text must survive the exit transition, so it reads this rather than `notice`.
    var shownNotice by remember { mutableStateOf(preset) }

    LaunchedEffect(notice) {
        // A local read: `notice` is a remembered delegate, so it gets no smart cast.
        val shown = notice ?: return@LaunchedEffect
        shownNotice = shown
        delay(NOTICE_MILLIS)
        notice = null
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LumaSpacing.lg),
    ) {
        Spacer(Modifier.height(LumaSpacing.lg))

        GlassToolbar(
            title = "Glass Playground",
            actions = {
                GlassIconButton(
                    icon = Icons.Filled.Home,
                    contentDescription = "Open Luma Home",
                    onClick = onOpenHome,
                )
                GlassIconContainer(
                    icon = Icons.Filled.Info,
                    contentDescription = null,
                    containerSize = 40.dp,
                    iconSize = 20.dp,
                    tint = material.accentColor,
                )
            },
        )

        Spacer(Modifier.height(LumaSpacing.lg))

        CapabilityCard(device = device, capabilities = capabilities, recommendedProfile = recommendedProfile)

        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            GlassSectionHeader("Performance profile")
            GlassSegmentedControl(
                options = RenderingProfile.entries.map { profile ->
                    GlassSegmentedOption(
                        id = profile.name,
                        label = profile.name,
                        enabled = capabilities.supports(profile),
                        disabledReason = if (capabilities.supports(profile)) {
                            null
                        } else {
                            "Not supported on this device"
                        },
                    )
                },
                selectedId = selectedProfile.name,
                onSelect = { option ->
                    RenderingProfile.fromNameOrNull(option.id)?.let(onSelectProfile)
                },
            )
            Spacer(Modifier.height(LumaSpacing.sm))
            Text(
                text = RenderingProfileRecommender.explain(capabilities, selectedProfile),
                style = MaterialTheme.typography.bodySmall,
                color = material.mutedContentColor,
            )
        }

        if (schedule != null && onScheduleChange != null) {
            Spacer(Modifier.height(LumaSpacing.lg))
            ProfileScheduleCard(
                schedule = schedule,
                exactAlarms = exactAlarms,
                capabilities = capabilities,
                onChange = onScheduleChange,
                onRequestExactAlarms = onRequestExactAlarms,
            )
        }

        if (onAskAssistant != null) {
            Spacer(Modifier.height(LumaSpacing.lg))
            AskAssistantCard(
                availability = assistantAvailability,
                reply = assistantReply,
                pendingConfirmation = assistantConfirmation,
                busy = assistantBusy,
                onAsk = onAskAssistant,
                onConfirm = onAssistantConfirm,
                onCancel = onAssistantCancel,
            )
        }

        Spacer(Modifier.height(LumaSpacing.lg))

        MaterialCard(
            tuning = tuning,
            preset = preset,
            onTuningChange = onTuningChange,
            onChoosePreset = { showPresetSheet = true },
            onReset = { showResetDialog = true },
        )

        Spacer(Modifier.height(LumaSpacing.lg))

        GlassNotification(
            visible = notice != null,
            title = "Material preset",
            body = "${shownNotice.label} applied. ${shownNotice.description}",
            meta = "now",
            icon = Icons.Filled.Notifications,
            onDismiss = { notice = null },
            actions = listOf(
                GlassNotificationAction(label = "Undo") {
                    onPresetChange(previousPreset)
                    notice = null
                },
            ),
        )

        ComponentGallery(
            query = query,
            onQueryChange = { query = it },
            accentWidget = accentWidget,
            onAccentWidgetChange = { accentWidget = it },
        )

        Spacer(Modifier.height(LumaSpacing.xxl))
    }

    GlassBottomSheet(
        visible = showPresetSheet,
        onDismissRequest = { showPresetSheet = false },
    ) {
        GlassSectionHeader("Material preset", modifier = Modifier.padding(horizontal = LumaSpacing.xs))
        GlassChoiceGroup(
            options = GlassPreset.entries.map { option ->
                GlassChoiceOption(id = option.name, title = option.label, subtitle = option.description)
            },
            selectedId = preset.name,
            onSelect = { option ->
                GlassPreset.fromNameOrNull(option.id)?.let { chosen ->
                    // Only announce a real change; re-tapping the active preset is a no-op.
                    if (chosen != preset) {
                        previousPreset = preset
                        onPresetChange(chosen)
                        notice = chosen
                    }
                }
            },
        )
        Spacer(Modifier.height(LumaSpacing.sm))
        Text(
            text = "The sheet you are looking at is drawn with the material you pick — watch it change.",
            style = MaterialTheme.typography.bodySmall,
            color = material.mutedContentColor,
            modifier = Modifier.padding(horizontal = LumaSpacing.xs),
        )
    }

    GlassDialog(
        visible = showResetDialog,
        onDismissRequest = { showResetDialog = false },
        title = "Reset material dials?",
        text = "Intensity, blur, transparency, refraction, edge highlights and dynamic tint go " +
            "back to their defaults. Your preset and performance profile are kept.",
        icon = {
            GlassIconContainer(
                icon = Icons.Filled.Build,
                contentDescription = null,
                containerSize = 44.dp,
                iconSize = 22.dp,
                tint = material.accentColor,
            )
        },
        dismissButton = {
            GlassTextButton(onClick = { showResetDialog = false }) {
                Text(
                    text = "Keep my dials",
                    style = MaterialTheme.typography.labelLarge,
                    color = material.mutedContentColor,
                )
            }
        },
        confirmButton = {
            GlassButton(
                onClick = {
                    onTuningChange(GlassTuning.DEFAULT)
                    showResetDialog = false
                },
            ) {
                Text(text = "Reset", style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}

@Composable
private fun CapabilityCard(
    device: DeviceCapabilities,
    capabilities: GlassCapabilities,
    recommendedProfile: RenderingProfile,
) {
    val motion = LocalMotionProfile.current
    val motionLabel = when {
        !motion.isAnimationEnabled -> "Off — animations disabled in system settings"
        motion.scale < 1f -> "Reduced — ${if (capabilities.isPowerSaveMode) "battery saver" else "low memory"}"
        else -> "Full"
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        GlassSectionHeader("This device")
        CapabilityRow("Recommended", recommendedProfile.name)
        CapabilityRow("Android", "${device.release} · API ${device.sdkInt}")
        CapabilityRow("Hardware acceleration", if (device.isHardwareAccelerated) "Yes" else "No")
        CapabilityRow("Backdrop blur", if (capabilities.supportsBackdropBlur) "Yes" else "No — LITE rendering")
        CapabilityRow(
            "Cross-window blur",
            if (capabilities.supportsCrossWindowBlur) "Enabled" else "Not enabled",
        )
        CapabilityRow("Memory class", "${device.memoryClassMb} MB")
        CapabilityRow("Device class", device.deviceClass.name)
        CapabilityRow("Battery saver", if (device.isPowerSaveMode) "Active" else "Off")
        CapabilityRow("Motion", motionLabel)
    }
}

@Composable
private fun CapabilityRow(label: String, value: String) {
    val material = LocalGlassMaterial.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = material.mutedContentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(LumaSpacing.md))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = material.contentColor,
            maxLines = 2,
        )
    }
}

/** The preset entry point plus the six dials it offsets. */
@Composable
private fun MaterialCard(
    tuning: GlassTuning,
    preset: GlassPreset,
    onTuningChange: (GlassTuning) -> Unit,
    onChoosePreset: () -> Unit,
    onReset: () -> Unit,
) {
    val material = LocalGlassMaterial.current

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        GlassSectionHeader("Material")
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassButton(onClick = onChoosePreset, modifier = Modifier.weight(1f)) {
                Text(
                    text = "Preset · ${preset.label}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GlassButton(onClick = onReset, modifier = Modifier.weight(1f)) {
                Text(text = "Reset dials", style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(LumaSpacing.md))
        Text(
            text = "${preset.label}: ${preset.description}",
            style = MaterialTheme.typography.bodySmall,
            color = material.mutedContentColor,
        )
        Spacer(Modifier.height(LumaSpacing.sm))
        GlassSlider(
            label = "Intensity",
            value = tuning.intensity,
            onValueChange = { onTuningChange(tuning.copy(intensity = it)) },
        )
        GlassSlider(
            label = "Blur",
            value = tuning.blur,
            onValueChange = { onTuningChange(tuning.copy(blur = it)) },
        )
        GlassSlider(
            label = "Transparency",
            value = tuning.transparency / GlassTokens.MaxTransparency,
            onValueChange = { value ->
                onTuningChange(
                    tuning.copy(
                        transparency = (value * GlassTokens.MaxTransparency)
                            .coerceIn(GlassTokens.MinTransparency, GlassTokens.MaxTransparency),
                    ),
                )
            },
        )
        GlassSlider(
            label = "Refraction simulation",
            value = tuning.refraction,
            onValueChange = { onTuningChange(tuning.copy(refraction = it)) },
        )
        GlassSlider(
            label = "Edge highlights",
            value = tuning.edgeHighlights,
            onValueChange = { onTuningChange(tuning.copy(edgeHighlights = it)) },
        )
        GlassSlider(
            label = "Dynamic tint",
            value = tuning.dynamicTint,
            onValueChange = { onTuningChange(tuning.copy(dynamicTint = it)) },
        )
    }
}

@Composable
private fun ComponentGallery(
    query: String,
    onQueryChange: (String) -> Unit,
    accentWidget: Boolean,
    onAccentWidgetChange: (Boolean) -> Unit,
) {
    val material = LocalGlassMaterial.current

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        GlassSectionHeader("Components")

        GlassSearchBar(query = query, onQueryChange = onQueryChange, placeholder = "Search components")

        Spacer(Modifier.height(LumaSpacing.md))

        GlassSwitchRow(
            checked = accentWidget,
            onCheckedChange = onAccentWidgetChange,
            title = "Accent widget figures",
            subtitle = "Switches the widget below between the material accent and content colour.",
        )

        Spacer(Modifier.height(LumaSpacing.md))

        GlassWidget(
            title = "Today · Harare",
            size = GlassWidgetSize.SMALL,
            header = {
                GlassIconContainer(
                    icon = Icons.Filled.Home,
                    contentDescription = null,
                    containerSize = 32.dp,
                    iconSize = 16.dp,
                    tint = material.accentColor,
                )
            },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(LumaSpacing.xl)) {
                GlassWidgetStat(value = "24°", label = "Clear", accent = accentWidget)
                GlassWidgetStat(value = "68%", label = "Humidity", accent = accentWidget)
            }
        }

        Spacer(Modifier.height(LumaSpacing.md))

        Row(horizontalArrangement = Arrangement.spacedBy(LumaSpacing.sm)) {
            GlassIconContainer(
                icon = Icons.Filled.Home,
                contentDescription = "Home",
                containerSize = 56.dp,
                iconSize = 24.dp,
                tint = material.accentColor,
            )
            GlassIconContainer(
                icon = Icons.Filled.Search,
                contentDescription = "Search",
                containerSize = 56.dp,
                iconSize = 24.dp,
            )
            GlassIconContainer(
                icon = Icons.Filled.Notifications,
                contentDescription = "Notifications",
                containerSize = 56.dp,
                iconSize = 24.dp,
            )
        }

        Spacer(Modifier.height(LumaSpacing.md))

        GlassInfoCard(
            title = "Liquid Glass",
            body = "Translucent surfaces with real depth, a specular top highlight, a hairline " +
                "edge and an adaptive tint — readable over any wallpaper. Material changes " +
                "animate under the device's motion profile; nothing animates at idle.",
        )
    }
}
