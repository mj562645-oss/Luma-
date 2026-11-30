package com.luma.assistant.contract

import android.os.Bundle
import android.os.Message
import android.os.Messenger
import com.luma.core.actions.GlassPatch
import com.luma.core.actions.MediaCommandKind
import com.luma.core.actions.SettingsDestination

/**
 * Bundle ⇄ model codec for the assistant IPC contract.
 *
 * Only primitives and `String`/`int[]` arrays are written, so both processes can read
 * the payload without sharing a custom `Parcelable` class loader. Every read is guarded:
 * a malformed or tampered bundle decodes to `null` instead of throwing in the binder
 * thread.
 */
object AssistantContractCodec {

    // --- requests -------------------------------------------------------

    fun writeRequest(request: AssistantRequest, replyMessenger: Messenger? = null): Bundle =
        Bundle().apply {
            putInt(AssistantContract.KEY_CONTRACT_VERSION, request.contractVersion)
            putString(AssistantContract.KEY_REQUEST_ID, request.requestId)
            putString(AssistantContract.KEY_ACTION, request.action.wireName)
            putBoolean(AssistantContract.KEY_CONFIRMED, request.confirmed)

            val p = request.parameters
            p.packageName?.let { putString(AssistantContract.KEY_PARAM_PACKAGE_NAME, it) }
            p.settingsDestination?.let {
                putString(AssistantContract.KEY_PARAM_SETTINGS_DESTINATION, it.name)
            }
            p.profileName?.let { putString(AssistantContract.KEY_PARAM_PROFILE_NAME, it) }
            p.queryText?.let { putString(AssistantContract.KEY_PARAM_QUERY_TEXT, it) }
            p.dialNumber?.let { putString(AssistantContract.KEY_PARAM_DIAL_NUMBER, it) }
            p.mediaCommand?.let { putString(AssistantContract.KEY_PARAM_MEDIA_COMMAND, it.name) }
            p.flashlightEnabled?.let { putBoolean(AssistantContract.KEY_PARAM_FLASHLIGHT_ENABLED, it) }
            p.alarmLabel?.let { putString(AssistantContract.KEY_PARAM_ALARM_LABEL, it) }
            p.alarmHour?.let { putInt(AssistantContract.KEY_PARAM_ALARM_HOUR, it) }
            p.alarmMinute?.let { putInt(AssistantContract.KEY_PARAM_ALARM_MINUTE, it) }
            if (p.alarmDays.isNotEmpty()) {
                putIntArray(AssistantContract.KEY_PARAM_ALARM_DAYS, p.alarmDays.toIntArray())
            }

            val patch = p.glassPatch
            patch.enabled?.let { putBoolean(AssistantContract.KEY_PARAM_GLASS_ENABLED, it) }
            patch.intensity?.let { putFloat(AssistantContract.KEY_PARAM_GLASS_INTENSITY, it) }
            patch.blur?.let { putFloat(AssistantContract.KEY_PARAM_GLASS_BLUR, it) }
            patch.transparency?.let { putFloat(AssistantContract.KEY_PARAM_GLASS_TRANSPARENCY, it) }
            patch.refraction?.let { putFloat(AssistantContract.KEY_PARAM_GLASS_REFRACTION, it) }
            patch.edgeHighlights?.let {
                putFloat(AssistantContract.KEY_PARAM_GLASS_EDGE_HIGHLIGHTS, it)
            }
            patch.dynamicTint?.let { putFloat(AssistantContract.KEY_PARAM_GLASS_DYNAMIC_TINT, it) }

            if (replyMessenger != null) {
                putParcelable(AssistantContract.KEY_REPLY_MESSENGER, replyMessenger)
            }
        }

    /** Returns `null` when the bundle is not a well-formed request. */
    fun readRequest(bundle: Bundle?): AssistantRequest? {
        if (bundle == null) return null
        return runCatching {
            val action = AssistantActionType.fromWireNameOrNull(
                bundle.getString(AssistantContract.KEY_ACTION),
            ) ?: return null

            val parameters = AssistantParameters(
                packageName = bundle.getString(AssistantContract.KEY_PARAM_PACKAGE_NAME),
                settingsDestination = SettingsDestination.entries.firstOrNull {
                    it.name == bundle.getString(AssistantContract.KEY_PARAM_SETTINGS_DESTINATION)
                },
                profileName = bundle.getString(AssistantContract.KEY_PARAM_PROFILE_NAME),
                queryText = bundle.getString(AssistantContract.KEY_PARAM_QUERY_TEXT),
                dialNumber = bundle.getString(AssistantContract.KEY_PARAM_DIAL_NUMBER),
                mediaCommand = MediaCommandKind.entries.firstOrNull {
                    it.name == bundle.getString(AssistantContract.KEY_PARAM_MEDIA_COMMAND)
                },
                flashlightEnabled = optionalBoolean(bundle, AssistantContract.KEY_PARAM_FLASHLIGHT_ENABLED),
                alarmLabel = bundle.getString(AssistantContract.KEY_PARAM_ALARM_LABEL),
                alarmHour = optionalInt(bundle, AssistantContract.KEY_PARAM_ALARM_HOUR),
                alarmMinute = optionalInt(bundle, AssistantContract.KEY_PARAM_ALARM_MINUTE),
                alarmDays = bundle.getIntArray(AssistantContract.KEY_PARAM_ALARM_DAYS)
                    ?.toSet()
                    .orEmpty(),
                glassPatch = GlassPatch(
                    enabled = optionalBoolean(bundle, AssistantContract.KEY_PARAM_GLASS_ENABLED),
                    intensity = optionalFloat(bundle, AssistantContract.KEY_PARAM_GLASS_INTENSITY),
                    blur = optionalFloat(bundle, AssistantContract.KEY_PARAM_GLASS_BLUR),
                    transparency = optionalFloat(bundle, AssistantContract.KEY_PARAM_GLASS_TRANSPARENCY),
                    refraction = optionalFloat(bundle, AssistantContract.KEY_PARAM_GLASS_REFRACTION),
                    edgeHighlights = optionalFloat(
                        bundle,
                        AssistantContract.KEY_PARAM_GLASS_EDGE_HIGHLIGHTS,
                    ),
                    dynamicTint = optionalFloat(bundle, AssistantContract.KEY_PARAM_GLASS_DYNAMIC_TINT),
                ),
            )

            AssistantRequest(
                requestId = bundle.getString(AssistantContract.KEY_REQUEST_ID).orEmpty(),
                action = action,
                parameters = parameters,
                contractVersion = bundle.getInt(
                    AssistantContract.KEY_CONTRACT_VERSION,
                    -1,
                ),
                confirmed = bundle.getBoolean(AssistantContract.KEY_CONFIRMED, false),
            )
        }.getOrNull()
    }

    fun replyMessengerOf(bundle: Bundle?): Messenger? {
        if (bundle == null) return null
        return runCatching {
            bundle.getParcelable<Messenger>(AssistantContract.KEY_REPLY_MESSENGER)
        }.getOrNull()
    }

    // --- responses ------------------------------------------------------

    fun writeResponse(response: AssistantResponse): Bundle = Bundle().apply {
        putInt(AssistantContract.KEY_CONTRACT_VERSION, response.contractVersion)
        putString(AssistantContract.KEY_REQUEST_ID, response.requestId)
        putString(AssistantContract.KEY_STATUS, response.status.wireName)
        response.message?.let { putString(AssistantContract.KEY_MESSAGE, it) }
    }

    /** Returns `null` when the bundle is not a well-formed response. */
    fun readResponse(bundle: Bundle?): AssistantResponse? {
        if (bundle == null) return null
        return runCatching {
            AssistantResponse(
                requestId = bundle.getString(AssistantContract.KEY_REQUEST_ID).orEmpty(),
                status = AssistantStatus.fromWireNameOrNull(
                    bundle.getString(AssistantContract.KEY_STATUS),
                ) ?: return null,
                contractVersion = bundle.getInt(AssistantContract.KEY_CONTRACT_VERSION, -1),
                message = bundle.getString(AssistantContract.KEY_MESSAGE),
            )
        }.getOrNull()
    }

    // --- capabilities ---------------------------------------------------

    fun writeCapabilities(capabilities: AssistantCapabilities): Bundle = Bundle().apply {
        putInt(AssistantContract.KEY_CONTRACT_VERSION, capabilities.contractVersion)
        putStringArrayList(
            AssistantContract.KEY_CAPABILITIES_ACTIONS,
            ArrayList(capabilities.supportedActions.map { it.wireName }),
        )
    }

    fun readCapabilities(bundle: Bundle?): AssistantCapabilities? {
        if (bundle == null) return null
        return runCatching {
            val names = bundle.getStringArrayList(AssistantContract.KEY_CAPABILITIES_ACTIONS).orEmpty()
            AssistantCapabilities(
                contractVersion = bundle.getInt(AssistantContract.KEY_CONTRACT_VERSION, -1),
                supportedActions = names.mapNotNull { AssistantActionType.fromWireNameOrNull(it) }.toSet(),
            )
        }.getOrNull()
    }

    /** Wraps a payload as the `Message` a `Messenger` sends. */
    fun message(what: Int, data: Bundle, replyTo: Messenger? = null): Message =
        Message.obtain(null, what).apply {
            this.data = data
            this.replyTo = replyTo
        }

    // --- optional readers -----------------------------------------------

    private fun optionalInt(bundle: Bundle, key: String): Int? =
        if (bundle.containsKey(key)) bundle.getInt(key) else null

    private fun optionalFloat(bundle: Bundle, key: String): Float? =
        if (bundle.containsKey(key)) bundle.getFloat(key) else null

    private fun optionalBoolean(bundle: Bundle, key: String): Boolean? =
        if (bundle.containsKey(key)) bundle.getBoolean(key) else null
}
