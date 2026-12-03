package com.luma.core.glass.capabilities

import com.luma.core.device.DeviceCapabilities
import com.luma.core.device.DeviceClass

/**
 * Pure translation from [DeviceCapabilities] to [GlassCapabilities].
 *
 * Every rule here mirrors a documented Android limitation:
 *  - `RenderEffect` blur and the saturation colour filter exist from API 31;
 *  - `WindowManager.isCrossWindowBlurEnabled()` is API 31+ *and* OEM opt-in;
 *  - elevated shadows need hardware acceleration and API 28+ for reliable outlines.
 *
 * Nothing is inferred from a device name or a marketing tier.
 */
object GlassCapabilityResolver {

    fun resolve(device: DeviceCapabilities): GlassCapabilities {
        val supportsBackdropBlur = device.supportsRenderEffect && device.isHardwareAccelerated
        val supportsCrossWindowBlur = supportsBackdropBlur && device.supportsCrossWindowBlur
        val supportsSaturation = supportsBackdropBlur
        val supportsShadows = device.isHardwareAccelerated && device.sdkInt >= 28
        val deviceClass = device.deviceClass

        val maxProfile = when {
            !supportsBackdropBlur || device.isLowRamDevice || deviceClass == DeviceClass.LOW ->
                RenderingProfile.LITE
            deviceClass == DeviceClass.HIGH && !device.isPowerSaveMode && supportsCrossWindowBlur ->
                RenderingProfile.ULTRA
            else -> RenderingProfile.BALANCED
        }

        return GlassCapabilities(
            sdkInt = device.sdkInt,
            supportsBackdropBlur = supportsBackdropBlur,
            supportsCrossWindowBlur = supportsCrossWindowBlur,
            supportsSaturationFilter = supportsSaturation,
            supportsShadows = supportsShadows,
            isHardwareAccelerated = device.isHardwareAccelerated,
            isLowRamDevice = device.isLowRamDevice,
            isPowerSaveMode = device.isPowerSaveMode,
            memoryClassMb = device.memoryClassMb,
            densityDpi = device.densityDpi,
            deviceClass = deviceClass,
            maxSupportedProfile = maxProfile,
        )
    }
}
