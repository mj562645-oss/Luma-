package com.luma.core.database.gestures

import com.luma.core.database.LumaDatabase
import com.luma.core.database.entity.GestureBindingEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * One stored gesture → action binding, in the storage vocabulary (strings): the action
 * allowlist lives in `core:actions`, which this module does not depend on, so the codec
 * between [LumaAction] and these strings is the Gestures feature's job.
 *
 * @param gesture [com.luma.core.actions.GestureKind] id
 * @param action allowlist action type name, e.g. `OpenSettings`
 * @param actionArgument the action's payload (a destination or package name)
 */
data class GestureBindingRecord(
    val gesture: String,
    val action: String,
    val actionArgument: String?,
    val enabled: Boolean = true,
)

/** Read/write access to the gesture bindings; at most one binding per gesture. */
interface GestureBindingRepository {
    val bindings: Flow<List<GestureBindingRecord>>

    suspend fun save(record: GestureBindingRecord)

    suspend fun remove(gesture: String)
}

class RoomGestureBindingRepository(
    private val database: LumaDatabase,
) : GestureBindingRepository {

    private val dao get() = database.systemDao()

    override val bindings: Flow<List<GestureBindingRecord>> = dao.observeGestureBindings().map { rows ->
        rows.map { GestureBindingRecord(gesture = it.gesture, action = it.action, actionArgument = it.actionArgument, enabled = it.isEnabled) }
    }

    override suspend fun save(record: GestureBindingRecord) {
        dao.upsertGestureBinding(
            GestureBindingEntity(
                id = record.gesture,
                gesture = record.gesture,
                action = record.action,
                actionArgument = record.actionArgument,
                isEnabled = record.enabled,
                // Which permission a target needs is decided when the gesture fires, against
                // the live state — never cached here.
                requiredPermission = null,
            ),
        )
    }

    override suspend fun remove(gesture: String) {
        dao.deleteGestureBinding(gesture)
    }
}
