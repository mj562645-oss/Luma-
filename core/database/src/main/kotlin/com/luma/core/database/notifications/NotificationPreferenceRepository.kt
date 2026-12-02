package com.luma.core.database.notifications

import com.luma.core.database.LumaDatabase
import com.luma.core.database.entity.NotificationPreferenceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * What Luma does with one app's notifications. Only [shownInLuma] is something Luma
 * can actually act on: an app cannot change another app's notification sound or
 * vibration — those stay in the app's own system notification settings, which Luma
 * links to instead of pretending.
 */
data class NotificationPreference(
    val packageName: String,
    val shownInLuma: Boolean = true,
)

interface NotificationPreferenceRepository {
    /** Package name → preference; apps without a row are shown. */
    val preferences: Flow<Map<String, NotificationPreference>>

    suspend fun setShownInLuma(packageName: String, shown: Boolean)
}

class RoomNotificationPreferenceRepository(
    private val database: LumaDatabase,
) : NotificationPreferenceRepository {

    private val dao get() = database.systemDao()

    override val preferences: Flow<Map<String, NotificationPreference>> = dao.observeNotificationPreferences().map { rows ->
        rows.associate { it.packageName to NotificationPreference(it.packageName, it.isEnabled) }
    }

    override suspend fun setShownInLuma(packageName: String, shown: Boolean) {
        val existing = dao.getNotificationPreference(packageName)
        dao.upsertNotificationPreference(
            NotificationPreferenceEntity(
                packageName = packageName,
                isEnabled = shown,
                soundEnabled = existing?.soundEnabled ?: true,
                vibrationEnabled = existing?.vibrationEnabled ?: true,
                groupKey = existing?.groupKey,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }
}
