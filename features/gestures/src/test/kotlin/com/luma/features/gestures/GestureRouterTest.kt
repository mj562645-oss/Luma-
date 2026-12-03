package com.luma.features.gestures

import com.luma.core.actions.GestureKind
import com.luma.core.actions.LumaAction
import com.luma.core.actions.SettingsDestination
import com.luma.core.database.gestures.GestureBindingRecord
import com.luma.core.permissions.PermissionId
import com.luma.features.gestures.model.GestureBindingCodec
import com.luma.features.gestures.model.GestureCatalog
import com.luma.features.gestures.model.GestureResolution
import com.luma.features.gestures.model.GestureRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GestureRouterTest {

    @Test
    fun `codec round trips the bindable actions and rejects the rest`() {
        val settings = LumaAction.OpenSettings(SettingsDestination.CONTROL_CENTER)
        assertEquals(settings, GestureBindingCodec.decode(GestureBindingCodec.encode(GestureKind.SWIPE_DOWN.id, settings)!!))
        assertEquals(LumaAction.LaunchApp("com.example"), GestureBindingCodec.decode(GestureBindingCodec.encode("g", LumaAction.LaunchApp("com.example"))!!))

        assertNull(GestureBindingCodec.encode("g", LumaAction.SetFlashlight(true)))
        assertNull(GestureBindingCodec.encode("g", LumaAction.CreateAlarm(null, 7, 0, emptySet())))
        assertNull(GestureBindingCodec.decode(GestureBindingRecord("g", "SetFlashlight", "true")))
        assertNull(GestureBindingCodec.decode(GestureBindingRecord("g", "OpenSettings", "NOT_A_DESTINATION")))
        assertNull(GestureBindingCodec.decode(GestureBindingRecord("g", "LaunchApp", " ")))
        assertNull(GestureBindingCodec.decode(GestureBindingRecord("g", "SetFlashlight", "true")))
        assertNull(GestureBindingCodec.decode(GestureBindingRecord("g", "OpenSettings", null)))

        // Phase 10: the lock target carries no argument and round-trips on its name alone.
        val locked = GestureBindingCodec.encode("g", LumaAction.LockScreen)
        assertEquals("LockScreen", locked?.action)
        assertNull(locked?.actionArgument)
        assertEquals(LumaAction.LockScreen, GestureBindingCodec.decode(locked!!))
    }

    @Test
    fun `the lock target needs device admin before a gesture may lock`() {
        val record = GestureBindingCodec.encode(GestureKind.DOUBLE_TAP.id, GestureCatalog.lockScreen.action)!!
        assertEquals(
            GestureResolution.NeedsPermission(GestureCatalog.lockScreen, PermissionId.DEVICE_ADMIN),
            GestureRouter.resolve(GestureKind.DOUBLE_TAP, listOf(record)) { false },
        )
        assertEquals(
            GestureResolution.Dispatch(LumaAction.LockScreen),
            GestureRouter.resolve(GestureKind.DOUBLE_TAP, listOf(record)) { it == PermissionId.DEVICE_ADMIN },
        )
    }

    @Test
    fun `an unbound or disabled gesture does nothing`() {
        assertEquals(GestureResolution.Unbound, GestureRouter.resolve(GestureKind.DOUBLE_TAP, emptyList()) { true })
        val disabled = GestureBindingRecord(GestureKind.DOUBLE_TAP.id, "OpenSettings", "AMBIENT", enabled = false)
        assertEquals(GestureResolution.Unbound, GestureRouter.resolve(GestureKind.DOUBLE_TAP, listOf(disabled)) { true })
    }

    @Test
    fun `a bound gesture dispatches its allowlisted action`() {
        val record = GestureBindingCodec.encode(GestureKind.SWIPE_DOWN.id, GestureCatalog.controlCenter.action)!!
        val resolution = GestureRouter.resolve(GestureKind.SWIPE_DOWN, listOf(record)) { false }
        assertEquals(GestureResolution.Dispatch(GestureCatalog.controlCenter.action), resolution)
    }

    @Test
    fun `a target that needs notification access refuses until it is granted`() {
        val record = GestureBindingCodec.encode(GestureKind.DOUBLE_TAP.id, GestureCatalog.notifications.action)!!
        assertEquals(
            GestureResolution.NeedsPermission(GestureCatalog.notifications, PermissionId.NOTIFICATION_LISTENER),
            GestureRouter.resolve(GestureKind.DOUBLE_TAP, listOf(record)) { false },
        )
        assertEquals(
            GestureResolution.Dispatch(GestureCatalog.notifications.action),
            GestureRouter.resolve(GestureKind.DOUBLE_TAP, listOf(record)) { it == PermissionId.NOTIFICATION_LISTENER },
        )
    }

    @Test
    fun `every catalog target is a non-sensitive action`() {
        // Gestures fire without a confirmation step, so nothing dial/ alarm/ flashlight-ish may be offered.
        GestureCatalog.targets.forEach { target ->
            val policy = com.luma.core.actions.ActionPolicy.sensitivityOf(target.action)
            assertEquals("${target.id}", com.luma.core.actions.ActionSensitivity.NORMAL, policy)
        }
    }
}
