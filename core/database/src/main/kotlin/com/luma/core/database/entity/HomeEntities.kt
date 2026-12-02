package com.luma.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Home / launcher domain entities. Scaffolded in Phase 1, consumed by
 * :features:launcher and :features:widgets from Phase 4 onward.
 */

/** One home screen layout (phone portrait, tablet landscape, …). */
@Entity(tableName = "home_layouts")
data class HomeLayoutEntity(
    @PrimaryKey val id: String,
    val name: String,
    val columnCount: Int,
    val rowCount: Int,
    val spacingDp: Int,
    val isDefault: Boolean,
    val sortOrder: Int,
)

/** A single item placed on a [HomeLayoutEntity]: an app shortcut today (widgets later). Folders have their own table. */
@Entity(
    tableName = "home_items",
    foreignKeys = [
        ForeignKey(
            entity = HomeLayoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["layoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("layoutId")],
)
data class HomeItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val layoutId: String,
    val type: String,
    val packageName: String?,
    val title: String?,
    val positionX: Int,
    val positionY: Int,
    val spanX: Int,
    val spanY: Int,
    val sortOrder: Int,
)

/**
 * A folder on a [HomeLayoutEntity]: one cell whose apps are [memberPackages], stored
 * comma-separated in display order (Android package names cannot contain commas).
 * `positionX` / `positionY` follow the item convention: page and slot. Folders are
 * page-only, so there is no dock marker to expect here.
 */
@Entity(
    tableName = "home_folders",
    foreignKeys = [
        ForeignKey(
            entity = HomeLayoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["layoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("layoutId")],
)
data class HomeFolderEntity(
    @PrimaryKey val id: String,
    val layoutId: String,
    val title: String?,
    val memberPackages: String,
    val positionX: Int,
    val positionY: Int,
    val sortOrder: Int,
)

/** Persisted widget instance configuration. */
@Entity(tableName = "widget_configurations")
data class WidgetConfigurationEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val layoutId: String,
    val widthCells: Int,
    val heightCells: Int,
    val optionsJson: String,
    val updatedAt: Long,
)
