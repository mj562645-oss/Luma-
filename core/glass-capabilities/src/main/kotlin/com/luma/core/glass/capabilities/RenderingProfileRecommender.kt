package com.luma.core.glass.capabilities

/**
 * Chooses the default [RenderingProfile] for a device.
 *
 * The recommendation is always the highest profile the device honestly supports,
 * de-rated while battery saver is active. This is a pure function so the policy can
 * be unit tested exhaustively instead of being discovered on a physical device.
 */
object RenderingProfileRecommender {

    fun recommend(capabilities: GlassCapabilities): RenderingProfile = when {
        !capabilities.supportsBackdropBlur -> RenderingProfile.LITE
        capabilities.isLowRamDevice -> RenderingProfile.LITE
        capabilities.isPowerSaveMode -> RenderingProfile.LITE
        capabilities.deviceClass == com.luma.core.device.DeviceClass.LOW -> RenderingProfile.LITE
        capabilities.deviceClass == com.luma.core.device.DeviceClass.HIGH &&
            capabilities.supportsCrossWindowBlur -> RenderingProfile.ULTRA
        else -> RenderingProfile.BALANCED
    }

    /** Reason string shown in Settings → Appearance → App Glass. */
    fun explain(capabilities: GlassCapabilities, profile: RenderingProfile): String = when {
        !capabilities.supportsBackdropBlur ->
            "Backdrop blur needs Android 12 with hardware acceleration; LITE keeps glass usable."
        capabilities.isLowRamDevice ->
            "This device reports low RAM, so the renderer stays on LITE to protect stability."
        capabilities.isPowerSaveMode ->
            "Battery saver is active; LITE avoids continuous backdrop re-rendering."
        profile == RenderingProfile.ULTRA ->
            "Hardware accelerated blur and cross-window blur are both available."
        profile == RenderingProfile.BALANCED ->
            "Backdrop blur is available; cross-window blur is not enabled by this device."
        else -> "LITE is the highest profile this device supports."
    }
}
