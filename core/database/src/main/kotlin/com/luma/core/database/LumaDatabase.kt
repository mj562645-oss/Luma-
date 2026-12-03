package com.luma.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.luma.core.database.dao.CustomizationDao
import com.luma.core.database.dao.HomeDao
import com.luma.core.database.dao.SystemDao
import com.luma.core.database.entity.AnimationProfileEntity
import com.luma.core.database.entity.ControlTileEntity
import com.luma.core.database.entity.DeviceProfileEntity
import com.luma.core.database.entity.GestureBindingEntity
import com.luma.core.database.entity.GlassMaterialEntity
import com.luma.core.database.entity.HomeFolderEntity
import com.luma.core.database.entity.HomeItemEntity
import com.luma.core.database.entity.HomeLayoutEntity
import com.luma.core.database.entity.IconConfigurationEntity
import com.luma.core.database.entity.NotificationPreferenceEntity
import com.luma.core.database.entity.PermissionStateEntity
import com.luma.core.database.entity.ThemeProfileEntity
import com.luma.core.database.entity.UserSettingsEntity
import com.luma.core.database.entity.WidgetConfigurationEntity

/**
 * The single Luma OS Room database.
 *
 * One database for the whole modular monolith: features share entities (a control tile
 * references a permission state, a home item references a layout) and splitting per
 * feature would make those relationships impossible without duplicating data.
 *
 * Schemas are exported to `core/database/schemas` by KSP on every build, so a future
 * migration can be written against the real historical schema rather than from memory.
 */
@Database(
    version = LumaDatabase.VERSION,
    exportSchema = true,
    entities = [
        UserSettingsEntity::class,
        ThemeProfileEntity::class,
        GlassMaterialEntity::class,
        IconConfigurationEntity::class,
        AnimationProfileEntity::class,
        HomeLayoutEntity::class,
        HomeItemEntity::class,
        HomeFolderEntity::class,
        WidgetConfigurationEntity::class,
        ControlTileEntity::class,
        GestureBindingEntity::class,
        DeviceProfileEntity::class,
        PermissionStateEntity::class,
        NotificationPreferenceEntity::class,
    ],
)
abstract class LumaDatabase : RoomDatabase() {

    abstract fun customizationDao(): CustomizationDao

    abstract fun homeDao(): HomeDao

    abstract fun systemDao(): SystemDao

    companion object {
        /** 1: Phase 1 schema · 2: launcher folders (`home_folders`). See [LumaMigrations]. */
        const val VERSION = 2
        const val NAME = "luma-os.db"
    }
}
