package com.luma.features.gestures.model

import com.luma.core.actions.GestureKind
import com.luma.core.actions.LumaAction
import com.luma.core.database.gestures.GestureBindingRecord

/** What firing a gesture means. */
sealed interface GestureResolution {
    /** Dispatch this allowlisted action. */
    data class Dispatch(val action: LumaAction) : GestureResolution

    /** The bound target needs a permission the user has not granted. */
    data class NeedsPermission(val target: GestureTarget, val permission: com.luma.core.permissions.PermissionId) : GestureResolution

    /** Nothing is bound (or the binding is disabled / unreadable); the gesture does nothing. */
    data object Unbound : GestureResolution
}

/**
 * Gesture → action, with the permission gate. Pure: the binding table and the live
 * permission answer come in, one of three outcomes goes out.
 */
object GestureRouter {

    fun resolve(
        gesture: GestureKind,
        bindings: List<GestureBindingRecord>,
        isGranted: (com.luma.core.permissions.PermissionId) -> Boolean,
    ): GestureResolution {
        val record = bindings.firstOrNull { it.gesture == gesture.id && it.enabled } ?: return GestureResolution.Unbound
        val action = GestureBindingCodec.decode(record) ?: return GestureResolution.Unbound
        val target = GestureCatalog.forAction(action)
        val permission = target?.requiredPermission
        return if (permission != null && !isGranted(permission)) {
            GestureResolution.NeedsPermission(target, permission)
        } else {
            GestureResolution.Dispatch(action)
        }
    }
}
