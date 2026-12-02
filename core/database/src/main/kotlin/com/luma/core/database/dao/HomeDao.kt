package com.luma.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.luma.core.database.entity.HomeFolderEntity
import com.luma.core.database.entity.HomeItemEntity
import com.luma.core.database.entity.HomeLayoutEntity
import com.luma.core.database.entity.WidgetConfigurationEntity
import kotlinx.coroutines.flow.Flow

/** Home / launcher domain: layouts, items (apps), folders and widget configurations. */
@Dao
interface HomeDao {

    @Query("SELECT * FROM home_layouts ORDER BY sortOrder ASC")
    fun observeLayouts(): Flow<List<HomeLayoutEntity>>

    @Query("SELECT * FROM home_layouts WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefaultLayout(): HomeLayoutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLayout(layout: HomeLayoutEntity): Long

    @Query("SELECT * FROM home_items WHERE layoutId = :layoutId ORDER BY sortOrder ASC")
    fun observeItems(layoutId: String): Flow<List<HomeItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<HomeItemEntity>)

    @Query("DELETE FROM home_items WHERE layoutId = :layoutId")
    suspend fun clearItems(layoutId: String): Int

    @Update
    suspend fun updateItem(item: HomeItemEntity)

    /**
     * Updates the layout row in place. Never `upsertLayout` an existing row: its
     * `REPLACE` conflict strategy deletes and re-inserts the parent, and the foreign
     * key cascade would wipe every item beneath it.
     */
    @Update
    suspend fun updateLayout(layout: HomeLayoutEntity)

    @Query("SELECT COUNT(*) FROM home_items WHERE layoutId = :layoutId")
    suspend fun countItems(layoutId: String): Int

    @Query("SELECT * FROM home_folders WHERE layoutId = :layoutId ORDER BY sortOrder ASC")
    fun observeFolders(layoutId: String): Flow<List<HomeFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<HomeFolderEntity>)

    @Query("DELETE FROM home_folders WHERE layoutId = :layoutId")
    suspend fun clearFolders(layoutId: String): Int

    @Query("SELECT * FROM widget_configurations ORDER BY updatedAt DESC")
    fun observeWidgetConfigurations(): Flow<List<WidgetConfigurationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWidgetConfiguration(configuration: WidgetConfigurationEntity)

    @Query("DELETE FROM widget_configurations WHERE id = :id")
    suspend fun deleteWidgetConfiguration(id: String): Int
}
