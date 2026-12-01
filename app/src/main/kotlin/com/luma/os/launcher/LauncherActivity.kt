package com.luma.os.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luma.core.actions.SettingsDestination
import com.luma.core.common.log.LumaLog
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
import com.luma.features.launcher.LauncherScreen
import com.luma.features.launcher.LauncherViewModel
import com.luma.integrations.android.SystemIntents
import com.luma.os.LumaGraph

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
 */
class LauncherActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels { LumaGraph.launcherViewModelFactory() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = LumaGraph
        val capabilities = graph.glassCapabilities

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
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
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Coming home is when installs, uninstalls and a freshly granted HOME role show up.
        viewModel.refreshApps()
        viewModel.refreshHomeRole()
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
