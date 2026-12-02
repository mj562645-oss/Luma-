package com.luma.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Every schema migration Luma OS ships, in order.
 *
 * Version 1 is the initial Phase 1 schema. Version 2 adds launcher folders
 * (`home_folders`, one row per folder with its members). The matching `Migration`
 * object lives here; the schema JSON for each version is exported by KSP to
 * `core/database/schemas/<version>.json` on every build, so a future migration can be
 * written against the real historical schema rather than from memory.
 * [MigrationPlanner] is unit tested against the requirement that the chain from 1 to
 * [LumaDatabase.VERSION] is unbroken, so a missing step fails the build's test task
 * rather than a user's device.
 *
 * The SQL below must match what Room generates for the entity *exactly* (column types,
 * nullability, primary key, foreign key and index names): Room validates the result of
 * a migration against its compiled schema when the database opens.
 *
 * Destructive migration is intentionally **not** configured: silently wiping a user's
 * home layout or gesture bindings to survive a schema mistake is not an acceptable
 * trade in this product.
 */
object LumaMigrations {

    /** Launcher folders: a new table, nothing existing is touched. */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `home_folders` (" +
                    "`id` TEXT NOT NULL, `layoutId` TEXT NOT NULL, `title` TEXT, `memberPackages` TEXT NOT NULL, " +
                    "`positionX` INTEGER NOT NULL, `positionY` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`layoutId`) REFERENCES `home_layouts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_home_folders_layoutId` ON `home_folders` (`layoutId`)")
        }
    }

    val ALL: List<Migration> = listOf(MIGRATION_1_2)

    /** Convenience for `Room.databaseBuilder(...).addMigrations(*LumaMigrations.asArray())`. */
    fun asArray(): Array<Migration> = ALL.toTypedArray()

    /** The path Room will need for a database currently at [from]. */
    fun pathFrom(from: Int): List<Migration> = MigrationPlanner.plan(from, LumaDatabase.VERSION, ALL)
}
