package com.luma.features.ambient

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.luma.core.preferences.AmbientBackground
import com.luma.core.preferences.LumaSettingsRepository
import com.luma.integrations.android.BatterySummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * The ambient screen's state: the clock (ticked to each minute boundary, never more
 * often), the battery, and the two preferences. No animation, no blur, no background
 * work — the screen is meant to be the cheapest thing Luma can draw.
 *
 * @param is24Hour the device's time format, read once by the activity.
 * @param readBattery a fresh read on every tick; the sticky broadcast is cheap.
 */
class AmbientViewModel(
    private val settings: LumaSettingsRepository,
    private val is24Hour: Boolean,
    private val readBattery: () -> BatterySummary?,
) : ViewModel() {

    private val _state = MutableStateFlow(AmbientUiState())
    val state: StateFlow<AmbientUiState> = _state

    private val zone: ZoneId = ZoneId.systemDefault()

    init {
        viewModelScope.launch {
            settings.settings.collect { document ->
                _state.update {
                    it.copy(
                        background = document.ambient.background,
                        keepScreenOn = document.ambient.keepScreenOn,
                        showOverLock = document.ambient.showOverLock,
                    )
                }
            }
        }
        tick()
    }

    private fun tick() {
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val (time, date) = AmbientClock.format(now, zone, is24Hour)
                _state.update { it.copy(timeText = time, dateText = date, battery = readBattery()) }
                delay(AmbientClock.millisUntilNextMinute(now))
            }
        }
    }

    fun setBackground(background: AmbientBackground) {
        viewModelScope.launch { settings.setAmbientBackground(background) }
    }

    fun setKeepScreenOn(keepOn: Boolean) {
        viewModelScope.launch { settings.setAmbientKeepScreenOn(keepOn) }
    }

    /** Phase 10 (schema v8). Whether the activity asks to stay on top of the keyguard. */
    fun setShowOverLock(show: Boolean) {
        viewModelScope.launch { settings.setAmbientShowOverLock(show) }
    }

    companion object {
        /** [readBattery] is handed in so the ViewModel (and its tests) never touch a Context. */
        fun factory(
            settings: LumaSettingsRepository,
            is24Hour: Boolean,
            readBattery: () -> BatterySummary?,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { AmbientViewModel(settings, is24Hour, readBattery) }
        }
    }
}
