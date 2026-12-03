package com.luma.features.widgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.database.widgets.WidgetConfiguration
import com.luma.core.database.widgets.WidgetConfigurationRepository
import com.luma.core.permissions.PermissionId
import com.luma.features.widgets.model.PAGE_CELLS
import com.luma.features.widgets.model.WidgetContent
import com.luma.features.widgets.model.WidgetFormats
import com.luma.features.widgets.model.WidgetGeometry
import com.luma.features.widgets.model.WidgetKind
import com.luma.integrations.android.BatterySummary
import com.luma.integrations.android.CalendarReader
import com.luma.integrations.media.MediaSessionController
import com.luma.integrations.media.NowPlaying
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.util.Locale
import java.util.UUID

/** Everything the Home widget strip and the picker sheet draw. */
data class WidgetsUiState(
    /** Every configured widget, in the order they were last changed (newest first). */
    val configurations: List<WidgetConfiguration> = emptyList(),
    /** Content per widget id; a widget missing here has not been read yet. */
    val content: Map<String, WidgetContent> = emptyMap(),
    /** Set while the ticker and the media listener are running, i.e. Home is in front. */
    val active: Boolean = false,
    val notice: String? = null,
) {
    fun onPage(page: Int): List<WidgetConfiguration> = configurations.filter { it.page == page }
}

/**
 * Reads the data behind the widgets only while Home is showing ([show] .. [hide]) and
 * ticks once a minute for the clock — nothing runs in the background at idle.
 */
class WidgetsViewModel(
    private val configurations: WidgetConfigurationRepository,
    private val readBattery: () -> BatterySummary?,
    private val calendar: CalendarReader,
    private val calendarAccess: () -> Boolean,
    private val media: MediaSessionController?,
    private val is24Hour: () -> Boolean,
    private val dispatchers: DispatcherProvider,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    private val locale: () -> Locale = { Locale.getDefault() },
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {

    private val nowMillis: Long get() = System.currentTimeMillis()

    private val _state = MutableStateFlow(WidgetsUiState())
    val state: StateFlow<WidgetsUiState> = _state

    private var ticker: Job? = null
    private var mediaListener: (() -> Unit)? = null

    init {
        viewModelScope.launch {
            configurations.configurations.collect { list ->
                _state.update { it.copy(configurations = list) }
                if (_state.value.active) refresh()
            }
        }
    }

    /** Home came to the front: read everything once, then keep the clock and media live. */
    fun show() {
        if (_state.value.active) return
        _state.update { it.copy(active = true) }
        refresh()
        ticker = viewModelScope.launch {
            while (isActive) {
                delay(millisUntilNextMinute(System.currentTimeMillis()))
                refreshClock()
            }
        }
        val controller = media ?: return
        mediaListener = controller.addListener { updateMedia(controller.nowPlaying()) }
        updateMedia(controller.nowPlaying())
    }

    /** Home left the front: stop the ticker and the media listener. Nothing reads again until [show]. */
    fun hide() {
        ticker?.cancel()
        ticker = null
        mediaListener?.invoke()
        mediaListener = null
        _state.update { it.copy(active = false) }
    }

    fun refresh() {
        refreshClock()
        viewModelScope.launch {
            val battery = withContext(dispatchers.io) { runCatching { readBattery() }.getOrNull() }
            val events = withContext(dispatchers.io) {
                if (calendarAccess()) runCatching { calendar.upcomingEvents(nowMillis, CALENDAR_HORIZON_MILLIS, CALENDAR_MAX_EVENTS) }.getOrDefault(emptyList()) else emptyList()
            }
            val granted = calendarAccess()
            _state.update { state ->
                val updates = HashMap(state.content)
                state.configurations.forEach { configuration ->
                    when (configuration.kind) {
                        WidgetKind.BATTERY.name -> battery?.let { updates[configuration.id] = WidgetContent.Battery(it) }
                        WidgetKind.CALENDAR.name -> updates[configuration.id] = WidgetContent.Calendar(
                            lines = WidgetFormats.calendarLines(events, nowMillis, zone(), locale(), is24Hour()),
                            accessGranted = granted,
                        )
                        else -> Unit
                    }
                }
                state.copy(content = updates)
            }
        }
    }

    fun refreshClock() {
        val now = System.currentTimeMillis()
        val clock = WidgetFormats.clock(now, zone(), locale(), is24Hour())
        _state.update { state ->
            val updates = HashMap(state.content)
            state.configurations.filter { it.kind == WidgetKind.CLOCK.name }.forEach { updates[it.id] = clock }
            state.copy(content = updates)
        }
    }

    private fun updateMedia(nowPlaying: NowPlaying?) {
        val granted = media?.available == true
        _state.update { state ->
            val updates = HashMap(state.content)
            state.configurations.filter { it.kind == WidgetKind.MEDIA.name }
                .forEach { updates[it.id] = WidgetContent.Media(nowPlaying, granted) }
            state.copy(content = updates)
        }
    }

    fun mediaToggle() {
        media?.toggle()
        updateMedia(media?.nowPlaying())
    }

    fun mediaNext() {
        media?.next()
        updateMedia(media?.nowPlaying())
    }

    fun add(kind: WidgetKind, page: Int) {
        val (width, height) = WidgetGeometry.clamp(kind.defaultWidthCells, kind.defaultHeightCells)
        place(WidgetConfiguration(id = newId(), kind = kind.name, page = page, widthCells = width, heightCells = height))
    }

    /**
     * Stores any widget instance — Luma's own or one hosted for another app — if the page's
     * row has room for it. One write; the strip redraws from the repository flow.
     * Returns false (and says why) when there was no room, so a caller holding an Android
     * widget id can release it.
     */
    fun place(configuration: WidgetConfiguration): Boolean {
        val used = _state.value.onPage(configuration.page).sumOf { it.widthCells }
        if (used + configuration.widthCells > PAGE_CELLS) {
            notify("This page's widget row is full — remove one first")
            return false
        }
        viewModelScope.launch { configurations.upsert(configuration) }
        return true
    }

    fun remove(id: String) {
        viewModelScope.launch { configurations.delete(id) }
    }

    fun resize(id: String) {
        val current = _state.value.configurations.firstOrNull { it.id == id } ?: return
        val nextWidth = WidgetGeometry.nextWidth(current.widthCells)
        val othersOnPage = _state.value.onPage(current.page).filter { it.id != id }.sumOf { it.widthCells }
        if (othersOnPage + nextWidth > PAGE_CELLS) {
            notify("Not enough room on this page to widen that widget")
            return
        }
        viewModelScope.launch { configurations.upsert(current.copy(widthCells = nextWidth, updatedAt = System.currentTimeMillis())) }
    }

    /** After the system permission dialog: re-read rather than assume the answer. */
    fun onPermissionResult(permission: PermissionId, granted: Boolean) {
        if (granted) refresh() else notify("Nothing changed — the permission was declined")
    }

    fun notify(text: String) {
        _state.update { it.copy(notice = text) }
    }

    fun consumeNotice() {
        _state.update { it.copy(notice = null) }
    }

    override fun onCleared() {
        hide()
        super.onCleared()
    }

    companion object {
        const val CALENDAR_HORIZON_MILLIS: Long = 24L * 60L * 60L * 1000L
        const val CALENDAR_MAX_EVENTS = 4

        /** Delay until the next minute boundary, never zero (so the loop cannot spin) and never over a minute. */
        fun millisUntilNextMinute(nowMillis: Long): Long = (60_000L - nowMillis % 60_000L).coerceIn(1L, 60_000L)

        fun factory(
            configurations: WidgetConfigurationRepository,
            readBattery: () -> BatterySummary?,
            calendar: CalendarReader,
            calendarAccess: () -> Boolean,
            media: MediaSessionController?,
            is24Hour: () -> Boolean,
            dispatchers: DispatcherProvider,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                WidgetsViewModel(configurations, readBattery, calendar, calendarAccess, media, is24Hour, dispatchers)
            }
        }
    }
}
