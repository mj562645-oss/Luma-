package com.luma.features.customization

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassButton
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassChoiceGroup
import com.luma.core.glass.GlassChoiceOption
import com.luma.core.glass.GlassInfoCard
import com.luma.core.glass.GlassSectionHeader
import com.luma.core.glass.GlassSegmentedControl
import com.luma.core.glass.GlassSegmentedOption
import com.luma.core.glass.GlassSlider
import com.luma.core.glass.GlassSwitch
import com.luma.core.glass.GlassSwitchRow
import com.luma.core.glass.GlassToolbar
import com.luma.core.glass.LocalGlassMaterial
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.GlassTokens
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.permissions.PermissionId
import com.luma.core.permissions.PermissionState
import com.luma.core.preferences.AppGlassSettings
import com.luma.integrations.android.AppGlassSupport
import com.luma.integrations.android.InstalledAppInfo

private const val PROFILE_AUTO = "AUTO"

/**
 * Settings → Appearance → App Glass.
 *
 * Everything here is real and wired to DataStore: the master switch, the performance
 * profile, the material preset, the six dials, per-app exclusions and the permission
 * state that the overlay compatibility layer depends on.
 *
 * The compatibility section states plainly what the third-party layer can do. Luma can
 * draw its *own* floating controls over another app and can style apps that integrate
 * the Luma SDK; it cannot reach into another app's view hierarchy, and this screen says
 * so rather than implying otherwise.
 */
@Composable
fun AppGlassScreen(
    settings: AppGlassSettings,
    capabilities: GlassCapabilities,
    recommendedProfile: RenderingProfile,
    apps: List<InstalledAppInfo>,
    permissionStates: List<PermissionState>,
    onEnabledChange: (Boolean) -> Unit,
    onProfileOverrideChange: (RenderingProfile?) -> Unit,
    onTuningChange: (GlassTuning) -> Unit,
    onPresetChange: (GlassPreset) -> Unit,
    onExcludedChange: (packageName: String, excluded: Boolean) -> Unit,
    onOpenPermissionSettings: (PermissionId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val material = LocalGlassMaterial.current
    val tuning = settings.tuning

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LumaSpacing.lg),
    ) {
        Spacer(Modifier.height(LumaSpacing.lg))

        GlassToolbar(title = "App Glass")

        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            GlassSectionHeader("Master")
            GlassSwitchRow(
                checked = settings.enabled,
                onCheckedChange = onEnabledChange,
                title = "App Glass",
                subtitle = "Applies the Liquid Glass material across Luma and to supported " +
                    "third-party apps.",
            )
        }

        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            GlassSectionHeader("Performance profile")
            GlassSegmentedControl(
                options = buildList {
                    add(GlassSegmentedOption(id = PROFILE_AUTO, label = "Auto"))
                    RenderingProfile.entries.forEach { profile ->
                        add(
                            GlassSegmentedOption(
                                id = profile.name,
                                label = profile.name,
                                enabled = capabilities.supports(profile),
                            ),
                        )
                    }
                },
                selectedId = settings.profileOverride?.name ?: PROFILE_AUTO,
                onSelect = { option ->
                    onProfileOverrideChange(
                        if (option.id == PROFILE_AUTO) null else RenderingProfile.fromNameOrNull(option.id),
                    )
                },
            )
            Spacer(Modifier.height(LumaSpacing.sm))
            Text(
                text = if (settings.profileOverride == null) {
                    "Following the device recommendation (${recommendedProfile.name})."
                } else {
                    "Pinned to ${settings.profileOverride.name}. " +
                        "Auto would choose ${recommendedProfile.name} on this device."
                },
                style = MaterialTheme.typography.bodySmall,
                color = material.mutedContentColor,
            )
        }

        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            GlassSectionHeader("Material preset")
            GlassChoiceGroup(
                options = GlassPreset.entries.map { preset ->
                    GlassChoiceOption(id = preset.name, title = preset.label, subtitle = preset.description)
                },
                selectedId = settings.preset.name,
                onSelect = { option -> GlassPreset.fromNameOrNull(option.id)?.let(onPresetChange) },
            )
            Spacer(Modifier.height(LumaSpacing.sm))
            Text(
                text = "A preset shifts the six dials below towards a role (clearer, more frosted, " +
                    "more prominent). The dials stay yours — the preset is applied on top of them " +
                    "and clamped to the legibility range.",
                style = MaterialTheme.typography.bodySmall,
                color = material.mutedContentColor,
            )
        }

        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            GlassSectionHeader("Material dials")
            GlassSlider(
                label = "Glass intensity",
                value = tuning.intensity,
                onValueChange = { onTuningChange(tuning.copy(intensity = it)) },
            )
            GlassSlider(
                label = "Blur intensity",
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

        PermissionCard(states = permissionStates, onOpenPermissionSettings = onOpenPermissionSettings)

        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            GlassSectionHeader("Compatibility")
            GlassInfoCard(
                title = "What App Glass can and cannot do",
                body = "Luma can restyle apps that integrate the Luma SDK, and can draw its own " +
                    "floating controls over other apps. It cannot modify another app's " +
                    "internal UI, capture screen content or intercept another app's input — " +
                    "Android does not allow that, and Luma does not try.",
            )
            Spacer(Modifier.height(LumaSpacing.md))
            Text(
                text = "Per-app exclusions",
                style = MaterialTheme.typography.titleSmall,
                color = material.contentColor,
            )
            Spacer(Modifier.height(LumaSpacing.xs))
            if (apps.isEmpty()) {
                Text(
                    text = "No launchable applications found.",
                    style = MaterialTheme.typography.bodySmall,
                    color = material.mutedContentColor,
                )
            } else {
                val shown = apps.take(MAX_LISTED_APPS)
                shown.forEach { app ->
                    AppRow(
                        app = app,
                        excluded = app.packageName in settings.excludedPackages,
                        onExcludedChange = { onExcludedChange(app.packageName, it) },
                    )
                }
                if (apps.size > shown.size) {
                    Spacer(Modifier.height(LumaSpacing.sm))
                    Text(
                        text = "+${apps.size - shown.size} more applications",
                        style = MaterialTheme.typography.bodySmall,
                        color = material.mutedContentColor,
                    )
                }
            }
        }

        Spacer(Modifier.height(LumaSpacing.xxl))
    }
}

@Composable
private fun PermissionCard(
    states: List<PermissionState>,
    onOpenPermissionSettings: (PermissionId) -> Unit,
) {
    val relevant = states.filter {
        it.id == PermissionId.DISPLAY_OVER_OTHER_APPS || it.id == PermissionId.NOTIFICATION_LISTENER
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        GlassSectionHeader("Permissions")
        if (relevant.isEmpty()) {
            Text(
                text = "No optional permissions are required for App Glass.",
                style = MaterialTheme.typography.bodySmall,
                color = LocalGlassMaterial.current.mutedContentColor,
            )
        } else {
            relevant.forEach { state ->
                GlassSwitchRow(
                    checked = state.isGranted,
                    onCheckedChange = { if (!state.isGranted) onOpenPermissionSettings(state.id) },
                    title = state.id.title,
                    subtitle = state.id.rationale,
                )
            }
            Spacer(Modifier.height(LumaSpacing.sm))
            GlassButton(
                onClick = { relevant.firstOrNull { !it.isGranted }?.let { onOpenPermissionSettings(it.id) } },
                modifier = Modifier.fillMaxWidth(),
                enabled = relevant.any { !it.isGranted },
            ) {
                Text(
                    text = "Open system settings",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun AppRow(
    app: InstalledAppInfo,
    excluded: Boolean,
    onExcludedChange: (Boolean) -> Unit,
) {
    val material = LocalGlassMaterial.current
    val supportLabel = when (app.support) {
        AppGlassSupport.NATIVE_INTEGRATION -> "Native integration"
        AppGlassSupport.PARTIAL_COMPATIBILITY -> "Partial compatibility"
        AppGlassSupport.UNSUPPORTED -> "Unsupported"
    }
    val supportColor = when (app.support) {
        AppGlassSupport.NATIVE_INTEGRATION -> com.luma.core.design.LumaPalette.Success
        AppGlassSupport.PARTIAL_COMPATIBILITY -> material.accentColor
        AppGlassSupport.UNSUPPORTED -> material.mutedContentColor
    }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = LumaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LumaSpacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyMedium,
                color = material.contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = app.reason,
                style = MaterialTheme.typography.bodySmall,
                color = material.mutedContentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(LumaSpacing.xs))
        Text(
            text = supportLabel,
            style = MaterialTheme.typography.labelSmall,
            color = supportColor,
            maxLines = 1,
        )
        Spacer(Modifier.width(LumaSpacing.xs))
        // "On" means App Glass applies to this app; excluded is the off state.
        GlassSwitch(checked = !excluded, onCheckedChange = { onExcludedChange(!it) })
    }
}

private const val MAX_LISTED_APPS = 40
