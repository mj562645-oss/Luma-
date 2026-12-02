package com.luma.integrations.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.luma.core.actions.ActionResult
import com.luma.core.actions.LumaAction
import com.luma.core.common.log.LumaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference

/** How a fired scheduled action reaches the dispatcher; installed once by the app. */
fun interface ScheduledActionHandler {
    /** Returns the dispatch outcome so the receiver can log it. */
    suspend fun handle(action: LumaAction): ActionResult
}

/**
 * Receives Luma's own timed wake-ups and hands them to the installed [ScheduledActionHandler].
 *
 * Not exported: only [AndroidActionScheduler] builds the matching `PendingIntent`. No
 * handler installed (the process came up for the broadcast before the graph did) or a
 * payload that does not decode → nothing happens; both are logged, never guessed.
 */
class ScheduledActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        val extras = intent.extras
        val fields = ScheduledActionCodec.run {
            listOf(KEY_TYPE, KEY_PROFILE, KEY_DESTINATION).associateWith { key -> extras?.get(key) }
        }
        val action = ScheduledActionCodec.decode(fields)
        val handler = handlerRef.get()
        if (action == null || handler == null) {
            LumaLog.w(TAG, "Ignored scheduled action '$id': " + (if (action == null) "unknown payload" else "no handler installed"))
            return
        }
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                when (val result = handler.handle(action.toLumaAction())) {
                    is ActionResult.Success -> LumaLog.d(TAG, "Scheduled action '$id' applied")
                    is ActionResult.Rejected -> LumaLog.w(TAG, "Scheduled action '$id' rejected: ${result.reason}")
                    is ActionResult.Failed -> LumaLog.w(TAG, "Scheduled action '$id' failed: ${result.reason}")
                    ActionResult.RequiresConfirmation -> LumaLog.w(TAG, "Scheduled action '$id' needs confirmation; skipped")
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.luma.os.action.SCHEDULED_ACTION"
        const val EXTRA_ID = "scheduled_id"

        private const val TAG = "ScheduledActionReceiver"
        private val handlerRef = AtomicReference<ScheduledActionHandler?>(null)

        fun install(handler: ScheduledActionHandler) {
            handlerRef.set(handler)
        }
    }
}
