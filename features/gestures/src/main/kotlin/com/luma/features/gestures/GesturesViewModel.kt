package com.luma.features.gestures

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.luma.core.actions.GestureKind
import com.luma.core.database.gestures.GestureBindingRecord
import com.luma.core.database.gestures.GestureBindingRepository
import com.luma.core.permissions.PermissionChecker
import com.luma.core.permissions.PermissionId
import com.luma.features.gestures.model.GestureBindingCodec
import com.luma.features.gestures.model.GestureCatalog
import com.luma.features.gestures.model.GestureTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One gesture row in the settings screen. */
data class GestureRow(
    val gesture: GestureKind,
    val title: String,
    val hint: String,
    /** The bound target, or `null` for "Nothing". */
    val target: GestureTarget?,
    /** Set when the bound target's permission is missing — the gesture will refuse. */
    val missingPermission: PermissionId?,
)

data class GesturesUiState(
    val rows: List<GestureRow> = emptyList(),
    val targets: List<GestureTarget> = GestureCatalog.targets,
    val notice: String? = null,
)

/**
 * Gesture bindings and the live permission state behind the settings screen. The
 * router that fires at gesture time is pure ([com.luma.features.gestures.model.GestureRouter]);
 * this class only edits the table and shows what is granted.
 */
class GesturesViewModel(
    private val repository: GestureBindingRepository,
    private val permissions: PermissionChecker,
) : ViewModel() {

    private val _state = MutableStateFlow(GesturesUiState())
    val state: StateFlow<GesturesUiState> = _state

    private var records: List<GestureBindingRecord> = emptyList()

    init {
        viewModelScope.launch {
            repository.bindings.collect { stored ->
                records = stored
                rebuild()
            }
        }
    }

    fun refreshPermissions() = rebuild()

    fun bind(gesture: GestureKind, targetId: String?) {
        viewModelScope.launch {
            val target = targetId?.let(GestureCatalog::byId)
            val record = target?.let { GestureBindingCodec.encode(gesture.id, it.action) }
            if (record == null) repository.remove(gesture.id) else repository.save(record)
        }
    }

    private fun rebuild() {
        val granted = PermissionId.entries.associateWith { runCatching { permissions.check(it).isGranted }.getOrDefault(false) }
        val rows = BINDABLE.map { (gesture, title, hint) ->
            val record = records.firstOrNull { it.gesture == gesture.id && it.enabled }
            val action = record?.let(GestureBindingCodec::decode)
            val target = action?.let(GestureCatalog::forAction)
            val permission = target?.requiredPermission
            GestureRow(
                gesture = gesture,
                title = title,
                hint = hint,
                target = target,
                missingPermission = permission?.takeIf { granted[it] != true },
            )
        }
        _state.update { it.copy(rows = rows) }
    }

    companion object {
        fun factory(
            repository: GestureBindingRepository,
            permissions: PermissionChecker,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { GesturesViewModel(repository, permissions) }
        }

        val BINDABLE = listOf(
            Triple(GestureKind.SWIPE_DOWN, "Swipe down on Home", "From anywhere on the pages"),
            Triple(GestureKind.DOUBLE_TAP, "Double-tap on Home", "On an empty part of a page"),
        )
    }
}
