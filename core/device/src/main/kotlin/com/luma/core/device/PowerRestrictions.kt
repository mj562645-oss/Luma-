package com.luma.core.device

/**
 * Battery-restriction questions that Luma OS actually acts on.
 *
 * Android does not expose "will my background work be killed" as a single flag, so
 * this object answers the narrow, documented questions and the caller decides how to
 * degrade. Luma OS responds to a restricted device by *reducing* work (LITE profile,
 * no idle rendering), never by trying to escape the restriction.
 */
data class PowerRestrictions(
    val isIgnoringBatteryOptimizations: Boolean,
    val isPowerSaveMode: Boolean,
    val isLowRamDevice: Boolean,
) {
    /** True when background work should be assumed unreliable. */
    val isBackgroundRestricted: Boolean
        get() = !isIgnoringBatteryOptimizations || isPowerSaveMode

    /** True when the renderer should drop to the cheapest visual path immediately. */
    val requiresLiteRendering: Boolean
        get() = isPowerSaveMode || isLowRamDevice

    companion object {
        fun from(device: DeviceCapabilities): PowerRestrictions = PowerRestrictions(
            isIgnoringBatteryOptimizations = device.isIgnoringBatteryOptimizations,
            isPowerSaveMode = device.isPowerSaveMode,
            isLowRamDevice = device.isLowRamDevice,
        )

        val UNRESTRICTED = PowerRestrictions(
            isIgnoringBatteryOptimizations = true,
            isPowerSaveMode = false,
            isLowRamDevice = false,
        )
    }
}
