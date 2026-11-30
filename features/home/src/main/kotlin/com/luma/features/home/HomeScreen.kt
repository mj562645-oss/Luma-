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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassIconContainer
import com.luma.core.glass.GlassInfoCard
import com.luma.core.glass.GlassSearchBar
import com.luma.core.glass.GlassSectionHeader
import com.luma.core.glass.GlassSegmentedControl
import com.luma.core.glass.GlassSegmentedOption
import com.luma.core.glass.GlassSlider
import com.luma.core.glass.GlassSwitchRow
import com.luma.core.glass.GlassToolbar
import com.luma.core.glass.LocalGlassMaterial
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.GlassTokens
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.glass.capabilities.RenderingProfileRecommender

/**
 * Glass Playground — the Phase 1 demonstration screen.
 *
 * Everything on it is live: the dials write straight to DataStore and the whole screen
 * re-renders on the resulting material, so the user sees the actual material the rest
 * of Luma OS will use. Nothing here is a mock-up.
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
    onSelectProfile: (RenderingProfile) -> Unit,
    onTuningChange: (GlassTuning) -> Unit,
    modifier: Modifier = Modifier,
) {
    val material = LocalGlassMaterial.current
    var query by remember { mutableStateOf("") }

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

        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            GlassSectionHeader("Material dials")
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

        Spacer(Modifier.height(LumaSpacing.lg))

        ComponentGallery(query = query, onQueryChange = { query = it })

        Spacer(Modifier.height(LumaSpacing.xxl))
    }
}

@Composable
private fun CapabilityCard(
    device: DeviceCapabilities,
    capabilities: GlassCapabilities,
    recommendedProfile: RenderingProfile,
) {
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

@Composable
private fun ComponentGallery(query: String, onQueryChange: (String) -> Unit) {
    val material = LocalGlassMaterial.current

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        GlassSectionHeader("Components")

        GlassSearchBar(query = query, onQueryChange = onQueryChange, placeholder = "Search components")

        Spacer(Modifier.height(LumaSpacing.md))

        GlassSwitchRow(
            checked = true,
            onCheckedChange = {},
            title = "Glass switch",
            subtitle = "Every control is drawn on the same material as the surface behind it.",
        )

        Spacer(Modifier.height(LumaSpacing.sm))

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
                "edge and an adaptive tint — readable over any wallpaper.",
        )

        Spacer(Modifier.height(LumaSpacing.md))

        GlassButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
            Text(text = "Glass button", style = MaterialTheme.typography.labelLarge)
        }
    }
}
