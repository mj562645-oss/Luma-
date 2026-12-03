package com.luma.integrations.overlay

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.luma.core.common.coroutines.DefaultDispatcherProvider
import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.common.log.LumaLog
import com.luma.core.design.LocalMotionProfile
import com.luma.core.design.rememberMotionProfile
import com.luma.core.glass.FlatGlassRenderer
import com.luma.core.glass.LocalGlassMaterial
import com.luma.core.glass.LocalGlassRenderer
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.RenderingProfileRecommender
import com.luma.core.glass.rememberGlassMaterial
import com.luma.core.glass.layer.ForegroundApp
import com.luma.core.glass.layer.ForegroundAppTracker
import com.luma.core.glass.layer.GlassLayerController
import com.luma.core.glass.layer.GlassLayerStatus
import com.luma.core.glass.layer.OverlayConfig
import com.luma.core.glass.layer.OverlayDecision
import com.luma.core.glass.layer.OverlayMaterialPolicy
import com.luma.core.glass.layer.OverlayPollingPolicy
import com.luma.core.glass.layer.OverlayVisibilityPolicy
import com.luma.core.permissions.PermissionChecker
import com.luma.core.permissions.PermissionId
import com.luma.core.preferences.LumaSettings
import com.luma.core.preferences.LumaSettingsRepository
import com.luma.core.preferences.ThemeMode
import com.luma.core.theme.LumaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The Glass Layer's orchestrator — the implementation behind [GlassLayerController].
 *
 * Inputs: the settings document, two live permission checks, "is Luma in front?" from
 * the activity lifecycle, and — only when it can change the outcome — a polled foreground
 * app. Every input change goes through [OverlayVisibilityPolicy]; a `Show` puts the
 * window up with the [OverlayMaterialPolicy] material, anything else takes it down.
 * Nothing here renders when the controls are hidden and nothing polls unless
 * [OverlayPollingPolicy] says the answer could matter.
 *
 * The window can only exist while the user has switched floating controls on *and*
 * Android has granted "Display over other apps"; both are re-read on every evaluation,
 * so revoking either takes the bubble down on the next event rather than being noticed
 * never. All methods run on the main thread (the [scope] is a main-thread scope).
 */
class GlassLayerCoordinator(
    context: Context,
    private val settings: LumaSettingsRepository,
    private val permissions: PermissionChecker,
    private val foregroundApps: ForegroundAppTracker,
    private val capabilities: GlassCapabilities,
    private val hiddenPackages: () -> Set<String>,
    private val scope: CoroutineScope,
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider,
    private val window: FloatingControlsWindow = FloatingControlsWindow(context),
) : GlassLayerController {

    private val appContext: Context = context.applicationContext
    private val application: Application = appContext as Application

    private val _status = MutableStateFlow(GlassLayerStatus())
    override val status: StateFlow<GlassLayerStatus> = _status.asStateFlow()

    private val _ui = MutableStateFlow(FloatingControlsUi())
    private val ui: StateFlow<FloatingControlsUi> = _ui.asStateFlow()

    private var document: LumaSettings = LumaSettings()
    private var config: OverlayConfig = OverlayConfig()
    private var hidden: Set<String> = emptySet()
    private var lumaInForeground: Boolean = false
    private var foregroundApp: ForegroundApp? = null
    private var expanded: Boolean = false

    private var job: Job? = null
    private var foregroundDebounce: Job? = null
    private var startedActivities: Int = 0
    private val wake = Channel<Unit>(Channel.CONFLATED)

    private val actions = FloatingControlsActions(
        onToggleExpand = {
            expanded = !expanded
            window.setExpanded(expanded)
            evaluate()
        },
        onDismiss = {
            expanded = false
            window.setExpanded(false)
            evaluate()
        },
        onDragBy = { dx, dy -> window.moveBy(dx, dy) },
        onDragEnd = { window.snapToEdge() },
        onOpenLuma = { openLuma() },
        onHideOverThisApp = { hideOverCurrentApp() },
        onToggleProminentHere = { toggleProminentHere() },
        onTurnOff = { scope.launch { settings.setFloatingControlsEnabled(false) } },
    )

    private val content: @Composable () -> Unit = {
        val state by ui.collectAsState()
        val material = rememberGlassMaterial(
            capabilities = capabilities,
            profile = state.profile,
            tuning = state.tuning,
            darkTheme = state.darkTheme,
        )
        val motion = rememberMotionProfile(
            isLowRamDevice = capabilities.isLowRamDevice,
            isPowerSaveMode = capabilities.isPowerSaveMode,
        )
        LumaTheme(darkTheme = state.darkTheme, dynamicColor = state.dynamicColor) {
            CompositionLocalProvider(
                // FlatGlassRenderer on purpose: the overlay never samples a backdrop, not
                // even in principle — there is nothing it is allowed to sample.
                LocalGlassRenderer provides FlatGlassRenderer,
                LocalGlassMaterial provides material,
                LocalMotionProfile provides motion,
            ) {
                FloatingGlassControls(ui = state, actions = actions)
            }
        }
    }

    override fun start() {
        if (job != null) return
        application.registerActivityLifecycleCallbacks(activityCallbacks)
        job = scope.launch {
            // PackageManager lookups (launchers, keyboards), kept off the main thread.
            hidden = withContext(dispatchers.io) { hiddenPackages() }
            launch {
                settings.settings.collectLatest { next ->
                    document = next
                    config = configFor(next)
                    evaluate()
                }
            }
            launch { pollLoop() }
        }
    }

    override fun stop() {
        job?.cancel()
        job = null
        foregroundDebounce?.cancel()
        application.unregisterActivityLifecycleCallbacks(activityCallbacks)
        expanded = false
        window.hide()
    }

    override fun onLumaForegroundChanged(inForeground: Boolean) {
        if (lumaInForeground == inForeground) return
        lumaInForeground = inForeground
        if (inForeground) {
            evaluate()
        } else {
            // The last known foreground app (Luma) is no longer true; learn the real one
            // before the bubble comes up when knowing it can change the decision.
            scope.launch { refreshForegroundAndEvaluate() }
        }
    }

    private suspend fun pollLoop() {
        while (scope.isActive) {
            val interval = OverlayPollingPolicy.intervalMs(
                decision = _status.value.decision,
                needsForeground = needsForegroundApp(),
                usageAccessGranted = config.usageAccessGranted,
                powerSave = isPowerSaveMode(),
            )
            if (interval <= 0L) {
                wake.receive()
                continue
            }
            foregroundApp = if (config.usageAccessGranted) foregroundApps.foregroundApp() else null
            // No wake signal for our own poll: the loop must wait the full interval.
            evaluate(signalWake = false)
            // Wake early if anything else changes while waiting.
            withTimeoutOrNull(interval) { wake.receive() }
        }
    }

    private suspend fun refreshForegroundAndEvaluate() {
        foregroundApp = if (config.usageAccessGranted) foregroundApps.foregroundApp() else null
        evaluate()
    }

    private fun evaluate(signalWake: Boolean = true) {
        // Permissions are re-read on every evaluation: they are two cheap AppOps checks,
        // and the user can grant or revoke them in system Settings without touching
        // Luma's own settings document.
        config = config.copy(
            overlayPermissionGranted = permissions.check(PermissionId.DISPLAY_OVER_OTHER_APPS).isGranted,
            usageAccessGranted = permissions.check(PermissionId.PACKAGE_USAGE_STATS).isGranted,
        )
        val decision = OverlayVisibilityPolicy.decide(config, lumaInForeground, foregroundApp?.packageName)
        _status.value = GlassLayerStatus(config = config, decision = decision, foregroundApp = foregroundApp)

        when (decision) {
            is OverlayDecision.Show -> {
                val over = decision.overPackage
                _ui.value = FloatingControlsUi(
                    expanded = expanded,
                    overAppLabel = over?.let { pkg -> foregroundApp?.takeIf { it.packageName == pkg }?.label ?: pkg },
                    prominentHere = over != null && config.perAppPresets[over] == GlassPreset.PROMINENT,
                    tuning = OverlayMaterialPolicy.tuningFor(config, over),
                    profile = effectiveProfile(),
                    darkTheme = isDarkTheme(),
                    dynamicColor = document.appearance.dynamicColor,
                )
                if (!window.show(content)) {
                    LumaLog.w(TAG, "Floating controls could not be shown; they will retry on the next change")
                }
            }

            is OverlayDecision.Hide -> {
                expanded = false
                window.hide()
            }
        }
        if (signalWake) wake.trySend(Unit)
    }

    private fun configFor(next: LumaSettings): OverlayConfig {
        val appGlass = next.appGlass
        return OverlayConfig(
            // The App Glass master switch is the umbrella: with it off nothing of the
            // Glass Layer draws, floating controls included.
            enabled = appGlass.enabled && appGlass.floatingControlsEnabled,
            tuning = appGlass.tuning,
            preset = appGlass.preset,
            perAppPresets = appGlass.perAppPresets,
            excludedPackages = appGlass.excludedPackages,
            hiddenPackages = hidden,
            // Permission flags are filled in by evaluate(), which re-reads them every time.
        )
    }

    private fun needsForegroundApp(): Boolean =
        config.excludedPackages.isNotEmpty() || config.perAppPresets.isNotEmpty() || expanded

    private fun effectiveProfile() =
        capabilities.clamp(document.appGlass.profileOverride ?: RenderingProfileRecommender.recommend(capabilities))

    private fun isDarkTheme(): Boolean = when (document.appearance.themeMode) {
        ThemeMode.SYSTEM -> isSystemDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    private fun isSystemDarkTheme(): Boolean =
        (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun isPowerSaveMode(): Boolean =
        appContext.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true

    private fun currentOverPackage(): String? = (_status.value.decision as? OverlayDecision.Show)?.overPackage

    private fun openLuma() {
        val intent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { appContext.startActivity(intent) }
            .onFailure { LumaLog.w(TAG, "Luma's own launch intent was refused") }
    }

    private fun hideOverCurrentApp() {
        val pkg = currentOverPackage() ?: return
        scope.launch { settings.setExcludedPackages(config.excludedPackages + pkg) }
    }

    private fun toggleProminentHere() {
        val pkg = currentOverPackage() ?: return
        val next = if (config.perAppPresets[pkg] == GlassPreset.PROMINENT) null else GlassPreset.PROMINENT
        scope.launch { settings.setPerAppPreset(pkg, next) }
    }

    private fun scheduleForegroundUpdate() {
        foregroundDebounce?.cancel()
        foregroundDebounce = scope.launch {
            delay(FOREGROUND_DEBOUNCE_MS)
            onLumaForegroundChanged(startedActivities > 0)
        }
    }

    private val activityCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) {
            startedActivities++
            scheduleForegroundUpdate()
        }

        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit

        override fun onActivityStopped(activity: Activity) {
            startedActivities = (startedActivities - 1).coerceAtLeast(0)
            scheduleForegroundUpdate()
        }

        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    private companion object {
        const val TAG = "GlassLayer"
        const val FOREGROUND_DEBOUNCE_MS = 400L
    }
}
