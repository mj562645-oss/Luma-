package com.luma.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/*
 * Customisation domain entities.
 *
 * Convention: string primary keys are stable identifiers that survive a reinstall
 * (they are also what the assistant IPC contract refers to); `createdAt`/`updatedAt`
 * are epoch millis written by the caller so tests stay deterministic.
 */

/** A saved, named visual theme. */
@Entity(tableName = "theme_profiles")
data class ThemeProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isDarkTheme: Boolean,
    val dynamicColorEnabled: Boolean,
    val accentArgb: Int,
    val surfaceArgb: Int,
    val typographyScale: Float,
    val isBuiltIn: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

/** A saved glass material — the persisted form of the six user dials. */
@Entity(tableName = "glass_materials")
data class GlassMaterialEntity(
    @PrimaryKey val id: String,
    val name: String,
    val profileName: String,
    val intensity: Float,
    val blur: Float,
    val transparency: Float,
    val refraction: Float,
    val edgeHighlights: Float,
    val dynamicTint: Float,
    val isBuiltIn: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Per-application icon overrides (shape, scale, label visibility, custom artwork). */
@Entity(tableName = "icon_configurations")
data class IconConfigurationEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val shapeName: String,
    val scale: Float,
    val labelVisible: Boolean,
    val customIconUri: String?,
    val updatedAt: Long,
)

/** Animation quality presets. */
@Entity(tableName = "animation_profiles")
data class AnimationProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val durationScale: Float,
    val respectsReducedMotion: Boolean,
    val isBuiltIn: Boolean,
)

/**
 * Durable snapshot of the settings document.
 *
 * DataStore remains the live source of truth; this row exists so the snapshot can be
 * exported, restored and queried (by backup/restore and by the assistant read model)
 * without re-reading the preferences file.
 */
@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: String,
    val schemaVersion: Int,
    val payload: String,
    val updatedAt: Long,
)
