package com.luma.assistant.contract

/**
 * The versioned IPC contract between Luma OS (`com.luma.os`) and Luma Assistant
 * (`com.luma.assistant`).
 *
 * Design rules, all enforced by code in this module:
 *  1. **Versioned.** Every request and response carries [VERSION]. A peer on a different
 *     version gets [AssistantStatus.UNSUPPORTED_VERSION] instead of a misread payload.
 *  2. **Typed.** Requests are [AssistantRequest] with an [AssistantActionType] and an
 *     [AssistantParameters] value object — never a string command, never reflection,
 *     never a class name.
 *  3. **Allowlisted.** [AssistantActionType] is a closed enum; an action outside it
 *     cannot be constructed, so there is no "run arbitrary command" path to exploit.
 *  4. **Confirmed.** Sensitive actions are rejected with [AssistantStatus.REQUIRES_CONFIRMATION]
 *     unless the request carries an explicit user confirmation.
 *
 * Transport is a `Messenger` over a bound service, so the wire format is a `Bundle` of
 * primitives only (see [AssistantContractCodec]). No custom `Parcelable` and no AIDL is
 * involved, which keeps both APKs on exactly the same definition of the contract
 * because they share this module.
 */
object AssistantContract {

    /** Bump on any incompatible change to the wire format or the action allowlist. */
    const val VERSION: Int = 1

    // --- transport ------------------------------------------------------

    /** Package that hosts the assistant service. */
    const val SERVICE_PACKAGE: String = "com.luma.assistant"

    /** Fully qualified service class inside [SERVICE_PACKAGE]. */
    const val SERVICE_CLASS: String = "com.luma.assistant.ipc.LumaAssistantService"

    /** Bind action. */
    const val ACTION_BIND: String = "com.luma.assistant.action.BIND"

    /**
     * `signature`-level permission declared by the assistant APK. Only an APK signed with
     * the same certificate as Luma OS can bind — which is the whole point of shipping
     * them as a pair.
     */
    const val BIND_PERMISSION: String = "com.luma.assistant.permission.BIND_ASSISTANT_SERVICE"

    // --- message types (Messenger.what) ----------------------------------

    /** Liveness + version negotiation. Always safe to answer. */
    const val MSG_PING: Int = 1

    /** Ask which actions this peer implements. */
    const val MSG_QUERY_CAPABILITIES: Int = 2

    /** Execute an allowlisted action. */
    const val MSG_EXECUTE: Int = 3

    /** Reply to any of the above. */
    const val MSG_RESPONSE: Int = 4

    // --- Bundle keys -----------------------------------------------------

    const val KEY_CONTRACT_VERSION = "contract_version"
    const val KEY_REQUEST_ID = "request_id"
    const val KEY_ACTION = "action"
    const val KEY_STATUS = "status"
    const val KEY_MESSAGE = "message"
    const val KEY_CONFIRMED = "confirmed"

    const val KEY_PARAM_PACKAGE_NAME = "param_package_name"
    const val KEY_PARAM_SETTINGS_DESTINATION = "param_settings_destination"
    const val KEY_PARAM_PROFILE_NAME = "param_profile_name"
    const val KEY_PARAM_QUERY_TEXT = "param_query_text"
    const val KEY_PARAM_DIAL_NUMBER = "param_dial_number"
    const val KEY_PARAM_MEDIA_COMMAND = "param_media_command"
    const val KEY_PARAM_FLASHLIGHT_ENABLED = "param_flashlight_enabled"

    const val KEY_PARAM_ALARM_LABEL = "param_alarm_label"
    const val KEY_PARAM_ALARM_HOUR = "param_alarm_hour"
    const val KEY_PARAM_ALARM_MINUTE = "param_alarm_minute"
    const val KEY_PARAM_ALARM_DAYS = "param_alarm_days"

    const val KEY_PARAM_GLASS_ENABLED = "param_glass_enabled"
    const val KEY_PARAM_GLASS_INTENSITY = "param_glass_intensity"
    const val KEY_PARAM_GLASS_BLUR = "param_glass_blur"
    const val KEY_PARAM_GLASS_TRANSPARENCY = "param_glass_transparency"
    const val KEY_PARAM_GLASS_REFRACTION = "param_glass_refraction"
    const val KEY_PARAM_GLASS_EDGE_HIGHLIGHTS = "param_glass_edge_highlights"
    const val KEY_PARAM_GLASS_DYNAMIC_TINT = "param_glass_dynamic_tint"

    const val KEY_CAPABILITIES_ACTIONS = "capabilities_actions"

    /** Response-side capability descriptor key. */
    const val KEY_SUPPORTED_ACTIONS: String = KEY_CAPABILITIES_ACTIONS

    // --- reply Messenger -------------------------------------------------

    /** Key under which the requesting side supplies its reply `Messenger`. */
    const val KEY_REPLY_MESSENGER = "reply_messenger"
}
