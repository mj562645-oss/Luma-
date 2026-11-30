package com.luma.core.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceClassTest {

    @Test
    fun `low ram devices are always LOW`() {
        assertEquals(DeviceClass.LOW, DeviceClass.of(isLowRamDevice = true, memoryClassMb = 512, has64BitAbi = true))
    }

    @Test
    fun `memory class below 192mb is LOW`() {
        assertEquals(DeviceClass.LOW, DeviceClass.of(isLowRamDevice = false, memoryClassMb = 128, has64BitAbi = true))
    }

    @Test
    fun `mid memory class is MID`() {
        assertEquals(DeviceClass.MID, DeviceClass.of(isLowRamDevice = false, memoryClassMb = 256, has64BitAbi = true))
    }

    @Test
    fun `32-bit only hardware caps at MID`() {
        assertEquals(DeviceClass.MID, DeviceClass.of(isLowRamDevice = false, memoryClassMb = 512, has64BitAbi = false))
    }

    @Test
    fun `large memory with 64-bit abi is HIGH`() {
        assertEquals(DeviceClass.HIGH, DeviceClass.of(isLowRamDevice = false, memoryClassMb = 512, has64BitAbi = true))
    }
}

/** Shared fixture so capability tests read as device descriptions, not constructor calls. */
object DeviceFixtures {

    fun device(
        sdkInt: Int = 34,
        isLowRamDevice: Boolean = false,
        memoryClassMb: Int = 512,
        abis: List<String> = listOf("arm64-v8a", "armeabi-v7a"),
        isHardwareAccelerated: Boolean = true,
        crossWindowBlurEnabled: Boolean = false,
        isPowerSaveMode: Boolean = false,
        smallestScreenWidthDp: Int = 360,
    ) = DeviceCapabilities(
        sdkInt = sdkInt,
        release = "${sdkInt / 10}.${sdkInt % 10}",
        manufacturer = "test",
        model = "test-device",
        supportedAbis = abis,
        isLowRamDevice = isLowRamDevice,
        isLargeHeap = false,
        memoryClassMb = memoryClassMb,
        largeMemoryClassMb = memoryClassMb * 2,
        totalRamMb = memoryClassMb * 8L,
        isSystemLowMemory = isLowRamDevice,
        densityDpi = 420,
        screenWidthPx = 1080,
        screenHeightPx = 2400,
        smallestScreenWidthDp = smallestScreenWidthDp,
        isHardwareAccelerated = isHardwareAccelerated,
        glEsVersion = 0x00030002,
        gpuRenderer = "Adreno (TM) 740",
        gpuVendor = "Qualcomm",
        isIgnoringBatteryOptimizations = true,
        isPowerSaveMode = isPowerSaveMode,
        isTouchDevice = true,
        crossWindowBlurEnabled = crossWindowBlurEnabled,
    )
}

class DeviceCapabilitiesTest {

    @Test
    fun `render effect blur needs Android 12`() {
        assertFalse(DeviceFixtures.device(sdkInt = 30).supportsRenderEffect)
        assertTrue(DeviceFixtures.device(sdkInt = 31).supportsRenderEffect)
        assertTrue(DeviceFixtures.device(sdkInt = 36).supportsRenderEffect)
    }

    @Test
    fun `cross window blur needs Android 12 and an OEM that enabled it`() {
        assertFalse(DeviceFixtures.device(sdkInt = 33, crossWindowBlurEnabled = false).supportsCrossWindowBlur)
        assertTrue(DeviceFixtures.device(sdkInt = 33, crossWindowBlurEnabled = true).supportsCrossWindowBlur)
        assertFalse(DeviceFixtures.device(sdkInt = 30, crossWindowBlurEnabled = true).supportsCrossWindowBlur)
    }

    @Test
    fun `tablet breakpoint follows the 600dp convention`() {
        assertFalse(DeviceFixtures.device(smallestScreenWidthDp = 411).isTablet)
        assertTrue(DeviceFixtures.device(smallestScreenWidthDp = 600).isTablet)
        assertTrue(DeviceFixtures.device(smallestScreenWidthDp = 800).isTablet)
    }

    @Test
    fun `64-bit abi detection covers all supported architectures`() {
        assertTrue(DeviceFixtures.device(abis = listOf("arm64-v8a")).has64BitAbi)
        assertTrue(DeviceFixtures.device(abis = listOf("x86_64")).has64BitAbi)
        assertTrue(DeviceFixtures.device(abis = listOf("riscv64")).has64BitAbi)
        assertFalse(DeviceFixtures.device(abis = listOf("armeabi-v7a", "x86")).has64BitAbi)
    }
}

class PowerRestrictionsTest {

    @Test
    fun `power saver forces lite rendering`() {
        val restrictions = PowerRestrictions(
            isIgnoringBatteryOptimizations = true,
            isPowerSaveMode = true,
            isLowRamDevice = false,
        )

        assertTrue(restrictions.requiresLiteRendering)
    }

    @Test
    fun `low ram forces lite rendering`() {
        assertTrue(
            PowerRestrictions(
                isIgnoringBatteryOptimizations = true,
                isPowerSaveMode = false,
                isLowRamDevice = true,
            ).requiresLiteRendering,
        )
    }

    @Test
    fun `unrestricted device neither restricts background nor rendering`() {
        assertFalse(PowerRestrictions.UNRESTRICTED.requiresLiteRendering)
        assertFalse(PowerRestrictions.UNRESTRICTED.isBackgroundRestricted)
    }

    @Test
    fun `missing battery exemption restricts background work`() {
        val restricted = PowerRestrictions(
            isIgnoringBatteryOptimizations = false,
            isPowerSaveMode = false,
            isLowRamDevice = false,
        )

        assertTrue(restricted.isBackgroundRestricted)
        assertFalse(restricted.requiresLiteRendering)
    }

    @Test
    fun `from maps device fields`() {
        val device = DeviceFixtures.device(isPowerSaveMode = true)

        val restrictions = PowerRestrictions.from(device)

        assertTrue(restrictions.isPowerSaveMode)
        assertTrue(restrictions.isIgnoringBatteryOptimizations)
        assertTrue(restrictions.requiresLiteRendering)
    }
}
