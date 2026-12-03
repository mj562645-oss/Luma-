package com.luma.core.device

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.opengl.GLES10
import android.os.Build
import android.os.PowerManager
import android.view.WindowManager

/** Reads the real device state. Implemented once by [AndroidDeviceCapabilityDetector]. */
interface DeviceCapabilityDetector {
    fun detect(): DeviceCapabilities
}

/**
 * Production [DeviceCapabilityDetector].
 *
 * Only documented, permission-free Android APIs are used here: nothing in this class
 * requires a runtime permission, an accessibility service or elevated privileges.
 * Fields that cannot be read reliably are reported as `null`/`false` rather than
 * guessed at — a missing GPU string must never be presented as a supported GPU.
 */
class AndroidDeviceCapabilityDetector(
    private val context: Context,
) : DeviceCapabilityDetector {

    private val appContext: Context get() = context.applicationContext

    override fun detect(): DeviceCapabilities {
        val activityManager = appContext.getSystemService(ActivityManager::class.java)
        val powerManager = appContext.getSystemService(PowerManager::class.java)
        val configurationInfo = activityManager?.deviceConfigurationInfo
        val metrics = appContext.resources.displayMetrics
        val configuration = appContext.resources.configuration

        val memoryInfo = ActivityManager.MemoryInfo().also { info ->
            runCatching { activityManager?.getMemoryInfo(info) }
        }

        val glRenderer = runCatching { GLES10.glGetString(GLES10.GL_RENDERER) }.getOrNull()
        val glVendor = runCatching { GLES10.glGetString(GLES10.GL_VENDOR) }.getOrNull()

        val windowManager = appContext.getSystemService(WindowManager::class.java)
        val crossWindowBlurEnabled = if (Build.VERSION.SDK_INT >= 31) {
            runCatching { windowManager?.isCrossWindowBlurEnabled ?: false }.getOrDefault(false)
        } else {
            false
        }

        return DeviceCapabilities(
            sdkInt = Build.VERSION.SDK_INT,
            release = Build.VERSION.RELEASE.orEmpty(),
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
            isLowRamDevice = activityManager?.isLowRamDevice ?: memoryInfo.lowMemory,
            isLargeHeap = appContext.applicationInfo.flags and ApplicationInfo.FLAG_LARGE_HEAP != 0,
            memoryClassMb = activityManager?.memoryClass ?: 0,
            largeMemoryClassMb = activityManager?.largeMemoryClass ?: 0,
            totalRamMb = memoryInfo.totalMem / (1024L * 1024L),
            isSystemLowMemory = memoryInfo.lowMemory,
            densityDpi = metrics.densityDpi,
            screenWidthPx = metrics.widthPixels,
            screenHeightPx = metrics.heightPixels,
            smallestScreenWidthDp = configuration.smallestScreenWidthDp,
            isHardwareAccelerated = appContext.applicationInfo.flags and
                ApplicationInfo.FLAG_HARDWARE_ACCELERATED != 0,
            glEsVersion = configurationInfo?.reqGlEsVersion ?: 0,
            gpuRenderer = glRenderer,
            gpuVendor = glVendor,
            isIgnoringBatteryOptimizations = powerManager?.isIgnoringBatteryOptimizations(
                appContext.packageName,
            ) ?: false,
            isPowerSaveMode = powerManager?.isPowerSaveMode ?: false,
            isTouchDevice = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN),
            crossWindowBlurEnabled = crossWindowBlurEnabled,
        )
    }
}
