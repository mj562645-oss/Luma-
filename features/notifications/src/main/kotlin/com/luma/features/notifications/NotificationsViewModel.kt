package com.luma.features.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.luma.core.database.notifications.NotificationPreferenceRepository
import com.luma.features.notifications.model.AppGroup
import com.luma.features.notifications.model.NotificationGrouping
import com.luma.integrations.notifications.NotificationFeed
import com.luma.integrations.notifications.NotificationFeedState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotificationsUiState(
    val authorised: Boolean = false,
    val connected: Boolean = false,
    val groups: List<AppGroup> = emptyList(),
    val hiddenCount: Int = 0,
    val history: List<com.luma.integrations.notifications.LumaNotification> = emptyList(),
    val showHistory: Boolean = false,
    val notice: String? = null,
)

/**
 * The notification list: live notifications from the listener feed, grouped by app,
 * filtered by the per-app preferences, plus Luma's own bounded history of what it saw
 * dismissed. Taps go back through [NotificationFeed], which owns the PendingIntents.
 */
class NotificationsViewModel(
    private val preferences: NotificationPreferenceRepository,
    private val authorisation: () -> Boolean,
) : ViewModel() {

    private val _state = MutableStateFlow(NotificationsUiState())
    val state: StateFlow<NotificationsUiState> = _state

    init {
        viewModelScope.launch {
            combine(NotificationFeed.state, preferences.preferences) { feed, prefs -> feed to prefs }
                .collect { (feed, prefs) -> apply(feed, prefs) }
        }
    }

    /** Call when the surface resumes: the user may have granted access in Settings. */
    fun refreshAuthorisation() = _state.update { it.copy(authorised = authorisation()) }

    fun open(key: String) {
        if (!NotificationFeed.open(key)) _state.update { it.copy(notice = "That app didn't respond") }
    }

    fun dismiss(key: String) {
        if (!NotificationFeed.dismiss(key)) _state.update { it.copy(notice = "This notification can't be dismissed") }
    }

    fun setShown(packageName: String, shown: Boolean) {
        viewModelScope.launch { preferences.setShownInLuma(packageName, shown) }
    }

    fun toggleHistory() = _state.update { it.copy(showHistory = !it.showHistory) }

    fun clearHistory() {
        NotificationFeed.clearHistory()
        _state.update { it.copy(history = emptyList(), showHistory = false) }
    }

    fun consumeNotice() = _state.update { it.copy(notice = null) }

    private fun apply(feed: NotificationFeedState, prefs: Map<String, com.luma.core.database.notifications.NotificationPreference>) {
        val hidden = prefs.filterValues { !it.shownInLuma }.keys
        val groups = NotificationGrouping.group(feed.notifications, hidden)
        _state.update {
            it.copy(
                authorised = authorisation(),
                connected = feed.connected,
                groups = groups,
                hiddenCount = groups.count { g -> g.hidden },
                history = feed.history,
            )
        }
    }

    companion object {
        fun factory(
            preferences: NotificationPreferenceRepository,
            authorisation: () -> Boolean,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { NotificationsViewModel(preferences, authorisation) }
        }
    }
}
