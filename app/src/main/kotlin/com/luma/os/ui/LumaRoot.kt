package com.luma.os.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Settings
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
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.luma.features.lockscreen.LockScreenScreen
import com.luma.features.appglass.AppGlassScreen
import com.luma.features.home.HomeScreen
import com.luma.features.onboarding.OnboardingScreen
import com.luma.core.glass.layer.InstalledAppInfo
import com.luma.integrations.android.ScreenLock
import com.luma.integrations.android.SystemIntents
import com.luma.integrations.android.securitySettingsIntent
import com.luma.os.BuildConfig
import com.luma.core.common.log.LumaLog
import com.luma.os.LumaGraph
import com.luma.os.ModuleInventory
import com.luma.os.assistant.AssistantConnectionStatus
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private enum class Destination {
    HOME, APP_GLASS, ABOUT, SETTINGS, GESTURES, KEYBOARD, LOCK_SCREEN;

    companion object {
        /** The tab an in-app settings destination opens; `null` for activities and sheets. */
        fun forSettings(destination: SettingsDestination): Destination? = when (destination) {
            SettingsDestination.APP_GLASS -> APP_GLASS
            SettingsDestination.ABOUT -> ABOUT
            SettingsDestination.GESTURES -> GESTURES
            SettingsDestination.KEYBOARD -> KEYBOARD
            SettingsDestination.LUMA_SETTINGS -> SETTINGS
            SettingsDestination.LOCK_SCREEN -> LOCK_SCREEN
            else -> null
        }
    }
}

/** The hub's rows: every Phase 5 surface, with the truth about each one. */
private fun settingsEntries(): List<SettingsEntry> = listOf(
    SettingsEntry(SettingsDestination.LUMA_HOME, "Luma Home", "Luma's launcher: app grid, dock, drawer, wallpaper and default-Home settings"),
    SettingsEntry(
        SettingsDestination.CONTROL_CENTER,
        "Control Center",
        "Tiles, brightness and media volume on Luma's own screens",
        caveat = "Android keeps the system quick settings; Luma toggles only what an app may toggle.",
    ),
    SettingsEntry(
        SettingsDestination.NOTIFICATIONS,
        "Notifications",
        "Glass notification cards, grouped by app, with per-app preferences",
        caveat = "Needs notification access; Luma reads only what the system shows in the shade.",
    ),
    SettingsEntry(
        SettingsDestination.AMBIENT,
        "Ambient clock",
        "A low-power clock screen for a device on a desk or charging",
        caveat = "Android does not let an app draw with the screen off; this is not an always-on display.",
    ),
    SettingsEntry(SettingsDestination.GESTURES, "Gestures", "What a swipe down or double-tap on Luma's Home does"),
    SettingsEntry(
        SettingsDestination.LOCK_SCREEN,
        "Lock screen",
        "Lock now (device admin), the Ambient clock over the lock screen, and whether a screen lock is set",
        caveat = "No app can replace Android's lock screen; Luma offers what Android allows and says so.",
    ),
    SettingsEntry(
        SettingsDestination.KEYBOARD,
        "Keyboard",
        "Luma Keyboard: height, key feedback, learned-word suggestions, clipboard",
        caveat = "Android binds a keyboard only after you enable it in system settings; Luma does not switch it for you.",
    ),
)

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
fun LumaRoot(initialDestination: SettingsDestination? = null) {
    val capabilities = LumaGraph.glassCapabilities
    // Phase 7: vendor limitations and the one settings screen each fix opens, resolved once
    // (PackageManager lookups) for the lifetime of this root.
    val device = LumaGraph.device
    val repository = LumaGraph.settings
    val scope = rememberCoroutineScope()

    val recommendedProfile = remember(capabilities) {
        RenderingProfileRecommender.recommend(capabilities)
    }

    val settingsFlow = remember(repository) { repository.settings.map { it as LumaSettings? } }
    val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = null)
    val current = settings

    val darkTheme = when (current?.appearance?.themeMode ?: ThemeMode.SYSTEM) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val assistant = LumaGraph.assistant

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
                        initialDestination = initialDestination,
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
    initialDestination: SettingsDestination?,
) {
    val destination = rememberSaveable { mutableStateOf(Destination.HOME) }
    var selected by destination
    LaunchedEffect(initialDestination) {
        initialDestination?.let(Destination::forSettings)?.let { selected = it }
    }
    val scope = rememberCoroutineScope()
    val repository = LumaGraph.settings
    val oemSnapshot = remember { LumaGraph.oemGuidance.snapshot() }

    // Exact-alarm access and the assistant conversation belong to the shell: only it shows them.
    // Whether exact alarms are allowed can only change in system Settings, so it is
    // re-read whenever Luma comes back to the front rather than observed.
    var exactAlarms by remember { mutableStateOf(LumaGraph.exactAlarms.capability()) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) exactAlarms = LumaGraph.exactAlarms.capability()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var assistantReply by remember { mutableStateOf<String?>(null) }
    var assistantConfirmation by remember { mutableStateOf<String?>(null) }
    var assistantBusy by remember { mutableStateOf(false) }
    var assistantPending by remember { mutableStateOf<String?>(null) }
    val askAssistant: (String, Boolean) -> Unit = { text, confirmed ->
        scope.launch {
            assistantBusy = true
            val response = LumaGraph.askAssistant(text, confirmed)
            assistantBusy = false
            when {
                response == null -> {
                    assistantReply = "Luma Assistant did not answer. Is it installed and paired with this build?"
                    assistantConfirmation = null
                }
                response.status == com.luma.assistant.contract.AssistantStatus.OK -> {
                    assistantReply = response.message ?: "Done"
                    assistantConfirmation = null
                }
                response.status == com.luma.assistant.contract.AssistantStatus.REQUIRES_CONFIRMATION -> {
                    assistantPending = text
                    assistantConfirmation = response.message ?: "Continue?"
                }
                else -> {
                    assistantReply = response.message ?: "Luma Assistant could not do that."
                    assistantConfirmation = null
                }
            }
        }
    }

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
    // Special accesses (overlay, usage, device admin…) change only in system Settings; the
    // list is re-read whenever Luma comes back to the front while this tab is selected.
    DisposableEffect(lifecycleOwner, selected) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && selected == Destination.APP_GLASS) {
                permissionStates = LumaGraph.permissions.checkAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
                    schedule = settings?.schedule ?: com.luma.core.preferences.RenderingSchedule(),
                    exactAlarms = exactAlarms,
                    onScheduleChange = { next -> scope.launch { repository.updateSchedule { next } } },
                    onRequestExactAlarms = {
                        LumaGraph.exactAlarms.requestAccess().onFailure { LumaLog.w("LumaRoot", "Exact-alarm settings unavailable: ${it.message}") }
                    },
                    onAskAssistant = { text ->
                        assistantReply = null
                        assistantConfirmation = null
                        askAssistant(text, false)
                    },
                    assistantAvailability = assistantAvailability(assistantStatus),
                    assistantReply = assistantReply,
                    assistantConfirmation = assistantConfirmation,
                    assistantBusy = assistantBusy,
                    onAssistantConfirm = { assistantConfirmation = null; assistantPending?.let { askAssistant(it, true) } },
                    onAssistantCancel = { assistantConfirmation = null; assistantPending = null },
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
                    oemLimitations = oemSnapshot.limitations,
                    oemFixAvailable = oemSnapshot::hasFix,
                    onOpenOemFix = { fix ->
                        oemSnapshot.targets[fix]?.let { target ->
                            LumaGraph.oemGuidance.open(target).onFailure { LumaLog.w("LumaRoot", "OEM settings screen unavailable: ${it.message}") }
                        }
                    },
                )

                Destination.SETTINGS -> LumaSettingsScreen(
                    entries = settingsEntries(),
                    onOpen = { destination ->
                        val tab = Destination.forSettings(destination)
                        if (tab != null) selected = tab else LumaGraph.inAppRouter.open(destination)
                    },
                    onBack = { selected = Destination.HOME },
                )

                Destination.LOCK_SCREEN -> {
                    val lockScreen: com.luma.features.lockscreen.LockScreenViewModel = viewModel(
                        factory = LumaGraph.lockScreenViewModelFactory(),
                    )
                    val lockState by lockScreen.state.collectAsStateWithLifecycle()
                    val screenLock: ScreenLock = LumaGraph.screenLock
                    // Both system screens are launched for a result so the device is re-read on return —
                    // "granted" is never assumed from the user having been there.
                    val adminLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                        lockScreen.refresh()
                        if (!screenLock.canLockNow()) lockScreen.notify("Device admin was not granted — Lock now stays unavailable")
                    }
                    val securityLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                        lockScreen.refresh()
                    }
                    LaunchedEffect(Unit) { lockScreen.refresh() }
                    LockScreenScreen(
                        state = lockState,
                        onToggleShowOverLock = { lockScreen.setShowOverLock(!lockState.showOverLock) },
                        onOpenSecuritySettings = {
                            val intent = securitySettingsIntent(LumaGraph.appContext)
                            if (intent == null) {
                                lockScreen.notify("This device has no security settings screen")
                            } else {
                                securityLauncher.launch(intent)
                            }
                        },
                        onActivateDeviceAdmin = {
                            val intent = screenLock.adminSetupIntent()
                            if (intent == null) {
                                lockScreen.notify("This device has no device admin screen")
                            } else {
                                adminLauncher.launch(intent)
                            }
                        },
                        onBack = { selected = Destination.SETTINGS },
                    )
                    NoticeHost(text = lockState.notice, onConsume = lockScreen::consumeNotice)
                }

                Destination.GESTURES -> {
                    val gestures: com.luma.features.gestures.GesturesViewModel = viewModel(
                        factory = LumaGraph.gesturesViewModelFactory(),
                    )
                    val gestureState by gestures.state.collectAsStateWithLifecycle()
                    LaunchedEffect(Unit) { gestures.refreshPermissions() }
                    com.luma.features.gestures.GesturesScreen(
                        state = gestureState,
                        onBind = gestures::bind,
                        onBack = { selected = Destination.SETTINGS },
                    )
                }

                Destination.KEYBOARD -> com.luma.features.keyboard.KeyboardSettingsScreen(
                    source = LumaGraph.keyboardSettings,
                    onBack = { selected = Destination.SETTINGS },
                )

                Destination.ABOUT -> AboutScreen(
                    appVersion = BuildConfig.VERSION_NAME,
                    contractVersion = com.luma.assistant.contract.AssistantContract.VERSION,
                    modules = ModuleInventory.modules,
                    extraRows = listOf(
                        "Luma Assistant" to assistantLabel(assistantStatus),
                        "Device" to "${oemSnapshot.profile.displayName} · Android ${LumaGraph.oemGuidance.androidVersion()}",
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
                    id = Destination.SETTINGS.name,
                    label = "Settings",
                    icon = Icons.Filled.Settings,
                    selected = selected == Destination.SETTINGS,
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

private fun assistantAvailability(status: AssistantConnectionStatus): com.luma.features.home.AssistantAvailability = when (status) {
    AssistantConnectionStatus.CONNECTED -> com.luma.features.home.AssistantAvailability.READY
    AssistantConnectionStatus.CONNECTING -> com.luma.features.home.AssistantAvailability.CONNECTING
    AssistantConnectionStatus.VERSION_MISMATCH -> com.luma.features.home.AssistantAvailability.VERSION_MISMATCH
    AssistantConnectionStatus.ERROR -> com.luma.features.home.AssistantAvailability.ERROR
    AssistantConnectionStatus.NOT_INSTALLED -> com.luma.features.home.AssistantAvailability.NOT_INSTALLED
}

private fun assistantLabel(status: AssistantConnectionStatus): String = when (status) {
    AssistantConnectionStatus.NOT_INSTALLED -> "Not installed"
    AssistantConnectionStatus.CONNECTING -> "Connecting"
    AssistantConnectionStatus.CONNECTED -> "Connected"
    AssistantConnectionStatus.VERSION_MISMATCH -> "Contract version mismatch"
    AssistantConnectionStatus.ERROR -> "Unavailable"
}
