package com.luma.features.controlcenter.model

import com.luma.core.database.controlcenter.ControlTileConfig
import com.luma.integrations.android.ControlCapability
import com.luma.integrations.android.ControlKind
import com.luma.integrations.android.ControlState
import com.luma.core.permissions.PermissionId

/** What tapping a tile should do, decided from the device's honest answer alone. */
sealed interface TileDecision {
    data class Toggle(val to: Boolean) : TileDecision
    /** A momentary tile (Lock screen): one tap performs the action; there is no state to flip. */
    data object Perform : TileDecision
    data class RequestPermission(val permission: PermissionId) : TileDecision
    data class OpenSettings(val action: String) : TileDecision
    data object Nothing : TileDecision
}

/**
 * Pure decisions for the Control Center's tiles, so the UI never has to reason about
 * Android: it asks the device for a [ControlState], and this policy says what to show
 * and what a tap means.
 */
object ControlTilePolicy {

    /** The tiles, in the user's order; tiles never stored (fresh install) count as shown. */
    fun arrange(
        kinds: List<ControlKind>,
        configured: List<ControlTileConfig>,
    ): List<ControlTileConfig> {
        val stored = configured.associateBy { it.id }
        val known = kinds.map { kind ->
            val row = stored[kind.name]
            ControlTileConfig(id = kind.name, enabled = row?.enabled ?: true, sortOrder = row?.sortOrder ?: DEFAULT_ORDER.indexOf(kind.name))
        }
        return known.sortedBy { it.sortOrder }.mapIndexed { index, tile -> tile.copy(sortOrder = index) }
    }

    fun decide(state: ControlState): TileDecision {
        // Locals: these are another module's properties, so the compiler gives no smart cast.
        val needed = state.needsPermission
        val isOn = state.isOn
        return when {
            state.capability == ControlCapability.UNAVAILABLE -> TileDecision.Nothing
            needed != null -> TileDecision.RequestPermission(needed)
            state.capability == ControlCapability.MOMENTARY -> TileDecision.Perform
            state.capability == ControlCapability.SETTINGS_ONLY ->
                state.settingsAction?.let { TileDecision.OpenSettings(it) } ?: TileDecision.Nothing
            isOn == null -> state.settingsAction?.let { TileDecision.OpenSettings(it) } ?: TileDecision.Nothing
            else -> TileDecision.Toggle(isOn != true)
        }
    }

    /** The one-line state under the label. Never claims a change Android did not make. */
    fun describe(state: ControlState): String {
        val needed = state.needsPermission
        val isOn = state.isOn
        return when {
            state.capability == ControlCapability.UNAVAILABLE -> state.unavailableReason ?: "Unavailable"
            needed != null -> "Needs ${needed.title}"
            state.capability == ControlCapability.MOMENTARY -> "Locks the screen"
            isOn == null && state.capability == ControlCapability.SETTINGS_ONLY -> "Opens Settings"
            isOn == null -> "State hidden by Android"
            state.capability == ControlCapability.SETTINGS_ONLY -> if (isOn == true) "On · opens Settings" else "Off · opens Settings"
            isOn == true -> "On"
            else -> "Off"
        }
    }

    /** Short label; the tile has no room for sentences. */
    fun label(kind: ControlKind): String = when (kind) {
        ControlKind.WIFI -> "Wi-Fi"
        ControlKind.BLUETOOTH -> "Bluetooth"
        ControlKind.AIRPLANE_MODE -> "Airplane"
        ControlKind.FLASHLIGHT -> "Flashlight"
        ControlKind.BATTERY_SAVER -> "Battery Saver"
        ControlKind.AUTO_ROTATE -> "Auto-rotate"
        ControlKind.DO_NOT_DISTURB -> "Do Not Disturb"
        ControlKind.LOCK_SCREEN -> "Lock"
    }

    /** How many tiles the collapsed Control Center shows; the rest sit behind "More". */
    const val COLLAPSED_COUNT: Int = 4

    val DEFAULT_ORDER: List<String> = listOf(
        ControlKind.WIFI.name,
        ControlKind.BLUETOOTH.name,
        ControlKind.FLASHLIGHT.name,
        ControlKind.DO_NOT_DISTURB.name,
        ControlKind.AIRPLANE_MODE.name,
        ControlKind.BATTERY_SAVER.name,
        ControlKind.AUTO_ROTATE.name,
        // Phase 10. Last, so the four tiles the collapsed sheet shows are unchanged.
        ControlKind.LOCK_SCREEN.name,
    )
}
