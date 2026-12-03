package com.luma.os

import com.luma.core.common.module.LumaModuleDescriptor
import com.luma.features.customization.ModuleInfo
import com.luma.features.ambient.AmbientModule
import com.luma.features.appglass.AppGlassModule
import com.luma.features.controlcenter.ControlCenterModule
import com.luma.features.gestures.GesturesModule
import com.luma.features.keyboard.KeyboardModule
import com.luma.features.launcher.LauncherModule
import com.luma.features.lockscreen.LockScreenModule
import com.luma.features.notifications.NotificationsModule
import com.luma.features.widgets.WidgetsModule
import com.luma.integrations.appwidget.AppWidgetIntegrationModule
import com.luma.integrations.alarms.AlarmIntegrationModule
import com.luma.integrations.media.MediaIntegrationModule
import com.luma.integrations.notifications.NotificationIntegrationModule
import com.luma.integrations.overlay.OverlayIntegrationModule
import com.luma.integrations.oem.OemIntegrationModule

/**
 * The module inventory shown in About.
 *
 * Scaffolded modules describe themselves (`NameModule.PLANNED_PHASE` and
 * `responsibilities`), so this list cannot drift away from what is actually in the
 * build: if a module is removed from `settings.gradle.kts`, the import fails to resolve.
 */
object ModuleInventory {

    val modules: List<ModuleInfo> = buildList {
        implemented("app", 1, "Luma OS shell, navigation and composition root")
        implemented("core:common", 1, "Result types, dispatcher provider, logging facade")
        implemented("core:preferences", 1, "DataStore settings document and mapping")
        implemented("core:security", 1, "Android Keystore secret store, signature verification")
        implemented("core:device", 1, "Device capability detection and power restrictions")
        implemented("core:permissions", 1, "Permission model, catalog and checker")
        implemented("core:design", 1, "Shape, motion, spacing and palette tokens")
        implemented("core:glass-capabilities", 1, "Composable-free glass contracts and profile policy")
        implemented("core:glass-renderer", 1, "RenderEffect backdrop blur renderer")
        implemented("core:glass", 1, "Glass Engine: material model, GlassSurface, component library")
        implemented("core:theme", 1, "Material 3 theme and colour schemes")
        implemented("core:actions", 1, "Allowlisted action model and confirmation policy")
        implemented("features:onboarding", 1, "First-run flow")
        implemented("features:home", 1, "Glass Playground and capability readout")
        implemented("features:customization", 1, "About and module inventory")
        implemented("integrations:android", 1, "System intents, app compatibility scanner, foreground-app tracker, app catalog and launcher, HOME role, quick settings (SystemControls), action dispatcher, battery status, lock-screen boundary (ScreenLock, device-admin receiver with force-lock only)")
        implemented("core:database", 1, "Room database, 14 entities, DAOs, migration planner (schema v2), home layout / control tiles / gesture bindings / notification preferences / widget configurations repositories, rendering schedule")
        implemented("core:glass-layer", 3, "Glass Layer contracts and policies: overlay visibility, material, polling, foreground reducer")
        implemented(AppGlassModule)
        implemented(OverlayIntegrationModule)
        implemented("assistant:contract", 1, "Versioned IPC contract, validator and codec")
        implemented("LumaAssistant", 6, "Separate assistant APK and bound service")

        implemented(LauncherModule)
        implemented(ControlCenterModule)
        implemented(GesturesModule)
        implemented(AmbientModule)
        implemented(LockScreenModule)
        implemented(NotificationsModule)
        implemented(KeyboardModule)
        implemented(WidgetsModule)
        implemented(NotificationIntegrationModule)
        implemented(MediaIntegrationModule)
        implemented(AlarmIntegrationModule)
        implemented(OemIntegrationModule)
        implemented(AppWidgetIntegrationModule)
        isolated(
            "integrations:system-ui",
            7,
            "Privileged boundary only (SystemUiHooks); compiled and tested on its own, never on this APK's classpath",
            "Isolated · Phase 7",
        )
    }

    /** A module that exists for a privileged variant: built, but unreachable from the ordinary APK. */
    private fun MutableList<ModuleInfo>.isolated(name: String, phase: Int, responsibility: String, status: String) {
        add(ModuleInfo(name = name, phase = phase, implemented = false, responsibilities = listOf(responsibility), status = status))
    }

    private fun MutableList<ModuleInfo>.implemented(name: String, phase: Int, responsibility: String) {
        add(ModuleInfo(name = name, phase = phase, implemented = true, responsibilities = listOf(responsibility)))
    }

    /** A module that started as a scaffold and now does what its descriptor says. */
    private fun MutableList<ModuleInfo>.implemented(module: LumaModuleDescriptor) {
        add(
            ModuleInfo(
                name = module.name,
                phase = module.plannedPhase,
                implemented = true,
                responsibilities = module.responsibilities,
            ),
        )
    }

    private fun MutableList<ModuleInfo>.scaffold(module: LumaModuleDescriptor) {
        add(
            ModuleInfo(
                name = module.name,
                phase = module.plannedPhase,
                implemented = false,
                responsibilities = module.responsibilities,
            ),
        )
    }
}

