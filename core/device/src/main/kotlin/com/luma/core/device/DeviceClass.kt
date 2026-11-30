package com.luma.core.device

/**
 * Coarse hardware tier used to pick a default rendering profile.
 *
 * Deliberately derived from *measured* signals only (declared RAM class, low-RAM
 * flag, 64-bit ABI) so that the classification is reproducible in unit tests and
 * never overstates what a device can do.
 */
enum class DeviceClass { LOW, MID, HIGH;

    companion object {
        fun of(isLowRamDevice: Boolean, memoryClassMb: Int, has64BitAbi: Boolean): DeviceClass = when {
            isLowRamDevice || memoryClassMb <= 192 -> LOW
            memoryClassMb <= 384 -> MID
            !has64BitAbi -> MID
            else -> HIGH
        }
    }
}
