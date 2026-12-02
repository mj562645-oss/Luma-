package com.luma.features.controlcenter

import com.luma.core.database.controlcenter.ControlTileConfig
import com.luma.core.permissions.PermissionId
import com.luma.features.controlcenter.model.ControlTilePolicy
import com.luma.features.controlcenter.model.TileDecision
import com.luma.integrations.android.ControlCapability
import com.luma.integrations.android.ControlKind
import com.luma.integrations.android.ControlState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlTilePolicyTest {

    @Test
    fun `fresh install shows every tile in the default order`() {
        val arranged = ControlTilePolicy.arrange(ControlKind.entries, emptyList())

        assertEquals(ControlKind.entries.size, arranged.size)
        assertTrue(arranged.all { it.enabled })
        assertEquals(listOf("WIFI", "BLUETOOTH", "FLASHLIGHT", "DO_NOT_DISTURB", "AIRPLANE_MODE", "BATTERY_SAVER", "AUTO_ROTATE", "LOCK_SCREEN"), arranged.map { it.id })
        assertEquals((0 until arranged.size).toList(), arranged.map { it.sortOrder })
    }

    @Test
    fun `hidden tiles keep their place and unknown rows are ignored`() {
        val stored = listOf(
            ControlTileConfig(id = "FLASHLIGHT", enabled = false, sortOrder = 0),
            ControlTileConfig(id = "WIFI", enabled = true, sortOrder = 1),
            ControlTileConfig(id = "TELEPORT", enabled = true, sortOrder = 2),
        )
        val arranged = ControlTilePolicy.arrange(ControlKind.entries, stored)

        assertEquals(ControlKind.entries.size, arranged.size)
        assertEquals(listOf("FLASHLIGHT", "WIFI"), arranged.take(2).map { it.id })
        assertFalse(arranged.first { it.id == "FLASHLIGHT" }.enabled)
        assertEquals(0, arranged.first().sortOrder)
    }

    @Test
    fun `a tile toggles only when Android says Luma may`() {
        val wifi = state(ControlKind.WIFI, ControlCapability.TOGGLE, isOn = false)
        assertEquals(TileDecision.Toggle(true), ControlTilePolicy.decide(wifi))
        assertEquals("Off", ControlTilePolicy.describe(wifi))

        val on = state(ControlKind.WIFI, ControlCapability.TOGGLE, isOn = true)
        assertEquals(TileDecision.Toggle(false), ControlTilePolicy.decide(on))
        assertEquals("On", ControlTilePolicy.describe(on))
    }

    @Test
    fun `settings-only tiles never claim to toggle`() {
        val airplane = state(ControlKind.AIRPLANE_MODE, ControlCapability.SETTINGS_ONLY, isOn = false, action = "android.settings.AIRPLANE_MODE_SETTINGS")
        assertEquals(TileDecision.OpenSettings("android.settings.AIRPLANE_MODE_SETTINGS"), ControlTilePolicy.decide(airplane))
        assertEquals("Off · opens Settings", ControlTilePolicy.describe(airplane))

        val hidden = state(ControlKind.BLUETOOTH, ControlCapability.SETTINGS_ONLY, isOn = null, action = "android.settings.BLUETOOTH")
        assertEquals(TileDecision.OpenSettings("android.settings.BLUETOOTH"), ControlTilePolicy.decide(hidden))
        assertEquals("Opens Settings", ControlTilePolicy.describe(hidden))
    }

    @Test
    fun `a missing permission is asked for before anything is toggled`() {
        val torch = state(ControlKind.FLASHLIGHT, ControlCapability.TOGGLE, isOn = false, permission = PermissionId.CAMERA)
        assertEquals(TileDecision.RequestPermission(PermissionId.CAMERA), ControlTilePolicy.decide(torch))
        assertEquals("Needs Camera", ControlTilePolicy.describe(torch))

        val unknown = state(ControlKind.AUTO_ROTATE, ControlCapability.TOGGLE, isOn = null, action = "android.settings.DISPLAY_SETTINGS")
        assertEquals(TileDecision.OpenSettings("android.settings.DISPLAY_SETTINGS"), ControlTilePolicy.decide(unknown))
        assertEquals("State hidden by Android", ControlTilePolicy.describe(unknown))
    }

    @Test
    fun `the lock tile is a button, not a switch`() {
        // Allowed: one tap locks; there is no on/off state and nothing to toggle.
        val ready = ControlState(ControlKind.LOCK_SCREEN, ControlCapability.MOMENTARY, isOn = null)
        assertEquals(TileDecision.Perform, ControlTilePolicy.decide(ready))
        assertEquals("Locks the screen", ControlTilePolicy.describe(ready))
        assertEquals("Lock", ControlTilePolicy.label(ControlKind.LOCK_SCREEN))

        // Not yet a device admin: the system's activation screen comes first.
        val locked = ControlState(ControlKind.LOCK_SCREEN, ControlCapability.MOMENTARY, isOn = null, needsPermission = PermissionId.DEVICE_ADMIN)
        assertEquals(TileDecision.RequestPermission(PermissionId.DEVICE_ADMIN), ControlTilePolicy.decide(locked))
        assertEquals("Needs Device admin", ControlTilePolicy.describe(locked))
    }

    @Test
    fun `unavailable tiles do nothing and say why`() {
        val none = state(ControlKind.FLASHLIGHT, ControlCapability.UNAVAILABLE, isOn = null, reason = "This device has no flash")
        assertEquals(TileDecision.Nothing, ControlTilePolicy.decide(none))
        assertEquals("This device has no flash", ControlTilePolicy.describe(none))
    }

    private fun state(kind: ControlKind, capability: ControlCapability, isOn: Boolean?, action: String? = null, permission: PermissionId? = null, reason: String? = null) =
        ControlState(kind = kind, capability = capability, isOn = isOn, needsPermission = permission, settingsAction = action, unavailableReason = reason)
}
