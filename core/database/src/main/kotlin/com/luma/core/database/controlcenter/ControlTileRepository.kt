package com.luma.core.database.controlcenter

import com.luma.core.database.LumaDatabase
import com.luma.core.database.entity.ControlTileEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The user's arrangement of one Control Center tile: whether it is shown and in what order. */
data class ControlTileConfig(
    val id: String,
    val enabled: Boolean,
    val sortOrder: Int,
)

/**
 * Read/write access to the Control Center tile arrangement.
 *
 * The set of tiles itself is code (it is what the device can do, not a preference); the
 * database only remembers which the user hid and in what order. A fresh install has no
 * rows, which the feature reads as "every tile, default order" — see the merge in the
 * Control Center's tile policy.
 */
interface ControlTileRepository {
    /** The stored arrangement, possibly empty on a fresh install. */
    val tiles: Flow<List<ControlTileConfig>>

    suspend fun saveAll(tiles: List<ControlTileConfig>)
}

class RoomControlTileRepository(
    private val database: LumaDatabase,
) : ControlTileRepository {

    private val dao get() = database.systemDao()

    override val tiles: Flow<List<ControlTileConfig>> = dao.observeControlTiles().map { rows ->
        rows.map { ControlTileConfig(id = it.id, enabled = it.enabled, sortOrder = it.sortOrder) }
    }

    override suspend fun saveAll(tiles: List<ControlTileConfig>) {
        dao.upsertControlTiles(
            tiles.map { tile ->
                ControlTileEntity(
                    id = tile.id,
                    kind = tile.id,
                    label = tile.id,
                    enabled = tile.enabled,
                    sortOrder = tile.sortOrder,
                    requiredPermission = null,
                )
            },
        )
    }
}
