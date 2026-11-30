package com.luma.core.database

import android.content.Context
import androidx.room.Room

/**
 * Process-wide access to [LumaDatabase].
 *
 * A single connection pool is shared by every feature module; each module that needs
 * data asks for a DAO, never for its own database instance. That keeps WAL files,
 * migrations and the schema history in exactly one place.
 */
object LumaDatabaseProvider {

    @Volatile
    private var instance: LumaDatabase? = null

    fun get(context: Context): LumaDatabase = instance ?: synchronized(this) {
        instance ?: create(context.applicationContext).also { instance = it }
    }

    /**
     * Builds a database instance. Exposed so tests can create an in-memory copy and so
     * a future multi-process extension (e.g. the assistant) can name its own file.
     */
    fun create(
        context: Context,
        name: String = LumaDatabase.NAME,
        inMemory: Boolean = false,
    ): LumaDatabase {
        val builder = if (inMemory) {
            Room.inMemoryDatabaseBuilder(context, LumaDatabase::class.java)
        } else {
            Room.databaseBuilder(context, LumaDatabase::class.java, name)
        }
        return builder
            .addMigrations(*LumaMigrations.asArray())
            .build()
    }

    /** Drops the cached instance. Only for tests. */
    internal fun resetForTest() {
        instance = null
    }
}
