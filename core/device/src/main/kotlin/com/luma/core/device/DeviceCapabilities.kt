package com.luma.core.device

/**
 * Everything Luma OS needs to know about the device it is running on.
 *
 * This is a plain value object: it is cheap to hold, safe to compare in tests and
 * free of Android types, so capability-driven decisions can be unit tested without
 * Robolectric. Field names state exactly which Android signal produced them.
 */
data class DeviceCapabilities(
    val sdkInt: Int,
    val release: String,
    val manufacturer: String,
    val model: String,
    val supportedAbis: List<String>,
    val isLowRamDevice: Boolean,
    val isLargeHeap: Boolean,
    val memoryClassMb: Int,
    val largeMemoryClassMb: Int,
    val totalRamMb: Long,
    val isSystemLowMemory: Boolean,
    val densityDpi: Int,
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val smallestScreenWidthDp: Int,
    val isHardwareAccelerated: Boolean,
    val glEsVersion: Int,
    val gpuRenderer: String?,
    val gpuVendor: String?,
    val isIgnoringBatteryOptimizations: Boolean,
    val isPowerSaveMode: Boolean,
    val isTouchDevice: Boolean,
    /**
     * `WindowManager.isCrossWindowBlurEnabled()`. Blur *of another app's window* is
     * only possible when the OEM has enabled it; `false` on Android < 12.
     */
    val crossWindowBlurEnabled: Boolean,
) {
    val has64BitAbi: Boolean
        get() = supportedAbis.any { it == "arm64-v8a" || it == "x86_64" || it == "riscv64" }

    val deviceClass: DeviceClass
        get() = DeviceClass.of(isLowRamDevice, memoryClassMb, has64BitAbi)

    /** Android's own 600dp breakpoint for "this is a tablet layout". */
    val isTablet: Boolean get() = smallestScreenWidthDp >= 600

    /** OpenGL ES 3.0+ is required for the highest quality render paths. */
    val supportsGles3: Boolean get() = glEsVersion >= 0x00030000

    /** RenderEffect-based blur exists from Android 12 onwards. */
    val supportsRenderEffect: Boolean get() = sdkInt >= 31

    /** Cross-window blur additionally needs the OEM to enable it on the device. */
    val supportsCrossWindowBlur: Boolean get() = sdkInt >= 31 && crossWindowBlurEnabled
}
