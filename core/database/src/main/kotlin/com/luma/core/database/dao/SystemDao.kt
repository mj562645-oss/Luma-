package com.luma.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.luma.core.database.entity.ControlTileEntity
import com.luma.core.database.entity.DeviceProfileEntity
import com.luma.core.database.entity.GestureBindingEntity
import com.luma.core.database.entity.NotificationPreferenceEntity
import com.luma.core.database.entity.PermissionStateEntity
import kotlinx.coroutines.flow.Flow

/** System-experience domain: control tiles, gestures, device profile, permissions, notifications. */
@Dao
interface SystemDao {

    // --- control tiles --------------------------------------------------

    @Query("SELECT * FROM control_tiles ORDER BY sortOrder ASC")
    fun observeControlTiles(): Flow<List<ControlTileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertControlTiles(tiles: List<ControlTileEntity>)

    @Query("UPDATE control_tiles SET enabled = :enabled WHERE id = :tileId")
    suspend fun setControlTileEnabled(tileId: String, enabled: Boolean): Int

    // --- gesture bindings ----------------------------------------------

    @Query("SELECT * FROM gesture_bindings ORDER BY gesture ASC")
    fun observeGestureBindings(): Flow<List<GestureBindingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGestureBinding(binding: GestureBindingEntity)

    @Query("DELETE FROM gesture_bindings WHERE id = :id")
    suspend fun deleteGestureBinding(id: String): Int

    // --- device profile -------------------------------------------------

    @Query("SELECT * FROM device_profiles ORDER BY detectedAt DESC LIMIT 1")
    suspend fun getLatestDeviceProfile(): DeviceProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeviceProfile(profile: DeviceProfileEntity)

    // --- permission state -----------------------------------------------

    @Query("SELECT * FROM permission_states")
    fun observePermissionStates(): Flow<List<PermissionStateEntity>>

    @Query("SELECT * FROM permission_states WHERE id = :permissionId LIMIT 1")
    suspend fun getPermissionState(permissionId: String): PermissionStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPermissionState(state: PermissionStateEntity)

    // --- notification preferences ---------------------------------------

    @Query("SELECT * FROM notification_preferences ORDER BY packageName ASC")
    fun observeNotificationPreferences(): Flow<List<NotificationPreferenceEntity>>

    @Query("SELECT * FROM notification_preferences WHERE packageName = :packageName LIMIT 1")
    suspend fun getNotificationPreference(packageName: String): NotificationPreferenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotificationPreference(preference: NotificationPreferenceEntity)
}
