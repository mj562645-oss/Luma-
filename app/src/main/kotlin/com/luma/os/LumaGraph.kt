package com.luma.os

import android.content.Context
import com.luma.core.common.log.AndroidLogSink
import com.luma.core.common.log.LumaLog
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
import com.luma.integrations.android.OemProfile

/**
 * Luma OS's composition root.
 *
 * Phase 1 wires the object graph by hand in one explicit place rather than pulling in a
 * DI framework: the graph is small, every dependency is visible, and nothing is
 * reflectively discovered. `init` is idempotent and called once from
 * [LumaApplication]; a feature module never constructs these itself, it receives them.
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
