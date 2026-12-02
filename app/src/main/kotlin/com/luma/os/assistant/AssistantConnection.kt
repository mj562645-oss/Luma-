package com.luma.os.assistant

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Messenger
import com.luma.assistant.contract.AssistantCapabilities
import com.luma.assistant.contract.AssistantRequest
import com.luma.assistant.contract.AssistantResponse
import com.luma.assistant.contract.AssistantStatus
import com.luma.assistant.contract.AssistantContract
import com.luma.assistant.contract.AssistantContractCodec
import com.luma.core.common.log.LumaLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull

/** What the Luma OS side knows about the installed Luma Assistant. */
enum class AssistantConnectionStatus {
    /** The assistant APK is not installed (or not visible to this package). */
    NOT_INSTALLED,

    /** Binding succeeded; waiting for the first reply. */
    CONNECTING,

    CONNECTED,

    /** Bound, but the assistant speaks a different contract version. */
    VERSION_MISMATCH,

    ERROR,
}

/**
 * Luma OS side of the assistant IPC contract.
 *
 * Binding is explicit and always initiated by Luma OS; the assistant never starts
 * itself. The connection is torn down with the composition, so an idle Luma holds no
 * binder and no process link to the assistant.
 *
 * The service is protected by a `signature`-level permission, so on a device where the
 * two APKs are not signed with the same certificate `bindService` simply returns false
 * and the status stays [AssistantConnectionStatus.NOT_INSTALLED] — no crash, no retry
 * loop.
 */
class AssistantConnection(private val context: Context) {

    private val _status = MutableStateFlow(AssistantConnectionStatus.NOT_INSTALLED)
    val status: StateFlow<AssistantConnectionStatus> = _status.asStateFlow()

    private val _capabilities = MutableStateFlow<AssistantCapabilities?>(null)
    val capabilities: StateFlow<AssistantCapabilities?> = _capabilities.asStateFlow()

    private var serviceMessenger: Messenger? = null
    private var bound = false

    /** Requests awaiting their reply, by request id. Completed on the main thread. */
    private val pending = java.util.concurrent.ConcurrentHashMap<String, CompletableDeferred<AssistantResponse>>()

    private val replyHandler = Handler(Looper.getMainLooper()) { message ->
        if (message.what == AssistantContract.MSG_RESPONSE) {
            val data: Bundle = message.data
            val response = AssistantContractCodec.readResponse(data)
            val awaited = response?.requestId?.let(pending::remove)
            if (awaited != null && response != null) awaited.complete(response) else handleResponse(data)
        }
        true
    }

    private val replyMessenger = Messenger(replyHandler)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            serviceMessenger = service?.let(::Messenger)
            _status.value = AssistantConnectionStatus.CONNECTING
            queryCapabilities()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            serviceMessenger = null
            _capabilities.value = null
            _status.value = AssistantConnectionStatus.ERROR
        }

        override fun onBindingDied(name: ComponentName?) {
            unbind()
            _status.value = AssistantConnectionStatus.ERROR
        }

        override fun onNullBinding(name: ComponentName?) {
            _status.value = AssistantConnectionStatus.ERROR
        }
    }

    /** Idempotent. Safe to call from any thread; binding happens on the caller's thread. */
    fun connect() {
        if (bound) return
        val intent = Intent(AssistantContract.ACTION_BIND).setClassName(
            AssistantContract.SERVICE_PACKAGE,
            AssistantContract.SERVICE_CLASS,
        )
        val ok = runCatching {
            context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }.getOrElse { error ->
            LumaLog.w(TAG, "Assistant bind rejected")
            _status.value = AssistantConnectionStatus.NOT_INSTALLED
            return
        }
        bound = ok
        if (!ok) {
            LumaLog.i(TAG, "Luma Assistant is not installed or not signed with a trusted certificate")
            _status.value = AssistantConnectionStatus.NOT_INSTALLED
        }
    }

    fun disconnect() {
        unbind()
        _status.value = AssistantConnectionStatus.NOT_INSTALLED
        _capabilities.value = null
    }

    private fun unbind() {
        if (bound) {
            runCatching { context.unbindService(connection) }
            bound = false
        }
        serviceMessenger = null
    }

    /**
     * Sends one request and waits for its reply. `null` when the assistant is not bound,
     * the message could not be sent, or no reply arrived within [timeoutMillis] — the
     * caller reports that as "unavailable" rather than guessing an outcome.
     *
     * A reply to [AssistantStatus.REQUIRES_CONFIRMATION] is final for that request: the
     * OS side must ask the user and send the request again with `confirmed = true`.
     */
    suspend fun execute(request: AssistantRequest, timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS): AssistantResponse? {
        val messenger = serviceMessenger ?: return null
        val awaited = CompletableDeferred<AssistantResponse>()
        pending[request.requestId] = awaited
        val payload = AssistantContractCodec.writeRequest(request, replyMessenger)
        val sent = runCatching {
            messenger.send(AssistantContractCodec.message(what = AssistantContract.MSG_EXECUTE, data = payload, replyTo = replyMessenger))
        }.isSuccess
        if (!sent) {
            pending.remove(request.requestId)
            return null
        }
        return try {
            withTimeoutOrNull(timeoutMillis) { awaited.await() }
        } finally {
            pending.remove(request.requestId)
        }
    }

    private fun queryCapabilities() {
        val messenger = serviceMessenger ?: return
        val payload = Bundle().apply {
            putInt(AssistantContract.KEY_CONTRACT_VERSION, AssistantContract.VERSION)
        }
        runCatching {
            messenger.send(
                AssistantContractCodec.message(
                    what = AssistantContract.MSG_QUERY_CAPABILITIES,
                    data = payload,
                    replyTo = replyMessenger,
                ),
            )
        }.onFailure { error ->
            LumaLog.e(TAG, "Capability query failed", error)
            _status.value = AssistantConnectionStatus.ERROR
        }
    }

    private fun handleResponse(data: Bundle) {
        val capabilities = AssistantContractCodec.readCapabilities(data)
        if (capabilities == null) {
            _status.value = AssistantConnectionStatus.ERROR
            return
        }
        _capabilities.value = capabilities
        _status.value = if (capabilities.contractVersion == AssistantContract.VERSION) {
            AssistantConnectionStatus.CONNECTED
        } else {
            AssistantConnectionStatus.VERSION_MISMATCH
        }
    }

    private companion object {
        const val TAG = "AssistantConnection"
        const val DEFAULT_TIMEOUT_MILLIS = 4_000L
    }
}
