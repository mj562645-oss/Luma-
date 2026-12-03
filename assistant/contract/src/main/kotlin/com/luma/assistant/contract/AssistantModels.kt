package com.luma.assistant.contract

import com.luma.core.actions.GlassPatch
import com.luma.core.actions.LumaAction
import com.luma.core.actions.MediaCommandKind
import com.luma.core.actions.SettingsDestination

/**
 * The closed allowlist of actions the assistant may perform.
 *
 * Every entry maps to exactly one [LumaAction]. Adding an entry here is a contract
 * change and requires bumping [AssistantContract.VERSION].
 */
enum class AssistantActionType(val wireName: String) {
    PING("ping"),
    LAUNCH_APP("launch_app"),
    OPEN_SETTINGS("open_settings"),
    UPDATE_APP_GLASS("update_app_glass"),
    SET_RENDERING_PROFILE("set_rendering_profile"),
    CREATE_ALARM("create_alarm"),
    OPEN_DIALER("open_dialer"),
    MEDIA_COMMAND("media_command"),
    SET_FLASHLIGHT("set_flashlight"),
    ASSISTANT_QUERY("assistant_query"),
    ;

    companion object {
        fun fromWireNameOrNull(name: String?): AssistantActionType? =
            entries.firstOrNull { it.wireName.equals(name, ignoreCase = true) }
    }
}

/** Result of a request. */
enum class AssistantStatus(val wireName: String) {
    OK("ok"),
    /** The action needs an explicit user confirmation that was not supplied. */
    REQUIRES_CONFIRMATION("requires_confirmation"),
    /** The payload was malformed or the action is not on the allowlist. */
    REJECTED("rejected"),
    /** The peer is on an incompatible contract version. */
    UNSUPPORTED_VERSION("unsupported_version"),
    /** The caller failed the signature/permission check. */
    UNAUTHORISED("unauthorised"),
    /** The action is known but this device cannot perform it. */
    UNSUPPORTED("unsupported"),
    FAILED("failed"),
    ;

    companion object {
        fun fromWireNameOrNull(name: String?): AssistantStatus? =
            entries.firstOrNull { it.wireName.equals(name, ignoreCase = true) }
    }
}

/**
 * Typed parameters for an [AssistantRequest].
 *
 * One value object instead of one class per action: the codec only ever reads the
 * fields that [AssistantRequest.action] actually uses, and the validator rejects a
 * request whose required fields are missing.
 */
data class AssistantParameters(
    val packageName: String? = null,
    val settingsDestination: SettingsDestination? = null,
    val profileName: String? = null,
    val queryText: String? = null,
    val dialNumber: String? = null,
    val mediaCommand: MediaCommandKind? = null,
    val flashlightEnabled: Boolean? = null,
    val alarmLabel: String? = null,
    val alarmHour: Int? = null,
    val alarmMinute: Int? = null,
    val alarmDays: Set<Int> = emptySet(),
    val glassPatch: GlassPatch = GlassPatch(),
)

/** A typed, allowlisted, versioned request. */
data class AssistantRequest(
    val requestId: String,
    val action: AssistantActionType,
    val parameters: AssistantParameters = AssistantParameters(),
    val contractVersion: Int = AssistantContract.VERSION,
    /** Must be `true` for any [com.luma.core.actions.ActionSensitivity.SENSITIVE] action. */
    val confirmed: Boolean = false,
) {
    /**
     * Converts to the internal [LumaAction], or `null` when the parameters do not
     * describe a valid action. This is the only place the wire form is turned into a
     * domain action.
     */
    fun toLumaAction(): LumaAction? = when (action) {
        AssistantActionType.LAUNCH_APP ->
            parameters.packageName?.takeIf { it.isNotBlank() }?.let { LumaAction.LaunchApp(it) }

        AssistantActionType.OPEN_SETTINGS ->
            LumaAction.OpenSettings(parameters.settingsDestination ?: SettingsDestination.APP_GLASS)

        AssistantActionType.UPDATE_APP_GLASS ->
            LumaAction.UpdateAppGlass(parameters.glassPatch)

        AssistantActionType.SET_RENDERING_PROFILE ->
            parameters.profileName?.takeIf { it.isNotBlank() }
                ?.let { LumaAction.SetRenderingProfile(it) }

        AssistantActionType.CREATE_ALARM -> {
            val hour = parameters.alarmHour
            val minute = parameters.alarmMinute
            if (hour == null || minute == null) {
                null
            } else {
                LumaAction.CreateAlarm(
                    label = parameters.alarmLabel,
                    hour = hour,
                    minute = minute,
                    days = parameters.alarmDays,
                )
            }
        }

        AssistantActionType.OPEN_DIALER ->
            parameters.dialNumber?.takeIf { it.isNotBlank() }?.let { LumaAction.OpenDialer(it) }

        AssistantActionType.MEDIA_COMMAND ->
            parameters.mediaCommand?.let { LumaAction.MediaCommand(it) }

        AssistantActionType.SET_FLASHLIGHT ->
            parameters.flashlightEnabled?.let { LumaAction.SetFlashlight(it) }

        AssistantActionType.ASSISTANT_QUERY ->
            parameters.queryText?.takeIf { it.isNotBlank() }?.let { LumaAction.AssistantQuery(it) }

        // PING is a transport-level message; it has no domain action.
        AssistantActionType.PING -> null
    }
}

/** A typed response. */
data class AssistantResponse(
    val requestId: String,
    val status: AssistantStatus,
    val contractVersion: Int = AssistantContract.VERSION,
    val message: String? = null,
) {
    companion object {
        fun unsupportedVersion(requestId: String, peerVersion: Int) = AssistantResponse(
            requestId = requestId,
            status = AssistantStatus.UNSUPPORTED_VERSION,
            message = "Peer contract version $peerVersion is not supported " +
                "(this build speaks ${AssistantContract.VERSION})",
        )

        fun unauthorised(requestId: String) = AssistantResponse(
            requestId = requestId,
            status = AssistantStatus.UNAUTHORISED,
            message = "Caller signature could not be verified",
        )

        fun rejected(requestId: String, reason: String) = AssistantResponse(
            requestId = requestId,
            status = AssistantStatus.REJECTED,
            message = reason,
        )

        fun failed(requestId: String, reason: String) = AssistantResponse(
            requestId = requestId,
            status = AssistantStatus.FAILED,
            message = reason,
        )
    }
}

/**
 * What a peer reports it can do.
 *
 * Luma OS binds, asks for capabilities, and only then enables assistant actions in the
 * UI — so the UI never advertises something the installed assistant cannot do.
 */
data class AssistantCapabilities(
    val contractVersion: Int,
    val supportedActions: Set<AssistantActionType>,
) {
    fun supports(action: AssistantActionType): Boolean = action in supportedActions

    companion object {
        /** Every action a fully featured Luma Assistant build implements. */
        val FULL: AssistantCapabilities = AssistantCapabilities(
            contractVersion = AssistantContract.VERSION,
            supportedActions = AssistantActionType.entries.toSet(),
        )

        val EMPTY: AssistantCapabilities = AssistantCapabilities(
            contractVersion = AssistantContract.VERSION,
            supportedActions = emptySet(),
        )
    }
}
