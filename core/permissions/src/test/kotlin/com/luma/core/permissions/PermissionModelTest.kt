package com.luma.core.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The permission model is the part of the architecture that stops Luma from lying about
 * what it can do, so its invariants are pinned here.
 */
class PermissionModelTest {

    @Test
    fun `every permission declares how it is granted`() {
        PermissionId.entries.forEach { id ->
            assertNotNull(id.title)
            assertTrue("Rationale must explain the permission: ${id.name}", id.rationale.length > 20)
            when (id.kind) {
                PermissionKind.RUNTIME -> assertNotNull("Runtime permission needs a manifest name", id.androidPermission)
                PermissionKind.SPECIAL_SETTINGS -> assertNotNull("Special permission needs a settings screen", id.settingsAction)
                PermissionKind.NONE -> Unit
            }
        }
    }

    @Test
    fun `runtime permissions use the standard dialog and never a settings screen`() {
        val runtime = PermissionId.entries.filter { it.kind == PermissionKind.RUNTIME }

        assertTrue(runtime.isNotEmpty())
        runtime.forEach { assertNull(it.settingsAction) }
    }

    @Test
    fun `special permissions point at a real settings screen`() {
        val special = PermissionId.entries.filter { it.kind == PermissionKind.SPECIAL_SETTINGS }

        assertTrue(special.isNotEmpty())
        special.forEach { assertTrue(it.settingsAction!!.startsWith("android.")) }
    }

    @Test
    fun `no permission asks for accessibility service`() {
        // Product rule: accessibility is never used as a general-purpose modification hook.
        PermissionId.entries.forEach { id ->
            val name = id.androidPermission ?: ""
            assertFalse("Accessibility must never be requested", name.contains("ACCESSIBILITY"))
        }
    }

    @Test
    fun `granted and not required are usable`() {
        assertTrue(PermissionStatus.GRANTED.isUsable)
        assertTrue(PermissionStatus.NOT_REQUIRED.isUsable)
        assertFalse(PermissionStatus.DENIED.isUsable)
        assertFalse(PermissionStatus.DENIED_PERMANENTLY.isUsable)
        assertFalse(PermissionStatus.UNAVAILABLE.isUsable)
    }

    @Test
    fun `permanently denied permissions require the settings screen`() {
        val state = PermissionState(
            id = PermissionId.POST_NOTIFICATIONS,
            status = PermissionStatus.DENIED_PERMANENTLY,
        )

        assertTrue(state.requiresSettingsScreen)
        assertFalse(state.isGranted)
    }

    @Test
    fun `denied special permission requires the settings screen`() {
        val state = PermissionState(
            id = PermissionId.DISPLAY_OVER_OTHER_APPS,
            status = PermissionStatus.DENIED,
        )

        assertTrue(state.requiresSettingsScreen)
    }

    @Test
    fun `denied runtime permission does not claim a settings screen`() {
        val state = PermissionState(
            id = PermissionId.CAMERA,
            status = PermissionStatus.DENIED,
        )

        assertFalse(state.requiresSettingsScreen)
    }

    @Test
    fun `unavailable permission is distinguishable from denied`() {
        val unavailable = PermissionState(
            id = PermissionId.SCHEDULE_EXACT_ALARM,
            status = PermissionStatus.UNAVAILABLE,
        )

        assertEquals(PermissionStatus.UNAVAILABLE, unavailable.status)
        assertFalse(unavailable.isGranted)
    }
}
