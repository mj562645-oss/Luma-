package com.luma.assistant.contract

import com.luma.core.actions.ActionSensitivity
import com.luma.core.actions.GlassPatch
import com.luma.core.actions.LumaAction
import com.luma.core.actions.MediaCommandKind
import com.luma.core.actions.SettingsDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The IPC contract's gatekeeper.
 *
 * Both APKs run exactly this code, so these tests define what a well-formed request is
 * for the whole system — not just for one side of the wire.
 */
class AssistantRequestValidatorTest {

    @Test
    fun `a well formed launch request validates clean`() {
        val request = AssistantRequest(
            requestId = "req-1",
            action = AssistantActionType.LAUNCH_APP,
            parameters = AssistantParameters(packageName = "com.example.app"),
        )

        assertTrue(AssistantRequestValidator.isValid(request))
    }

    @Test
    fun `blank request id is rejected`() {
        val request = AssistantRequest(
            requestId = "",
            action = AssistantActionType.LAUNCH_APP,
            parameters = AssistantParameters(packageName = "com.example.app"),
        )

        assertTrue(AssistantRequestValidator.validate(request).any { it.contains("requestId") })
    }

    @Test
    fun `future contract version is rejected rather than misread`() {
        val request = AssistantRequest(
            requestId = "req-1",
            action = AssistantActionType.PING,
            contractVersion = AssistantContract.VERSION + 1,
        )

        val errors = AssistantRequestValidator.validate(request)

        assertTrue(errors.any { it.contains("Unsupported contract version") })
    }

    @Test
    fun `missing required parameters are rejected`() {
        val request = AssistantRequest(
            requestId = "req-1",
            action = AssistantActionType.LAUNCH_APP,
            parameters = AssistantParameters(),
        )

        val errors = AssistantRequestValidator.validate(request)

        assertTrue(errors.any { it.contains("missing required parameters") })
    }

    @Test
    fun `sensitive actions require an explicit confirmation flag`() {
        val request = AssistantRequest(
            requestId = "req-1",
            action = AssistantActionType.CREATE_ALARM,
            parameters = AssistantParameters(alarmHour = 7, alarmMinute = 30),
            confirmed = false,
        )

        val errors = AssistantRequestValidator.validate(request)

        assertTrue(errors.any { it.contains("requires explicit user confirmation") })
    }

    @Test
    fun `confirmed sensitive action validates clean`() {
        val request = AssistantRequest(
            requestId = "req-1",
            action = AssistantActionType.CREATE_ALARM,
            parameters = AssistantParameters(alarmLabel = "Gym", alarmHour = 7, alarmMinute = 30, alarmDays = setOf(2)),
            confirmed = true,
        )

        assertTrue(AssistantRequestValidator.isValid(request))
    }

    @Test
    fun `ping needs no parameters and is always valid`() {
        val request = AssistantRequest(requestId = "ping-1", action = AssistantActionType.PING)

        assertTrue(AssistantRequestValidator.isValid(request))
        assertNull(request.toLumaAction())
    }

    @Test
    fun `domain payload rules are applied too`() {
        val request = AssistantRequest(
            requestId = "req-1",
            action = AssistantActionType.CREATE_ALARM,
            parameters = AssistantParameters(alarmHour = 25, alarmMinute = 0),
            confirmed = true,
        )

        assertTrue(AssistantRequestValidator.validate(request).any { it.contains("Hour must be between 0 and 23") })
    }
}

class AssistantModelsTest {

    @Test
    fun `every action type maps to a domain action or is explicitly ping`() {
        AssistantActionType.entries.forEach { type ->
            val request = AssistantRequest(requestId = "r", action = type, parameters = fullParameters())
            val mapped = request.toLumaAction()

            if (type == AssistantActionType.PING) {
                assertNull(mapped)
            } else {
                assertNotNull("Action ${type.wireName} did not map to a domain action", mapped)
            }
        }
    }

    @Test
    fun `wire names round trip for actions and statuses`() {
        AssistantActionType.entries.forEach { type ->
            assertEquals(type, AssistantActionType.fromWireNameOrNull(type.wireName))
            assertEquals(type, AssistantActionType.fromWireNameOrNull(type.wireName.uppercase()))
        }
        AssistantStatus.entries.forEach { status ->
            assertEquals(status, AssistantStatus.fromWireNameOrNull(status.wireName))
        }
        assertNull(AssistantActionType.fromWireNameOrNull("rm_rf"))
        assertNull(AssistantStatus.fromWireNameOrNull("yolo"))
    }

    @Test
    fun `glass patch is carried through unchanged`() {
        val patch = GlassPatch(intensity = 0.4f, blur = 0.9f, enabled = false)
        val request = AssistantRequest(
            requestId = "r",
            action = AssistantActionType.UPDATE_APP_GLASS,
            parameters = AssistantParameters(glassPatch = patch),
        )

        val mapped = request.toLumaAction() as LumaAction.UpdateAppGlass

        assertEquals(patch, mapped.patch)
    }

    @Test
    fun `capabilities reflect only what a build actually implements`() {
        val limited = AssistantCapabilities(
            contractVersion = AssistantContract.VERSION,
            supportedActions = setOf(AssistantActionType.PING),
        )

        assertTrue(limited.supports(AssistantActionType.PING))
        assertFalse(limited.supports(AssistantActionType.CREATE_ALARM))
        assertTrue(AssistantCapabilities.FULL.supports(AssistantActionType.LAUNCH_APP))
        assertFalse(AssistantCapabilities.EMPTY.supports(AssistantActionType.PING))
    }

    @Test
    fun `error response factories carry the right status`() {
        assertEquals(
            AssistantStatus.UNSUPPORTED_VERSION,
            AssistantResponse.unsupportedVersion("r", 99).status,
        )
        assertEquals(AssistantStatus.UNAUTHORISED, AssistantResponse.unauthorised("r").status)
        assertEquals(AssistantStatus.REJECTED, AssistantResponse.rejected("r", "bad").status)
        assertEquals(AssistantStatus.FAILED, AssistantResponse.failed("r", "oops").status)
    }

    @Test
    fun `sensitivity classification matches the action policy`() {
        assertEquals(
            ActionSensitivity.SENSITIVE,
            com.luma.core.actions.ActionPolicy.sensitivityOf(LumaAction.OpenDialer("123")),
        )
        assertEquals(
            ActionSensitivity.NORMAL,
            com.luma.core.actions.ActionPolicy.sensitivityOf(
                LumaAction.OpenSettings(SettingsDestination.ABOUT),
            ),
        )
    }

    private fun fullParameters() = AssistantParameters(
        packageName = "com.example.app",
        settingsDestination = SettingsDestination.ABOUT,
        profileName = "BALANCED",
        queryText = "hello",
        dialNumber = "+263700000",
        mediaCommand = MediaCommandKind.PLAY,
        flashlightEnabled = true,
        alarmLabel = "Gym",
        alarmHour = 7,
        alarmMinute = 30,
        alarmDays = setOf(2),
    )
}
