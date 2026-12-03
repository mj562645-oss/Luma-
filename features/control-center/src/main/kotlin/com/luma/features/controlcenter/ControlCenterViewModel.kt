package com.luma.features.controlcenter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.database.controlcenter.ControlTileConfig
import com.luma.core.database.controlcenter.ControlTileRepository
import com.luma.core.permissions.PermissionId
import com.luma.features.controlcenter.model.ControlTilePolicy
import com.luma.features.controlcenter.model.TileDecision
import com.luma.integrations.android.ControlKind
import com.luma.integrations.android.ControlOutcome
import com.luma.integrations.android.ControlState
import com.luma.integrations.android.SystemControls
import com.luma.integrations.media.MediaSessionController
import com.luma.integrations.media.NowPlaying
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One tile as the sheet draws it. */
data class TileUi(
    val kind: ControlKind,
    val state: ControlState,
    val enabled: Boolean,
    val decision: TileDecision,
    val description: String,
    val label: String,
)

data class ControlCenterUiState(
    val tiles: List<TileUi> = emptyList(),
    val brightness: Float? = null,
    /** False until the user grants "Modify system settings"; the slider then asks for it. */
    val canChangeSystemSettings: Boolean = false,
    val volume: Float = 0f,
    val expanded: Boolean = false,
    /** Manage mode: every tile shows a show/hide switch. */
    val managing: Boolean = false,
    val notice: String? = null,
    /** The current media session; `null` when nothing is playing or Luma may not see it. */
    val nowPlaying: NowPlaying? = null,
) {
    val visibleTiles: List<TileUi> get() = tiles.filter { it.enabled }
    val collapsed: Boolean get() = !expanded && visibleTiles.size > ControlTilePolicy.COLLAPSED_COUNT
    val shownTiles: List<TileUi> get() = if (collapsed) visibleTiles.take(ControlTilePolicy.COLLAPSED_COUNT) else visibleTiles
}

/**
 * Reads the device's quick settings through [SystemControls] and keeps the tile
 * arrangement from [ControlTileRepository]. Every tap goes through [ControlTilePolicy]
 * first, so a tile only ever toggles what Android says Luma may toggle; anything else
 * comes back to the UI as a permission request or a Settings screen to open.
 */
class ControlCenterViewModel(
    private val controls: SystemControls,
    private val tileRepository: ControlTileRepository,
    private val dispatchers: DispatcherProvider,
    private val media: MediaSessionController? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(ControlCenterUiState())
    val state: StateFlow<ControlCenterUiState> = _state

    private var latestStates: Map<ControlKind, ControlState> = emptyMap()
    private var arrangement: List<ControlTileConfig> = emptyList()
    private var mediaListener: (() -> Unit)? = null

    init {
        viewModelScope.launch {
            tileRepository.tiles.collect { stored ->
                arrangement = ControlTilePolicy.arrange(ControlKind.entries, stored)
                rebuild()
            }
        }
        refresh()
    }

    /**
     * Starts observing the media session while the sheet is shown and stops when it is
     * not — nothing is observed at idle. Safe to call repeatedly; paired with [hide].
     */
    fun show() {
        refresh()
        val controller = media ?: return
        if (mediaListener != null) return
        mediaListener = controller.addListener { _state.update { it.copy(nowPlaying = controller.nowPlaying()) } }
    }

    fun hide() {
        mediaListener?.invoke()
        mediaListener = null
    }

    fun mediaToggle() {
        media?.toggle()
        _state.update { it.copy(nowPlaying = media?.nowPlaying()) }
    }

    fun mediaNext() {
        media?.next()
        _state.update { it.copy(nowPlaying = media?.nowPlaying()) }
    }

    fun mediaPrevious() {
        media?.previous()
        _state.update { it.copy(nowPlaying = media?.nowPlaying()) }
    }

    /** Re-reads every control. Cheap; call when the sheet opens and after every change. */
    fun refresh() {
        viewModelScope.launch {
            val read = withContext(dispatchers.default) {
                ReadOut(
                    states = controls.readAll(),
                    brightness = controls.brightness(),
                    canWrite = controls.canChangeSystemSettings(),
                    volume = controls.mediaVolume(),
                )
            }
            latestStates = read.states
            _state.update {
                it.copy(brightness = read.brightness, canChangeSystemSettings = read.canWrite, volume = read.volume)
            }
            rebuild()
        }
    }

    /**
     * Applies a tap: toggles when allowed, otherwise tells the UI what Android needs.
     * Returns `null` when the tile did everything itself (toggled, or nothing to do).
     */
    fun tap(kind: ControlKind): TileDecision? {
        val tile = _state.value.tiles.firstOrNull { it.kind == kind } ?: return null
        return when (val decision = tile.decision) {
            is TileDecision.Toggle -> when (val outcome = controls.set(kind, decision.to)) {
                ControlOutcome.Toggled -> {
                    refresh()
                    null
                }
                is ControlOutcome.NeedsPermission -> TileDecision.RequestPermission(outcome.permission)
                is ControlOutcome.OpenSettings -> TileDecision.OpenSettings(outcome.action)
                is ControlOutcome.Unavailable -> {
                    notify(outcome.reason)
                    null
                }
                // A momentary tile never toggles; the `set` call below reports Performed.
                ControlOutcome.Performed -> null
            }
            // Lock screen: the device locks and this sheet goes with it; nothing to refresh.
            TileDecision.Perform -> when (val outcome = controls.set(kind, true)) {
                ControlOutcome.Performed, ControlOutcome.Toggled -> null
                is ControlOutcome.NeedsPermission -> TileDecision.RequestPermission(outcome.permission)
                is ControlOutcome.OpenSettings -> TileDecision.OpenSettings(outcome.action)
                is ControlOutcome.Unavailable -> {
                    notify(outcome.reason)
                    null
                }
            }
            is TileDecision.RequestPermission,
            is TileDecision.OpenSettings,
            -> decision
            TileDecision.Nothing -> null
        }
    }

    fun setBrightness(fraction: Float): TileDecision? {
        if (!_state.value.canChangeSystemSettings) {
            return TileDecision.RequestPermission(PermissionId.WRITE_SYSTEM_SETTINGS)
        }
        return when (val outcome = controls.setBrightness(fraction)) {
            is ControlOutcome.NeedsPermission -> TileDecision.RequestPermission(outcome.permission)
            is ControlOutcome.OpenSettings -> TileDecision.OpenSettings(outcome.action)
            else -> {
                _state.update { it.copy(brightness = fraction.coerceIn(0f, 1f)) }
                null
            }
        }
    }

    fun setVolume(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        controls.setMediaVolume(clamped)
        _state.update { it.copy(volume = clamped) }
    }

    fun setExpanded(expanded: Boolean) = _state.update { it.copy(expanded = expanded) }

    fun setManaging(managing: Boolean) = _state.update { it.copy(managing = managing) }

    fun setTileEnabled(kind: ControlKind, enabled: Boolean) {
        arrangement = arrangement.map { if (it.id == kind.name) it.copy(enabled = enabled) else it }
        rebuild()
        viewModelScope.launch { tileRepository.saveAll(arrangement) }
    }

    fun notify(text: String) = _state.update { it.copy(notice = text) }

    fun consumeNotice() = _state.update { it.copy(notice = null) }

    private fun rebuild() {
        val tiles = arrangement.mapNotNull { tile ->
            val kind = ControlKind.entries.firstOrNull { it.name == tile.id } ?: return@mapNotNull null
            val state = latestStates[kind] ?: return@mapNotNull null
            TileUi(
                kind = kind,
                state = state,
                enabled = tile.enabled,
                decision = ControlTilePolicy.decide(state),
                description = ControlTilePolicy.describe(state),
                label = ControlTilePolicy.label(kind),
            )
        }
        _state.update { it.copy(tiles = tiles) }
    }

    private data class ReadOut(
        val states: Map<ControlKind, ControlState>,
        val brightness: Float?,
        val canWrite: Boolean,
        val volume: Float,
    )

    companion object {
        fun factory(
            controls: SystemControls,
            tileRepository: ControlTileRepository,
            dispatchers: DispatcherProvider,
            media: MediaSessionController?,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ControlCenterViewModel(controls, tileRepository, dispatchers, media) }
        }
    }
}
