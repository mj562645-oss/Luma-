package com.luma.core.database.homelayout

import androidx.room.withTransaction
import com.luma.core.common.log.LumaLog
import com.luma.core.database.LumaDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

/**
 * Room-backed [HomeLayoutRepository] over the single default layout.
 *
 * Writes run inside one `withTransaction`, so a crash mid-write can never leave the home
 * screen half-arranged. A corrupt read yields an empty layout (an empty home is
 * recoverable from the drawer; crashing the launcher is not).
 */
class RoomHomeLayoutRepository(
    private val database: LumaDatabase,
) : HomeLayoutRepository {

    private val dao get() = database.homeDao()

    override val layout: Flow<HomeLayoutSnapshot> = combine(
        dao.observeLayouts(),
        dao.observeItems(LAYOUT_ID),
    ) { layouts, items ->
        HomeLayoutMapper.toSnapshot(items, hasDefaultLayout = layouts.any { it.isDefault })
    }
        .catch { error ->
            LumaLog.e(TAG, "Home layout unreadable, showing an empty home", error)
            emit(HomeLayoutSnapshot())
        }

    override suspend fun current(): HomeLayoutSnapshot = HomeLayoutMapper.toSnapshot(
        dao.observeItems(LAYOUT_ID).first(),
        hasDefaultLayout = dao.getDefaultLayout()?.isDefault == true,
    )

    override suspend fun replaceAll(items: List<HomeItem>) {
        database.withTransaction {
            ensureLayoutRow(columns = FALLBACK_COLUMNS, rows = FALLBACK_ROWS)
            dao.clearItems(LAYOUT_ID)
            dao.upsertItems(items.mapIndexed { index, item -> HomeLayoutMapper.toEntity(item, LAYOUT_ID, index) })
        }
    }

    override suspend fun ensureLayout(columns: Int, rows: Int) {
        database.withTransaction { ensureLayoutRow(columns, rows) }
    }

    /** Inserts the layout row when missing, or updates its recorded grid size in place. */
    private suspend fun ensureLayoutRow(columns: Int, rows: Int) {
        val existing = dao.getDefaultLayout()
        if (existing == null) {
            dao.upsertLayout(HomeLayoutMapper.defaultLayout(columns, rows))
        } else if (existing.id != LAYOUT_ID) {
            // Another row is flagged default; make ours the default without deleting it.
            dao.updateLayout(existing.copy(isDefault = false))
            dao.upsertLayout(HomeLayoutMapper.defaultLayout(columns, rows))
        } else if (existing.columnCount != columns || existing.rowCount != rows) {
            dao.updateLayout(existing.copy(columnCount = columns, rowCount = rows))
        }
    }

    private companion object {
        const val TAG = "HomeLayout"
        const val LAYOUT_ID = HomeLayoutMapper.DEFAULT_LAYOUT_ID
        const val FALLBACK_COLUMNS = 4
        const val FALLBACK_ROWS = 6
    }
}
