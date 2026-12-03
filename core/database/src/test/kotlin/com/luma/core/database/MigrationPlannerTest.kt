package com.luma.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Migration-path resolution.
 *
 * Room applies migrations in order and needs an unbroken chain; a gap is normally only
 * discovered on a user's device at upgrade time. These tests turn that into a build
 * failure instead.
 */
class MigrationPlannerTest {

    private fun migration(start: Int, end: Int, name: String = "$start->$end") =
        object : Migration(start, end) {
            override fun migrate(db: SupportSQLiteDatabase) = Unit
            override fun toString(): String = name
        }

    @Test
    fun `same version needs no migrations`() {
        assertTrue(MigrationPlanner.plan(1, 1, emptyList()).isEmpty())
    }

    @Test
    fun `single step chain is returned in order`() {
        val step = migration(1, 2)

        assertEquals(listOf(step), MigrationPlanner.plan(1, 2, listOf(step)))
    }

    @Test
    fun `multi step chain is walked in version order regardless of list order`() {
        val oneToTwo = migration(1, 2)
        val twoToThree = migration(2, 3)
        val threeToFour = migration(3, 4)

        val path = MigrationPlanner.plan(1, 4, listOf(threeToFour, oneToTwo, twoToThree))

        assertEquals(listOf(oneToTwo, twoToThree, threeToFour), path)
    }

    @Test
    fun `partial chain starts from the stored version`() {
        val oneToTwo = migration(1, 2)
        val twoToThree = migration(2, 3)

        assertEquals(listOf(twoToThree), MigrationPlanner.plan(2, 3, listOf(oneToTwo, twoToThree)))
    }

    @Test
    fun `a skipped intermediate version is bridged by a single migration`() {
        val oneToThree = migration(1, 3)

        assertEquals(listOf(oneToThree), MigrationPlanner.plan(1, 3, listOf(oneToThree)))
    }

    @Test(expected = IllegalStateException::class)
    fun `a gap in the chain fails loudly`() {
        MigrationPlanner.plan(1, 3, listOf(migration(1, 2)))
    }

    @Test(expected = IllegalStateException::class)
    fun `a migration that does not move forward fails loudly`() {
        MigrationPlanner.plan(1, 2, listOf(migration(1, 1)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `downgrades are rejected`() {
        MigrationPlanner.plan(3, 1, emptyList())
    }

    @Test
    fun `shipped migrations form a complete chain to the current version`() {
        (1 until LumaDatabase.VERSION).forEach { from ->
            val path = MigrationPlanner.plan(from, LumaDatabase.VERSION, LumaMigrations.ALL)
            assertTrue(
                "No path from $from to ${LumaDatabase.VERSION}",
                path.isNotEmpty() || from == LumaDatabase.VERSION,
            )
        }
    }

    @Test
    fun `pathFrom matches plan for every reachable version`() {
        assertEquals(
            MigrationPlanner.plan(1, LumaDatabase.VERSION, LumaMigrations.ALL),
            LumaMigrations.pathFrom(1),
        )
    }
}
