package com.luma.core.database

import androidx.room.migration.Migration

/**
 * Every schema migration Luma OS ships, in order.
 *
 * Version 1 is the initial Phase 1 schema, so this list is empty. It is a deliberate
 * placeholder: the moment `LumaDatabase.VERSION` becomes 2, the matching `Migration`
 * object must be added here *and* the new schema JSON must be committed under
 * `core/database/schemas/2.json`. [MigrationPlanner] is unit tested against that
 * requirement so a missing step fails the build's test task rather than a user's
 * device.
 *
 * Adding a migration looks like this:
 *
 * ```kotlin
 * val MIGRATION_1_2 = object : Migration(1, 2) {
 *     override fun migrate(db: SupportSQLiteDatabase) {
 *         db.execSQL("ALTER TABLE control_tiles ADD COLUMN subtitle TEXT")
 *     }
 * }
 * ```
 *
 * Destructive migration is intentionally **not** configured: silently wiping a user's
 * home layout or gesture bindings to survive a schema mistake is not an acceptable
 * trade in this product.
 */
object LumaMigrations {

    val ALL: List<Migration> = emptyList()

    /** Convenience for `Room.databaseBuilder(...).addMigrations(*LumaMigrations.asArray())`. */
    fun asArray(): Array<Migration> = ALL.toTypedArray()

    /** The path Room will need for a database currently at [from]. */
    fun pathFrom(from: Int): List<Migration> = MigrationPlanner.plan(from, LumaDatabase.VERSION, ALL)
}
