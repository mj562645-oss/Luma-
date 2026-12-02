package com.luma.integrations.systemui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemUiHooksTest {

    @Test
    fun `the ordinary build never claims a systemui capability`() {
        val hooks = SystemUiIntegration.hooks()
        assertFalse(hooks.available)
        assertTrue(hooks.capabilities.isEmpty())
        assertFalse(hooks.requestMaterialRefresh())
    }

    @Test
    fun `a privileged implementation must declare its capabilities explicitly`() {
        val privileged = object : SystemUiHooks {
            override val available = true
            override val capabilities = setOf(SystemUiCapability.SHADE_BACKGROUND)
            override fun requestMaterialRefresh() = true
        }
        assertEquals(setOf(SystemUiCapability.SHADE_BACKGROUND), privileged.capabilities)
        assertTrue(SystemUiIntegration.USER_FACING_STATUS.startsWith("Not available"))
        assertEquals(4, SystemUiCapability.entries.size)
    }
}
