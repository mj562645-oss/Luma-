package com.luma.core.database

import androidx.room.migration.Migration

/**
 * Pure migration-path resolution.
 *
 * Room applies migrations in order and requires an unbroken chain from the stored
 * version to [LumaDatabase.VERSION]. Working that chain out here — instead of trusting
 * Room's runtime error — means a gap is caught by a unit test, and the failure mode is
 * explicit rather than a crashed home screen.
 */
object MigrationPlanner {

    /**
     * Returns the migrations needed to move a database from [from] to [to], in order.
     *
     * @throws IllegalStateException when the chain is broken or contains a cycle, which
     * means the shipped migration list is wrong and must be fixed before release.
     */
    fun plan(from: Int, to: Int, migrations: List<Migration>): List<Migration> {
        if (from == to) return emptyList()
        require(to >= from) { "Downgrades are not supported (from=$from, to=$to)" }

        val byStart = migrations.groupBy { it.startVersion }
        val path = mutableListOf<Migration>()
        var cursor = from
        val visited = mutableSetOf<Int>()

        while (cursor < to) {
            check(visited.add(cursor)) { "Migration cycle detected at version $cursor" }
            val next = byStart[cursor]?.minByOrNull { it.endVersion - it.startVersion }
                ?: error("No migration from version $cursor to $to — the chain is broken")
            check(next.endVersion > cursor) {
                "Migration $cursor->${next.endVersion} does not move forward"
            }
            path += next
            cursor = next.endVersion
        }

        check(cursor == to) { "Migration chain overshoots: reached $cursor, wanted $to" }
        return path
    }
}
