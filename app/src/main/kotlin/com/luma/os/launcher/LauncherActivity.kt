package com.luma.os.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.luma.core.actions.ActionResult
import com.luma.core.actions.GestureKind
import com.luma.core.actions.SettingsDestination
import com.luma.core.common.log.LumaLog
import com.luma.core.database.gestures.GestureBindingRecord
import com.luma.core.design.AuroraBackdrop
import com.luma.core.glass.GlassRenderer
import com.luma.core.glass.GlassScene
import com.luma.core.glass.LocalGlassRenderer
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfileRecommender
import com.luma.core.glass.renderer.rememberLumaGlassRenderer
import com.luma.core.preferences.ThemeMode
import com.luma.core.preferences.WallpaperMode
import com.luma.core.theme.LumaTheme
import com.luma.features.controlcenter.ControlCenterViewModel
import com.luma.features.gestures.model.GestureResolution
import com.luma.features.gestures.model.GestureRouter
import com.luma.features.launcher.LauncherScreen
import com.luma.features.launcher.LauncherViewModel
import com.luma.integrations.android.SystemIntents
import com.luma.os.InAppSurface
import com.luma.os.LumaGraph
import com.luma.os.ui.ControlCenterHost
import com.luma.os.ui.HomeWidgetStrip
import com.luma.os.ui.NotificationsHost
import com.luma.os.ui.WidgetsSheetHost
import com.luma.os.ui.NoticeHost
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Luma's Home activity: the exported MAIN/HOME entry point the system launches for the
 * Home button and the swipe-up gesture once Luma holds the HOME role (or is chosen as
 * the default launcher on older releases).
 *
 * It is a separate activity from [com.luma.os.MainActivity] on purpose: the system
 * must be able to start Home with no back stack, and the launcher needs no onboarding
 * or navigation shell. It reuses the same composition the rest of Luma runs in —
 * [LumaTheme], the renderer and a [GlassScene] — so its panels are made of exactly the
 * same material.
 *
 * Wallpaper: with [WallpaperMode.LUMA] the scene paints [AuroraBackdrop] itself and the
 * glass blurs it. With [WallpaperMode.SYSTEM] the theme lets the device's live wallpaper
 * show through the window; an app cannot sample those pixels, so the backdrop painter
 * draws nothing and the material is flattened (no blur, capped transparency) so labels
 * stay readable over any wallpaper.
 *
 * Phase 5: the Control Center opens over Home (swipe down, or whatever the user bound),
 * and the launcher's free gestures are resolved by [GestureRouter] and dispatched
 * through the allowlisted action dispatcher.
 */
class LauncherActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels { LumaGraph.launcherViewModelFactory() }

    private val controlCenter: ControlCenterViewModel by viewModels { LumaGraph.controlCenterViewModelFactory() }

    /** Gesture bindings, kept warm for the life of the activity so a gesture resolves at once. */
    private val bindings = LumaGraph.gestureBindings.bindings
        .stateIn(lifecycleScope, SharingStarted.WhileSubscribed(5_000), emptyList<GestureBindingRecord>())

    private var notice by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = LumaGraph
        val capabilities = graph.glassCapabilities

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            var controlCenterVisible by remember { mutableStateOf(false) }
            var notificationsVisible by remember { mutableStateOf(false) }
            var widgetsVisible by remember { mutableStateOf(false) }
            var widgetsPage by remember { mutableStateOf(0) }
            val lifecycleOwner = LocalLifecycleOwner.current
            // Only the surface actually in front answers a sheet request.
            LaunchedEffect(lifecycleOwner) {
                lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    graph.inAppRouter.sheetRequests.collect { destination ->
                        when (destination) {
                            SettingsDestination.CONTROL_CENTER -> controlCenterVisible = true
                            SettingsDestination.NOTIFICATIONS -> notificationsVisible = true
                            else -> Unit
                        }
                    }
                }
            }
            Box {
            val darkTheme = when (state.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val recommended = remember(capabilities) { RenderingProfileRecommender.recommend(capabilities) }
            val profile = state.profileOverride?.let { capabilities.clamp(it) } ?: recommended

            LumaTheme(darkTheme = darkTheme, dynamicColor = state.dynamicColor) {
                val renderer: GlassRenderer = rememberLumaGlassRenderer(capabilities)
                CompositionLocalProvider(LocalGlassRenderer provides renderer) {
                    val onWallpaper = state.wallpaper == WallpaperMode.SYSTEM
                    GlassScene(
                        capabilities = capabilities,
                        profile = profile,
                        tuning = if (onWallpaper) wallpaperSafe(state.tuning) else state.tuning,
                        darkTheme = darkTheme,
                        backdrop = { backdropModifier ->
                            if (!onWallpaper) AuroraBackdrop(backdropModifier, darkTheme = darkTheme)
                        },
                    ) {
                        if (state.settingsLoaded) {
                            LauncherScreen(
                                layout = state.layout,
                                apps = state.apps,
                                wallpaper = state.wallpaper,
                                isDefaultHome = state.isDefaultHome,
                                canRequestHomeRole = state.canRequestHomeRole,
                                onLaunch = { packageName -> graph.appLauncher.launch(packageName) },
                                onLayoutChange = viewModel::replaceAll,
                                onWallpaperChange = viewModel::setWallpaper,
                                onRequestHomeRole = ::requestHomeRole,
                                onOpenHomeSettings = ::openSystemHomeSettings,
                                onOpenGestures = { graph.inAppRouter.open(SettingsDestination.GESTURES) },
                                onGesture = ::onGesture,
                                widgetStrip = { page ->
                                    HomeWidgetStrip(
                                        page = page,
                                        onOpenWidgets = {
                                            widgetsPage = page
                                            widgetsVisible = true
                                        },
                                    )
                                },
                                onOpenWidgets = { page ->
                                    widgetsPage = page
                                    widgetsVisible = true
                                },
                            )
                        }
                    }
                }
            }
            ControlCenterHost(visible = controlCenterVisible, onDismiss = { controlCenterVisible = false })
            NotificationsHost(visible = notificationsVisible, onDismiss = { notificationsVisible = false })
            WidgetsSheetHost(visible = widgetsVisible, page = widgetsPage, onDismiss = { widgetsVisible = false })
            NoticeHost(text = notice, onConsume = { notice = null })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        LumaGraph.inAppRouter.surface.value = InAppSurface.LAUNCHER
        // The user may have granted "Alarms & reminders" while away; re-arm so the
        // scheduled profile switch becomes exact (or stays approximate, honestly).
        LumaGraph.refreshSchedules()
        // The assistant is bound only while a Luma screen is in front.
        LumaGraph.assistant.connect()
        // Coming home is when installs, uninstalls and a freshly granted HOME role show up.
        viewModel.refreshApps()
        viewModel.refreshHomeRole()
        controlCenter.refresh()
    }

    override fun onPause() {
        if (LumaGraph.inAppRouter.surface.value == InAppSurface.LAUNCHER) {
            LumaGraph.inAppRouter.surface.value = InAppSurface.NONE
        }
        LumaGraph.assistant.disconnect()
        super.onPause()
    }

    /** Phase 5. Gesture → binding → allowlisted action, with the permission gate. */
    private fun onGesture(kind: GestureKind) {
        val resolution = GestureRouter.resolve(kind, bindings.value) { permission ->
            LumaGraph.permissions.check(permission).isGranted
        }
        when (resolution) {
            is GestureResolution.Dispatch -> lifecycleScope.launch {
                val result = LumaGraph.actionDispatcher.dispatch(resolution.action)
                if (result is ActionResult.Failed) notice = result.reason
                if (result is ActionResult.Rejected) notice = result.reason
            }
            is GestureResolution.NeedsPermission ->
                notice = "${resolution.target.title} needs ${resolution.permission.title}. Grant it in Luma settings → Gestures."
            GestureResolution.Unbound -> Unit
        }
    }

    /** Android 10+: the system's own confirmation dialog. Older releases: Home settings. */
    private fun requestHomeRole() {
        val intent = LumaGraph.homeRole.requestRoleIntent()
        if (intent == null) {
            openSystemHomeSettings()
            return
        }
        runCatching { startActivity(intent) }
            .onFailure { error ->
                LumaLog.w(TAG, "HOME role dialog unavailable (${error.message}); opening Home settings")
                openSystemHomeSettings()
            }
    }

    private fun openSystemHomeSettings() {
        SystemIntents.launch(this, SettingsDestination.SYSTEM_HOME).onFailure { error ->
            LumaLog.e(TAG, "Home settings could not be opened: ${error.message}")
        }
    }

    private companion object {
        const val TAG = "LauncherActivity"

        /**
         * Over the device wallpaper there is nothing to blur. Keep the tint and edge
         * highlights, drop the blur, and cap transparency the way the Glass Layer does
         * for its overlay, so text stays readable on any wallpaper.
         */
        fun wallpaperSafe(tuning: GlassTuning): GlassTuning =
            tuning.copy(blur = 0f, transparency = minOf(tuning.transparency, 0.30f)).coerced()
    }
}
