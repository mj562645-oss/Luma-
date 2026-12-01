package com.luma.os

import android.content.Context
import com.luma.core.common.log.AndroidLogSink
import com.luma.core.common.log.LumaLog
import com.luma.core.glass.layer.ForegroundAppTracker
import com.luma.core.glass.layer.GlassLayerController
import com.luma.core.device.AndroidDeviceCapabilityDetector
import com.luma.core.device.DeviceCapabilities
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassCapabilityResolver
import com.luma.core.permissions.AndroidPermissionChecker
import com.luma.core.permissions.PermissionChecker
import com.luma.core.preferences.DataStoreLumaSettingsRepository
import com.luma.core.preferences.LumaSettingsRepository
import com.luma.integrations.android.AndroidAppCompatibilityScanner
import com.luma.integrations.android.AppCompatibilityScanner
import com.luma.integrations.android.AndroidForegroundAppTracker
import com.luma.integrations.android.OemProfile
import com.luma.integrations.overlay.GlassLayerCoordinator
import com.luma.integrations.overlay.UnsupportedAppDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Luma OS's composition root.
 *
 * The object graph is wired by hand in one explicit place rather than pulling in a DI
 * framework: the graph is small, every dependency is visible, and nothing is
 * reflectively discovered. `init` is idempotent and called once from
 * [LumaApplication]; a feature module never constructs these itself, it receives them.
 *
 * Phase 3 adds the Glass Layer: the foreground-app tracker (`integrations:android`) and
 * the coordinator (`integrations:overlay`) that owns Luma's floating-controls window.
 * The coordinator is started here so the persisted "floating controls" switch takes
 * effect from process start; it only ever draws while the visibility policy says so.
 */
object LumaGraph {

    /** Application context, for the few call sites that need one (intents, binding). */
    lateinit var appContext: Context
        private set

    lateinit var device: DeviceCapabilities
        private set

    lateinit var glassCapabilities: GlassCapabilities
        private set

    lateinit var settings: LumaSettingsRepository
        private set

    lateinit var permissions: PermissionChecker
        private set

    lateinit var appCompatibility: AppCompatibilityScanner
        private set

    lateinit var oem: OemProfile
        private set

    /** Process-wide main-thread scope for long-lived observers (Glass Layer). */
    lateinit var applicationScope: CoroutineScope
        private set

    lateinit var foregroundApps: ForegroundAppTracker
        private set

    /** The Glass Layer as the rest of Luma sees it: status + start/stop. */
    lateinit var glassLayer: GlassLayerController
        private set

    @Volatile
    private var initialised = false

    fun init(context: Context) {
        if (initialised) return
        synchronized(this) {
            if (initialised) return
            val appContext = context.applicationContext
            this.appContext = appContext

            LumaLog.sink = AndroidLogSink

            device = AndroidDeviceCapabilityDetector(appContext).detect()
            glassCapabilities = GlassCapabilityResolver.resolve(device)
            settings = DataStoreLumaSettingsRepository(appContext)
            permissions = AndroidPermissionChecker(appContext)
            appCompatibility = AndroidAppCompatibilityScanner(appContext)
            oem = OemProfile.detect()
            applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            foregroundApps = AndroidForegroundAppTracker(appContext)
            glassLayer = GlassLayerCoordinator(
                context = appContext,
                settings = settings,
                permissions = permissions,
                foregroundApps = foregroundApps,
                capabilities = glassCapabilities,
                hiddenPackages = { UnsupportedAppDetector.Resolver(appContext).hiddenPackages() },
                scope = applicationScope,
            )
            glassLayer.start()

            initialised = true
            LumaLog.i(
                TAG,
                "Luma OS ready · API ${device.sdkInt} · ${device.deviceClass} · " +
                    "max profile ${glassCapabilities.maxSupportedProfile}",
            )
        }
    }

    private const val TAG = "LumaGraph"
}
