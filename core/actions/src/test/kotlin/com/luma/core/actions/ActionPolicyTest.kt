package com.luma.core.actions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The action allowlist and its confirmation policy.
 *
 * These rules are what stops "the assistant can run arbitrary commands" from being true:
 * there is no action type for it, and every sensitive action is refused without an
 * explicit confirmation.
 */
class ActionPolicyTest {

    @Test
    fun `every luma action has a defined sensitivity`() {
        val actions: List<LumaAction> = listOf(
            LumaAction.LaunchApp("com.example"),
            LumaAction.OpenSettings(SettingsDestination.ABOUT),
            LumaAction.UpdateAppGlass(GlassPatch(intensity = 0.5f)),
            LumaAction.SetRenderingProfile("BALANCED"),
            LumaAction.CreateAlarm(null, 7, 30, setOf(1)),
            LumaAction.OpenDialer("+2637000000"),
            LumaAction.MediaCommand(MediaCommandKind.PLAY),
            LumaAction.SetFlashlight(true),
            LumaAction.AssistantQuery("hello"),
        )

        actions.forEach { action ->
            val sensitivity = ActionPolicy.sensitivityOf(action)
            assertTrue(sensitivity == ActionSensitivity.NORMAL || sensitivity == ActionSensitivity.SENSITIVE)
        }
    }

    @Test
    fun `world changing actions are sensitive`() {
        assertEquals(ActionSensitivity.SENSITIVE, ActionPolicy.sensitivityOf(LumaAction.CreateAlarm(null, 6, 0, emptySet())))
        assertEquals(ActionSensitivity.SENSITIVE, ActionPolicy.sensitivityOf(LumaAction.OpenDialer("123")))
        assertEquals(ActionSensitivity.SENSITIVE, ActionPolicy.sensitivityOf(LumaAction.SetFlashlight(true)))
    }

    @Test
    fun `in-app actions are not sensitive`() {
        assertEquals(ActionSensitivity.NORMAL, ActionPolicy.sensitivityOf(LumaAction.LaunchApp("com.example")))
        assertEquals(ActionSensitivity.NORMAL, ActionPolicy.sensitivityOf(LumaAction.OpenSettings(SettingsDestination.ABOUT)))
        assertEquals(ActionSensitivity.NORMAL, ActionPolicy.sensitivityOf(LumaAction.MediaCommand(MediaCommandKind.NEXT)))
    }

    @Test
    fun `sensitive action without confirmation is refused`() {
        val result = ActionPolicy.authorise(LumaAction.CreateAlarm("Gym", 6, 30, setOf(2)), confirmed = false)

        assertEquals(ActionResult.RequiresConfirmation, result)
    }

    @Test
    fun `sensitive action with confirmation is allowed`() {
        val result = ActionPolicy.authorise(LumaAction.CreateAlarm("Gym", 6, 30, setOf(2)), confirmed = true)

        assertTrue(result is ActionResult.Success)
    }

    @Test
    fun `invalid payload is rejected before the confirmation check`() {
        val result = ActionPolicy.authorise(LumaAction.CreateAlarm("Gym", 25, 30, emptySet()), confirmed = true)

        assertTrue(result is ActionResult.Rejected)
    }

    @Test
    fun `validation catches every malformed payload`() {
        assertEquals("Package name is empty", ActionPolicy.validate(LumaAction.LaunchApp("")))
        assertEquals("No glass values supplied", ActionPolicy.validate(LumaAction.UpdateAppGlass(GlassPatch())))
        assertEquals("Profile name is empty", ActionPolicy.validate(LumaAction.SetRenderingProfile(" ")))
        assertEquals("Hour must be between 0 and 23", ActionPolicy.validate(LumaAction.CreateAlarm(null, 24, 0, emptySet())))
        assertEquals("Minute must be between 0 and 59", ActionPolicy.validate(LumaAction.CreateAlarm(null, 10, 60, emptySet())))
        assertEquals(
            "Days must be ISO days between 1 and 7",
            ActionPolicy.validate(LumaAction.CreateAlarm(null, 10, 0, setOf(9))),
        )
        assertEquals("Number is empty", ActionPolicy.validate(LumaAction.OpenDialer("")))
        assertEquals("Query is empty", ActionPolicy.validate(LumaAction.AssistantQuery("")))
    }

    @Test
    fun `well formed payloads validate clean`() {
        assertNull(ActionPolicy.validate(LumaAction.LaunchApp("com.example.app")))
        assertNull(ActionPolicy.validate(LumaAction.CreateAlarm("Gym", 7, 15, setOf(1, 3, 5))))
        assertNull(ActionPolicy.validate(LumaAction.OpenDialer("+263 4 700000")))
        assertNull(ActionPolicy.validate(LumaAction.MediaCommand(MediaCommandKind.TOGGLE)))
    }

    @Test
    fun `glass patch reports whether it carries anything`() {
        assertTrue(GlassPatch().isEmpty)
        assertFalse(GlassPatch(blur = 0.4f).isEmpty)
        assertFalse(GlassPatch(enabled = false).isEmpty)
    }
}
