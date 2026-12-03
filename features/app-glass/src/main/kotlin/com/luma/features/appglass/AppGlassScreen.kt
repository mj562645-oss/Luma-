package com.luma.features.appglass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import com.luma.core.design.LumaPalette
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.FlatGlassRenderer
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
import com.luma.core.glass.GlassTextButton
import com.luma.core.glass.GlassToolbar
import com.luma.core.glass.LocalGlassMaterial
import com.luma.core.glass.LocalGlassRenderer
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.GlassTokens
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.glass.layer.GlassLayerStatus
import com.luma.core.glass.layer.InstalledAppInfo
import com.luma.core.glass.layer.OverlayMaterialPolicy
import com.luma.core.glass.rememberGlassMaterial
import com.luma.core.permissions.PermissionId
import com.luma.core.permissions.PermissionState
import com.luma.core.preferences.AppGlassSettings
import com.luma.integrations.oem.OemFix
import com.luma.integrations.oem.OemLimitation
import com.luma.integrations.overlay.FloatingControlsActions
import com.luma.integrations.overlay.FloatingControlsUi
import com.luma.integrations.overlay.FloatingGlassControls

private const val PROFILE_AUTO = "AUTO"

/**
 * Settings → App Glass.
 *
 * Everything here is real and wired to DataStore and the Glass Layer: the master switch,
 * Luma's own floating controls (switch, live status, permission shortcuts and a faithful
 * preview of the exact composable the overlay window hosts), the performance profile,
 * the material preset, the six dials, and the per-app list rendered from
 * [AppGlassRegistry] — mode, exclusion and per-app preset override per app.
 *
 * The compatibility section states plainly what the third-party layer can do. Luma can
 * draw its *own* floating controls over another app and recognises apps that integrate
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
    layerStatus: GlassLayerStatus,
    onEnabledChange: (Boolean) -> Unit,
    onProfileOverrideChange: (RenderingProfile?) -> Unit,
    onTuningChange: (GlassTuning) -> Unit,
    onPresetChange: (GlassPreset) -> Unit,
    onExcludedChange: (packageName: String, excluded: Boolean) -> Unit,
    onFloatingControlsChange: (Boolean) -> Unit,
    onPerAppPresetChange: (packageName: String, preset: GlassPreset?) -> Unit,
    onOpenPermissionSettings: (PermissionId) -> Unit,
    oemLimitations: List<OemLimitation> = emptyList(),
    oemFixAvailable: (OemFix) -> Boolean = { false },
    onOpenOemFix: (OemFix) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val material = LocalGlassMaterial.current
    val tuning = settings.tuning
    val effectiveProfile = remember(settings.profileOverride, capabilities, recommendedProfile) {
        capabilities.clamp(settings.profileOverride ?: recommendedProfile)
    }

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
                subtitle = "Applies the Liquid Glass material across Luma and enables the " +
                    "floating controls below. Switching this off also takes them down.",
            )
        }

        Spacer(Modifier.height(LumaSpacing.lg))

        FloatingControlsCard(
            settings = settings,
            layerStatus = layerStatus,
            capabilities = capabilities,
            effectiveProfile = effectiveProfile,
            darkTheme = material.contentColor.luminance() > 0.5f,
            onFloatingControlsChange = onFloatingControlsChange,
            onOpenPermissionSettings = onOpenPermissionSettings,
        )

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
            // A local copy: `profileOverride` is another module's public property, so no smart cast.
            val override = settings.profileOverride
            Text(
                text = if (override == null) {
                    "Following the device recommendation (${recommendedProfile.name})."
                } else {
                    "Pinned to ${override.name}. " +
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

        CompatibilityCard(
            settings = settings,
            apps = apps,
            overlayPermissionGranted = layerStatus.overlayPermissionGranted,
            onExcludedChange = onExcludedChange,
            onPerAppPresetChange = onPerAppPresetChange,
        )

        if (oemLimitations.isNotEmpty()) {
            Spacer(Modifier.height(LumaSpacing.lg))

            OemCompatibilityCard(
                limitations = oemLimitations,
                fixAvailable = oemFixAvailable,
                onOpenFix = onOpenOemFix,
            )
        }

        Spacer(Modifier.height(LumaSpacing.xxl))
    }
}

/**
 * Luma's own floating controls: the switch, what the layer is doing right now (straight
 * from the visibility policy), the two system permissions it depends on, and a preview
 * rendered with the overlay material and renderer so it is the real thing, not a mock.
 */
@Composable
private fun FloatingControlsCard(
    settings: AppGlassSettings,
    layerStatus: GlassLayerStatus,
    capabilities: GlassCapabilities,
    effectiveProfile: RenderingProfile,
    darkTheme: Boolean,
    onFloatingControlsChange: (Boolean) -> Unit,
    onOpenPermissionSettings: (PermissionId) -> Unit,
) {
    val material = LocalGlassMaterial.current
    // The preview uses the overlay policy's dials (no blur, capped transparency) and the
    // flat renderer — exactly what the overlay window uses — never the scene backdrop.
    val previewTuning = OverlayMaterialPolicy.tuningFor(layerStatus.config, null)
    val previewMaterial = rememberGlassMaterial(
        capabilities = capabilities,
        profile = effectiveProfile,
        tuning = previewTuning,
        darkTheme = darkTheme,
    )

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        GlassSectionHeader("Floating controls")
        GlassSwitchRow(
            checked = settings.floatingControlsEnabled,
            onCheckedChange = onFloatingControlsChange,
            enabled = settings.enabled,
            title = "Show Luma's controls over other apps",
            subtitle = "A small glass bubble that expands into a panel of Luma actions. It " +
                "never changes the app underneath — Android does not allow that — and " +
                "never covers more of the screen than the controls themselves.",
        )

        if (!settings.enabled) {
            Text(
                text = "Switch App Glass on to use floating controls.",
                style = MaterialTheme.typography.bodySmall,
                color = material.mutedContentColor,
            )
        } else {
            Spacer(Modifier.height(LumaSpacing.xs))
            Text(
                text = "Status: ${layerStatus.explanation}",
                style = MaterialTheme.typography.bodySmall,
                color = material.contentColor,
            )
            if (settings.floatingControlsEnabled && !layerStatus.overlayPermissionGranted) {
                Spacer(Modifier.height(LumaSpacing.sm))
                GlassButton(
                    onClick = { onOpenPermissionSettings(PermissionId.DISPLAY_OVER_OTHER_APPS) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "Allow display over other apps", style = MaterialTheme.typography.labelLarge)
                }
            }
            if (settings.floatingControlsEnabled && !layerStatus.usageAccessGranted) {
                Spacer(Modifier.height(LumaSpacing.xs))
                GlassTextButton(
                    onClick = { onOpenPermissionSettings(PermissionId.PACKAGE_USAGE_STATS) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Allow usage access (optional — hides controls over excluded apps)",
                        style = MaterialTheme.typography.labelLarge,
                        color = material.contentColor,
                    )
                }
            }
        }

        Spacer(Modifier.height(LumaSpacing.md))
        Text(
            text = "Preview — the bubble, and the panel it opens into",
            style = MaterialTheme.typography.titleSmall,
            color = material.contentColor,
        )
        Spacer(Modifier.height(LumaSpacing.sm))
        CompositionLocalProvider(
            LocalGlassRenderer provides FlatGlassRenderer,
            LocalGlassMaterial provides previewMaterial,
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FloatingGlassControls(
                        ui = FloatingControlsUi(
                            expanded = true,
                            overAppLabel = layerStatus.foregroundApp?.label ?: "Maps",
                            tuning = previewTuning,
                            profile = effectiveProfile,
                            darkTheme = darkTheme,
                        ),
                        actions = FloatingControlsActions.Preview,
                        interactive = false,
                    )
                    Spacer(Modifier.height(LumaSpacing.sm))
                    FloatingGlassControls(
                        ui = FloatingControlsUi(
                            expanded = false,
                            tuning = previewTuning,
                            profile = effectiveProfile,
                            darkTheme = darkTheme,
                        ),
                        actions = FloatingControlsActions.Preview,
                        interactive = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    states: List<PermissionState>,
    onOpenPermissionSettings: (PermissionId) -> Unit,
) {
    val relevant = states.filter {
        it.id == PermissionId.DISPLAY_OVER_OTHER_APPS ||
            it.id == PermissionId.PACKAGE_USAGE_STATS ||
            it.id == PermissionId.NOTIFICATION_LISTENER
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

/**
 * Vendor-specific settings that get in the way of App Glass. Everything here came from
 * [OemRegistry]; the buttons only appear when the device really has the screen, and
 * opening one hands over to the OEM's own UI — Luma never flips the switch itself.
 */
@Composable
private fun OemCompatibilityCard(
    limitations: List<OemLimitation>,
    fixAvailable: (OemFix) -> Boolean,
    onOpenFix: (OemFix) -> Unit,
) {
    val material = LocalGlassMaterial.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        GlassSectionHeader("On this device")
        limitations.forEachIndexed { index, limitation ->
            GlassInfoCard(
                title = limitation.title,
                body = limitation.whatHappens,
            )
            Spacer(Modifier.height(LumaSpacing.xs))
            // The hand-written path is shown even when no vendor screen could be resolved:
            // OEMs rename these activities between versions, and the words still work.
            Text(
                text = "Affects: " + limitation.affects.joinToString { it.label } + ".\n" + limitation.fix.instruction,
                style = MaterialTheme.typography.bodySmall,
                color = material.mutedContentColor,
            )
            if (fixAvailable(limitation.fix)) {
                Spacer(Modifier.height(LumaSpacing.sm))
                GlassButton(
                    onClick = { onOpenFix(limitation.fix) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = limitation.fix.buttonLabel ?: "Open",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            if (index < limitations.lastIndex) Spacer(Modifier.height(LumaSpacing.sm))
        }
    }
}

/** The per-app list, one row per installed app, rendered from [AppGlassRegistry]. */
@Composable
private fun CompatibilityCard(
    settings: AppGlassSettings,
    apps: List<InstalledAppInfo>,
    overlayPermissionGranted: Boolean,
    onExcludedChange: (String, Boolean) -> Unit,
    onPerAppPresetChange: (String, GlassPreset?) -> Unit,
) {
    val entries = remember(apps, settings, overlayPermissionGranted) {
        AppGlassRegistry.merge(apps, settings, overlayPermissionGranted)
    }
    val summary = AppGlassRegistry.summary(entries)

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
            color = LocalGlassMaterial.current.contentColor,
        )
        Spacer(Modifier.height(LumaSpacing.xs))
        if (entries.isEmpty()) {
            Text(
                text = "No applications found.",
                style = MaterialTheme.typography.bodySmall,
                color = LocalGlassMaterial.current.mutedContentColor,
            )
        } else {
            Text(
                text = "${summary.total} apps · ${summary.native} native · ${summary.floating} floating " +
                    "controls · ${summary.excluded} excluded · ${summary.unsupported} unsupported",
                style = MaterialTheme.typography.bodySmall,
                color = LocalGlassMaterial.current.mutedContentColor,
            )
            Spacer(Modifier.height(LumaSpacing.sm))
            val shown = entries.take(MAX_LISTED_APPS)
            shown.forEach { entry ->
                AppRow(
                    entry = entry,
                    onExcludedChange = { onExcludedChange(entry.app.packageName, it) },
                    onPerAppPresetChange = { preset -> onPerAppPresetChange(entry.app.packageName, preset) },
                )
            }
            if (entries.size > shown.size) {
                Spacer(Modifier.height(LumaSpacing.sm))
                Text(
                    text = "+${entries.size - shown.size} more applications",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalGlassMaterial.current.mutedContentColor,
                )
            }
        }
    }
}

@Composable
private fun AppRow(
    entry: AppGlassEntry,
    onExcludedChange: (Boolean) -> Unit,
    onPerAppPresetChange: (GlassPreset?) -> Unit,
) {
    val material = LocalGlassMaterial.current
    val chipColor = when (entry.mode) {
        AppGlassMode.NATIVE -> LumaPalette.Success
        AppGlassMode.FLOATING_CONTROLS -> material.accentColor
        AppGlassMode.NEEDS_OVERLAY_PERMISSION -> LumaPalette.Warning
        AppGlassMode.FLOATING_CONTROLS_OFF,
        AppGlassMode.EXCLUDED,
        AppGlassMode.UNSUPPORTED,
        -> material.mutedContentColor
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = LumaSpacing.xs),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LumaSpacing.md),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = entry.app.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = material.contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = entry.mode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = material.mutedContentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(LumaSpacing.xs))
            Text(
                text = entry.mode.label,
                style = MaterialTheme.typography.labelSmall,
                color = chipColor,
                maxLines = 1,
            )
            Spacer(Modifier.width(LumaSpacing.xs))
            if (entry.canExclude) {
                // "On" means floating controls may appear over this app; excluded is the off state.
                GlassSwitch(checked = entry.mode != AppGlassMode.EXCLUDED, onCheckedChange = { onExcludedChange(!it) })
            }
        }
        val override = entry.presetOverride
        if (override != null && entry.canExclude) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Over this app: ${override.label} preset",
                    style = MaterialTheme.typography.labelSmall,
                    color = material.mutedContentColor,
                )
                GlassTextButton(onClick = { onPerAppPresetChange(null) }) {
                    Text(text = "Clear", style = MaterialTheme.typography.labelSmall, color = material.accentColor)
                }
            }
        }
    }
}

private const val MAX_LISTED_APPS = 40
