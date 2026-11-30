package com.luma.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.luma.core.database.entity.AnimationProfileEntity
import com.luma.core.database.entity.GlassMaterialEntity
import com.luma.core.database.entity.IconConfigurationEntity
import com.luma.core.database.entity.ThemeProfileEntity
import com.luma.core.database.entity.UserSettingsEntity
import kotlinx.coroutines.flow.Flow

/** Customisation domain: theme profiles, glass materials, icon overrides, animation presets. */
@Dao
interface CustomizationDao {

    // --- theme profiles -------------------------------------------------

    @Query("SELECT * FROM theme_profiles ORDER BY isBuiltIn DESC, name ASC")
    fun observeThemeProfiles(): Flow<List<ThemeProfileEntity>>

    @Query("SELECT * FROM theme_profiles WHERE id = :id LIMIT 1")
    suspend fun getThemeProfile(id: String): ThemeProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThemeProfile(profile: ThemeProfileEntity)

    @Query("DELETE FROM theme_profiles WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteThemeProfile(id: String): Int

    // --- glass materials ------------------------------------------------

    @Query("SELECT * FROM glass_materials ORDER BY isBuiltIn DESC, name ASC")
    fun observeGlassMaterials(): Flow<List<GlassMaterialEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGlassMaterial(material: GlassMaterialEntity)

    @Query("DELETE FROM glass_materials WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteGlassMaterial(id: String): Int

    // --- icon configurations -------------------------------------------

    @Query("SELECT * FROM icon_configurations WHERE packageName = :packageName LIMIT 1")
    suspend fun getIconConfiguration(packageName: String): IconConfigurationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIconConfiguration(configuration: IconConfigurationEntity)

    @Query("DELETE FROM icon_configurations WHERE packageName = :packageName")
    suspend fun clearIconConfiguration(packageName: String): Int

    // --- animation profiles --------------------------------------------

    @Query("SELECT * FROM animation_profiles ORDER BY name ASC")
    fun observeAnimationProfiles(): Flow<List<AnimationProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnimationProfile(profile: AnimationProfileEntity)

    // --- settings snapshot ---------------------------------------------

    @Query("SELECT * FROM user_settings WHERE id = :id LIMIT 1")
    suspend fun getUserSettings(id: String): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserSettings(settings: UserSettingsEntity)

    @Update
    suspend fun updateUserSettings(settings: UserSettingsEntity)
}
