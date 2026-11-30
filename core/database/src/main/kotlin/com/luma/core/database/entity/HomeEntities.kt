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

/** A single item placed on a [HomeLayoutEntity]: app shortcut, folder or widget. */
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
