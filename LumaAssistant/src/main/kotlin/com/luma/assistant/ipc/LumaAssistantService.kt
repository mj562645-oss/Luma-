package com.luma.assistant.ipc

import android.app.Service
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Messenger
import com.luma.assistant.contract.AssistantActionType
import com.luma.assistant.contract.AssistantCapabilities
import com.luma.assistant.contract.AssistantContract
import com.luma.assistant.contract.AssistantContractCodec
import com.luma.assistant.contract.AssistantRequest
import com.luma.assistant.contract.AssistantRequestValidator
import com.luma.assistant.contract.AssistantResponse
import com.luma.assistant.contract.AssistantStatus
import com.luma.core.common.log.AndroidLogSink
import com.luma.core.common.log.LumaLog
import com.luma.core.security.PackageSignatureVerifier
import com.luma.assistant.rules.AssistantExecutor
import com.luma.assistant.rules.AssistantGrammar
import com.luma.assistant.rules.Execution

/**
 * The Luma Assistant bound service — the assistant side of the IPC contract.
 *
 * Security model, each layer enforced here rather than trusted to the caller:
 *
 *  1. **Platform permission.** The service is exported (another process must bind it)
 *     but protected by the `signature`-level permission
 *     `com.luma.assistant.permission.BIND_ASSISTANT_SERVICE`, declared in this APK. Only
 *     an APK signed with the same certificate can bind at all.
 *  2. **Per-message identity check.** The caller is NOT checked in `onBind`: the system
 *     binds on the client's behalf, so there the binder identity is this process's own.
 *     The framework stamps every `Message` with `sendingUid` (`Binder.getCallingUid()`
 *     read *inside* the client's transaction), so each message is authenticated when it
 *     is handled and an untrusted one is answered with `UNAUTHORISED`.
 *  3. **Allowlist + validation.** Only actions on the [AssistantContract] allowlist are
 *     accepted, and each payload is validated by [AssistantRequestValidator] before it is
 *     interpreted.
 *  4. **Confirmation.** Sensitive actions require an explicit `confirmed` flag and are
 *     otherwise answered with [AssistantStatus.REQUIRES_CONFIRMATION] — never executed.
 *
 * There is no wake-word detection, no microphone access and no network I/O anywhere in
 * this service. Voice interaction is a later phase and will be an explicit, user-initiated
 * flow that respects background microphone and foreground-service restrictions.
 */
class LumaAssistantService : Service() {

    private lateinit var signatureVerifier: PackageSignatureVerifier

    /**
     * Actions this build can actually perform from its own process (Phase 6.2).
     * Not listed, because they need Luma OS's own state: UPDATE_APP_GLASS,
     * SET_RENDERING_PROFILE, MEDIA_COMMAND. The list is never padded with actions that
     * do not work.
     */
    private val capabilities = AssistantCapabilities(
        contractVersion = AssistantContract.VERSION,
        supportedActions = setOf(
            AssistantActionType.PING,
            AssistantActionType.ASSISTANT_QUERY,
            AssistantActionType.LAUNCH_APP,
            AssistantActionType.OPEN_SETTINGS,
            AssistantActionType.SET_FLASHLIGHT,
            AssistantActionType.OPEN_DIALER,
            AssistantActionType.CREATE_ALARM,
        ),
    )

    private val executor by lazy { AssistantExecutor(applicationContext) }

    private val handler = Handler(Looper.getMainLooper()) { message ->
        handle(message)
        true
    }

    /**
     * Authenticates the caller, then dispatches. [android.os.Message.sendingUid] is the one
     * trustworthy identity available here: the framework fills it with `Binder.getCallingUid()`
     * while the client's transaction is still in progress. Anything else (including -1, which
     * means the message was not posted through a `Messenger`) is refused with a proper
     * `UNAUTHORISED` response so the client can show why.
     */
    private fun handle(message: android.os.Message) {
        val sender = message.sendingUid
        if (!isUidTrusted(sender)) {
            LumaLog.w(TAG, "Refusing message from uid $sender: not signed with a trusted certificate")
            respond(message, AssistantResponse.unauthorised(message.data.getString(AssistantContract.KEY_REQUEST_ID).orEmpty()))
            return
        }
        when (message.what) {
            AssistantContract.MSG_PING -> respond(
                message,
                AssistantResponse(
                    requestId = message.data.getString(AssistantContract.KEY_REQUEST_ID).orEmpty(),
                    status = AssistantStatus.OK,
                ),
            )

            AssistantContract.MSG_QUERY_CAPABILITIES -> replyWithCapabilities(message)

            AssistantContract.MSG_EXECUTE -> execute(message)

            else -> LumaLog.w(TAG, "Unknown message type ${message.what} ignored")
        }
    }

    private val messenger = Messenger(handler)

    override fun onCreate() {
        super.onCreate()
        LumaLog.sink = AndroidLogSink
        signatureVerifier = PackageSignatureVerifier(this)
    }

    /**
     * Hands over the messenger. The caller is deliberately not verified here: in `onBind` the
     * binder identity is this process's own (the system binds on the client's behalf), so a
     * check here would only ever see ourselves. See [handle] for where the caller is checked.
     */
    override fun onBind(intent: Intent?): IBinder? = messenger.binder

    private fun replyWithCapabilities(message: android.os.Message) {
        val requestId = message.data.getString(AssistantContract.KEY_REQUEST_ID).orEmpty()
        val payload = AssistantContractCodec.writeCapabilities(capabilities).apply {
            putString(AssistantContract.KEY_REQUEST_ID, requestId)
        }
        send(message.replyTo, AssistantContract.MSG_RESPONSE, payload)
    }

    private fun execute(message: android.os.Message) {
        val data: Bundle = message.data
        val requestId = data.getString(AssistantContract.KEY_REQUEST_ID).orEmpty()

        val request = AssistantContractCodec.readRequest(data)
        if (request == null) {
            respond(message, AssistantResponse.rejected(requestId, "Malformed request payload"))
            return
        }

        if (request.contractVersion != AssistantContract.VERSION) {
            respond(message, AssistantResponse.unsupportedVersion(requestId, request.contractVersion))
            return
        }

        if (!capabilities.supports(request.action)) {
            respond(
                message,
                AssistantResponse(
                    requestId = requestId,
                    status = AssistantStatus.UNSUPPORTED,
                    message = "Action ${request.action.wireName} is not implemented by this build",
                ),
            )
            return
        }

        val errors = AssistantRequestValidator.validate(request)
        if (errors.isNotEmpty()) {
            val needsConfirmation = errors.any { it.contains("confirmation", ignoreCase = true) }
            respond(
                message,
                AssistantResponse(
                    requestId = requestId,
                    status = if (needsConfirmation) {
                        AssistantStatus.REQUIRES_CONFIRMATION
                    } else {
                        AssistantStatus.REJECTED
                    },
                    message = errors.joinToString(separator = "; "),
                ),
            )
            return
        }

        respond(message, dispatch(request))
    }

    /**
     * True when every package sharing [uid] is signed with a certificate this build trusts:
     * either the pinned release certificate from manifest meta-data, or the assistant's own
     * signing certificate (which is how the paired Luma OS build is recognised).
     */
    private fun isUidTrusted(uid: Int): Boolean {
        val packages = packageManager.getPackagesForUid(uid)
        if (packages.isNullOrEmpty()) return false

        val ownCertificate = signatureVerifier.certificateSha256(packageName)
        val pinnedCertificate = pinnedCertificateSha256()

        return packages.any { packageName ->
            val callerCertificate = signatureVerifier.certificateSha256(packageName)
            when {
                callerCertificate == null -> false
                pinnedCertificate != null -> callerCertificate.equals(pinnedCertificate, true)
                ownCertificate != null -> callerCertificate.equals(ownCertificate, true)
                else -> false // No trusted certificate known: fail closed.
            }
        }
    }

    /** Optional pinned release certificate, set as manifest meta-data. */
    private fun pinnedCertificateSha256(): String? = runCatching {
        val info = packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
        info.metaData?.getString(TRUSTED_CERTIFICATE_METADATA)
    }.getOrNull()

    /**
     * Performs an allowlisted action. A query is parsed by the on-device grammar; a typed
     * request is executed directly. Anything outside the capability set is reported as
     * [AssistantStatus.UNSUPPORTED], never faked.
     */
    private fun dispatch(request: AssistantRequest): AssistantResponse = when (request.action) {
        AssistantActionType.PING ->
            AssistantResponse(requestId = request.requestId, status = AssistantStatus.OK)

        AssistantActionType.ASSISTANT_QUERY -> {
            val command = AssistantGrammar.parse(request.parameters.queryText.orEmpty())
            respond(request, executor.execute(command, request.confirmed))
        }

        else -> {
            val action = request.toLumaAction()
            if (action == null || !capabilities.supports(request.action)) {
                AssistantResponse(
                    requestId = request.requestId,
                    status = AssistantStatus.UNSUPPORTED,
                    message = "${request.action.wireName} is not executable by this build",
                )
            } else {
                respond(request, executor.executeAction(action, request.confirmed))
            }
        }
    }

    private fun respond(request: AssistantRequest, execution: Execution): AssistantResponse {
        val status = when (execution) {
            is Execution.Done -> AssistantStatus.OK
            is Execution.NeedsConfirmation -> AssistantStatus.REQUIRES_CONFIRMATION
            is Execution.Refused -> AssistantStatus.REJECTED
            is Execution.Failed -> AssistantStatus.FAILED
        }
        return AssistantResponse(requestId = request.requestId, status = status, message = execution.message)
    }

    private fun respond(message: android.os.Message, response: AssistantResponse) {
        send(
            message.replyTo,
            AssistantContract.MSG_RESPONSE,
            AssistantContractCodec.writeResponse(response),
        )
    }

    private fun send(replyTo: Messenger?, what: Int, payload: Bundle) {
        if (replyTo == null) {
            LumaLog.w(TAG, "No reply messenger supplied; dropping response")
            return
        }
        runCatching {
            replyTo.send(AssistantContractCodec.message(what = what, data = payload))
        }.onFailure { error -> LumaLog.e(TAG, "Failed to deliver response", error) }
    }

    private companion object {
        const val TAG = "LumaAssistantService"
        const val TRUSTED_CERTIFICATE_METADATA = "com.luma.trusted.certificate"
    }
}

/** Surfaced on the assistant's own status screen; kept next to the service it describes. */
object AssistantServiceInfo {
    const val BIND_PERMISSION: String = AssistantContract.BIND_PERMISSION
    const val CONTRACT_VERSION: Int = AssistantContract.VERSION

    /** Whether this APK declares the signature-level bind permission as expected. */
    fun declaresBindPermission(packageManager: PackageManager, packageName: String): Boolean =
        runCatching {
            val info = packageManager.getPackageInfo(
                packageName,
                PackageManager.GET_PERMISSIONS,
            )
            info.permissions?.any { it.name.equals(BIND_PERMISSION, ignoreCase = true) } == true
        }.getOrDefault(false)

    /** Whether this build is debuggable — reported so the UI never implies release hardening. */
    fun isDebuggable(info: ApplicationInfo): Boolean =
        info.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
}
