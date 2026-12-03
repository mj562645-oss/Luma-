package com.luma.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * System-experience domain entities: control tiles, gestures, device profile,
 * permission state and notification preferences.
 */

/** A quick-action tile in the Luma Control Center. */
@Entity(tableName = "control_tiles")
data class ControlTileEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val label: String,
    val enabled: Boolean,
    val sortOrder: Int,
    /** Permission the tile needs, or `null` when the action needs none. */
    val requiredPermission: String?,
)

/** A user-defined gesture → action binding. */
@Entity(tableName = "gesture_bindings")
data class GestureBindingEntity(
    @PrimaryKey val id: String,
    val gesture: String,
    val action: String,
    val actionArgument: String?,
    val isEnabled: Boolean,
    val requiredPermission: String?,
)

/** The last detected device capability profile, kept for diagnostics and support. */
@Entity(tableName = "device_profiles")
data class DeviceProfileEntity(
    @PrimaryKey val id: String,
    val deviceClass: String,
    val sdkInt: Int,
    val recommendedProfile: String,
    val memoryClassMb: Int,
    val detectedAt: Long,
    val notes: String,
)

/** Cached result of the last permission check for one permission. */
@Entity(tableName = "permission_states")
data class PermissionStateEntity(
    @PrimaryKey val id: String,
    val status: String,
    val lastCheckedAt: Long,
    val rationale: String?,
)

/** Per-application notification preferences. Primary key is the package name. */
@Entity(
    tableName = "notification_preferences",
    indices = [Index("groupKey")],
)
data class NotificationPreferenceEntity(
    @PrimaryKey val packageName: String,
    val isEnabled: Boolean,
    val soundEnabled: Boolean,
    val vibrationEnabled: Boolean,
    val groupKey: String?,
    val updatedAt: Long,
)
