package com.luma.core.glass.capabilities

import com.luma.core.device.DeviceCapabilities

/**
 * The subset of device facts the Glass Engine cares about, already resolved into
 * booleans the renderer can branch on.
 *
 * Resolving this once (at composition root) keeps `GlassSurface` free of
 * `Build.VERSION` checks and makes "is this feature actually available here?" a
 * single, testable question.
 */
data class GlassCapabilities(
    val sdkInt: Int,
    /** RenderEffect blur of a layer inside our own window (Android 12+). */
    val supportsBackdropBlur: Boolean,
    /** Blur of *another app's* window — additionally needs the OEM to enable it. */
    val supportsCrossWindowBlur: Boolean,
    val supportsSaturationFilter: Boolean,
    val supportsShadows: Boolean,
    val isHardwareAccelerated: Boolean,
    val isLowRamDevice: Boolean,
    val isPowerSaveMode: Boolean,
    val memoryClassMb: Int,
    val densityDpi: Int,
    val deviceClass: com.luma.core.device.DeviceClass,
    /** Highest profile this device may honestly run. */
    val maxSupportedProfile: RenderingProfile,
) {
    /** True when a profile may be used on this device. */
    fun supports(profile: RenderingProfile): Boolean = when (profile) {
        RenderingProfile.ULTRA ->
            supportsBackdropBlur && !isLowRamDevice && deviceClass == com.luma.core.device.DeviceClass.HIGH
        RenderingProfile.BALANCED -> supportsBackdropBlur && !isLowRamDevice
        RenderingProfile.LITE -> true
    }

    /** The profile a user selection should be clamped to. */
    fun clamp(profile: RenderingProfile): RenderingProfile = if (supports(profile)) profile else maxSupportedProfile

    companion object {
        /** A capability set for a device that can do nothing but flat glass. */
        val MINIMAL = GlassCapabilities(
            sdkInt = 26,
            supportsBackdropBlur = false,
            supportsCrossWindowBlur = false,
            supportsSaturationFilter = false,
            supportsShadows = false,
            isHardwareAccelerated = false,
            isLowRamDevice = true,
            isPowerSaveMode = false,
            memoryClassMb = 128,
            densityDpi = 160,
            deviceClass = com.luma.core.device.DeviceClass.LOW,
            maxSupportedProfile = RenderingProfile.LITE,
        )
    }
}
