package com.luma.os.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luma.core.actions.SettingsDestination
import com.luma.core.design.AuroraBackdrop
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassNavigationItem
import com.luma.core.glass.GlassNavigationBar
import com.luma.core.glass.GlassRenderer
import com.luma.core.glass.GlassScene
import com.luma.core.glass.LocalGlassRenderer
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.glass.capabilities.RenderingProfileRecommender
import com.luma.core.glass.renderer.rememberLumaGlassRenderer
import com.luma.core.permissions.PermissionState
import com.luma.core.preferences.LumaSettings
import com.luma.core.preferences.ThemeMode
import com.luma.core.theme.LumaTheme
import com.luma.features.customization.AboutScreen
import com.luma.features.appglass.AppGlassScreen
import com.luma.features.home.HomeScreen
import com.luma.features.onboarding.OnboardingScreen
import com.luma.core.glass.layer.InstalledAppInfo
import com.luma.integrations.android.SystemIntents
import com.luma.os.BuildConfig
import com.luma.os.LumaGraph
import com.luma.os.ModuleInventory
import com.luma.os.assistant.AssistantConnection
import com.luma.os.assistant.AssistantConnectionStatus
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private enum class Destination { HOME, APP_GLASS, ABOUT }

/**
 * Root of the Luma OS UI.
 *
 * Responsibilities, in order:
 *  1. resolve the settings document (nullable until DataStore has answered, so nothing
 *     is ever drawn from assumed defaults);
 *  2. resolve the effective profile by clamping the stored choice against the device's
 *     real capabilities;
 *  3. install the renderer and the glass scene every screen renders inside — the scene
 *     animates material changes and provides the motion profile every component reads;
 *  4. route between onboarding and the main shell.
 */
@Composable
fun LumaRoot() {
    val capabilities = LumaGraph.glassCapabilities
    val device = LumaGraph.device
    val repository = LumaGraph.settings
    val scope = rememberCoroutineScope()

    val recommendedProfile = remember(capabilities) {
        RenderingProfileRecommender.recommend(capabilities)
    }

    val settings by repository.settings
        .map { it as LumaSettings? }
        .collectAsStateWithLifecycle(initialValue = null)
    val current = settings

    val darkTheme = when (current?.appearance?.themeMode ?: ThemeMode.SYSTEM) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val assistant = remember { AssistantConnection(LumaGraph.appContext) }
    DisposableEffect(assistant) {
        assistant.connect()
        onDispose { assistant.disconnect() }
    }
    val assistantStatus by assistant.status.collectAsStateWithLifecycle()

    LumaTheme(
        darkTheme = darkTheme,
        dynamicColor = current?.appearance?.dynamicColor ?: true,
    ) {
        val renderer: GlassRenderer = rememberLumaGlassRenderer(capabilities)

        CompositionLocalProvider(LocalGlassRenderer provides renderer) {
            GlassScene(
                capabilities = capabilities,
                profile = effectiveProfile(current, capabilities, recommendedProfile),
                tuning = effectiveTuning(current),
                darkTheme = darkTheme,
                backdrop = { backdropModifier -> AuroraBackdrop(backdropModifier, darkTheme = darkTheme) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    // DataStore has not answered yet. The backdrop is already on screen, so
                    // rendering nothing avoids a flash of default-then-real settings.
                    current == null -> Unit

                    !current.onboarding.completed -> OnboardingScreen(
                        device = device,
                        capabilities = capabilities,
                        recommendedProfile = recommendedProfile,
                        onComplete = { scope.launch { repository.setOnboardingCompleted(true) } },
                    )

                    else -> MainShell(
                        settings = current,
                        capabilities = capabilities,
                        recommendedProfile = recommendedProfile,
                        assistantStatus = assistantStatus,
                    )
                }
            }
        }
    }
}

/** The profile actually used, after clamping the stored override to real capabilities. */
private fun effectiveProfile(
    settings: LumaSettings?,
    capabilities: GlassCapabilities,
    recommended: RenderingProfile,
): RenderingProfile {
    val override = settings?.appGlass?.profileOverride ?: return recommended
    return capabilities.clamp(override)
}

/** The dials actually used. A disabled App Glass renders flat. */
private fun effectiveTuning(settings: LumaSettings?): GlassTuning =
    if (settings?.appGlass?.enabled == false) {
        GlassTuning.DISABLED
    } else {
        settings?.appGlass?.tuning ?: GlassTuning.DEFAULT
    }

@Composable
private fun MainShell(
    settings: LumaSettings,
    capabilities: GlassCapabilities,
    recommendedProfile: RenderingProfile,
    assistantStatus: AssistantConnectionStatus,
) {
    val destination = rememberSaveable { mutableStateOf(Destination.HOME) }
    var selected by destination
    val scope = rememberCoroutineScope()
    val repository = LumaGraph.settings

    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var permissionStates by remember { mutableStateOf<List<PermissionState>>(emptyList()) }
    // Live Glass Layer state (decision, permissions, foreground app) from the coordinator.
    val layerStatus by LumaGraph.glassLayer.status.collectAsStateWithLifecycle()

    LaunchedEffect(selected) {
        if (selected == Destination.APP_GLASS) {
            apps = LumaGraph.appCompatibility.scan()
            permissionStates = LumaGraph.permissions.checkAll()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (selected) {
                Destination.HOME -> HomeScreen(
                    device = LumaGraph.device,
                    capabilities = capabilities,
                    recommendedProfile = recommendedProfile,
                    selectedProfile = effectiveProfile(settings, capabilities, recommendedProfile),
                    tuning = settings.appGlass.tuning,
                    preset = settings.appGlass.preset,
                    onSelectProfile = { profile -> scope.launch { repository.setProfileOverride(profile) } },
                    onTuningChange = { tuning -> scope.launch { repository.setTuning(tuning) } },
                    onPresetChange = { preset -> scope.launch { repository.setPreset(preset) } },
                    onOpenHome = { SystemIntents.launch(LumaGraph.appContext, SettingsDestination.LUMA_HOME) },
                )

                Destination.APP_GLASS -> AppGlassScreen(
                    settings = settings.appGlass,
                    capabilities = capabilities,
                    recommendedProfile = recommendedProfile,
                    apps = apps,
                    permissionStates = permissionStates,
                    layerStatus = layerStatus,
                    onEnabledChange = { enabled -> scope.launch { repository.setAppGlassEnabled(enabled) } },
                    onFloatingControlsChange = { enabled ->
                        scope.launch { repository.setFloatingControlsEnabled(enabled) }
                    },
                    onPerAppPresetChange = { packageName, preset ->
                        scope.launch { repository.setPerAppPreset(packageName, preset) }
                    },
                    onProfileOverrideChange = { profile ->
                        scope.launch { repository.setProfileOverride(profile) }
                    },
                    onTuningChange = { tuning -> scope.launch { repository.setTuning(tuning) } },
                    onPresetChange = { preset -> scope.launch { repository.setPreset(preset) } },
                    onExcludedChange = { packageName, excluded ->
                        scope.launch {
                            val next = settings.appGlass.excludedPackages.toMutableSet()
                            if (excluded) next += packageName else next -= packageName
                            repository.setExcludedPackages(next)
                        }
                    },
                    onOpenPermissionSettings = { permissionId ->
                        // Where Android forbids the operation, Luma opens the real system
                        // screen that can grant it — and says so if none exists.
                        SystemIntents.openPermissionScreen(LumaGraph.appContext, permissionId)
                    },
                )

                Destination.ABOUT -> AboutScreen(
                    appVersion = BuildConfig.VERSION_NAME,
                    contractVersion = com.luma.assistant.contract.AssistantContract.VERSION,
                    modules = ModuleInventory.modules,
                    extraRows = listOf(
                        "Luma Assistant" to assistantLabel(assistantStatus),
                        "OEM profile" to LumaGraph.oem.manufacturer,
                    ),
                )
            }
        }

        GlassNavigationBar(
            items = listOf(
                GlassNavigationItem(
                    id = Destination.HOME.name,
                    label = "Playground",
                    icon = Icons.Filled.Home,
                    selected = selected == Destination.HOME,
                ),
                GlassNavigationItem(
                    id = Destination.APP_GLASS.name,
                    label = "App Glass",
                    icon = Icons.Filled.Build,
                    selected = selected == Destination.APP_GLASS,
                ),
                GlassNavigationItem(
                    id = Destination.ABOUT.name,
                    label = "About",
                    icon = Icons.Filled.Info,
                    selected = selected == Destination.ABOUT,
                ),
            ),
            onSelect = { item ->
                Destination.entries.firstOrNull { it.name == item.id }?.let { selected = it }
            },
            modifier = Modifier
                .padding(horizontal = LumaSpacing.lg, vertical = LumaSpacing.sm)
                .navigationBarsPadding(),
        )
    }
}

private fun assistantLabel(status: AssistantConnectionStatus): String = when (status) {
    AssistantConnectionStatus.NOT_INSTALLED -> "Not installed"
    AssistantConnectionStatus.CONNECTING -> "Connecting"
    AssistantConnectionStatus.CONNECTED -> "Connected"
    AssistantConnectionStatus.VERSION_MISMATCH -> "Contract version mismatch"
    AssistantConnectionStatus.ERROR -> "Unavailable"
}
