package com.luma.features.lockscreen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.preferences.AmbientSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The device's honest answers, re-read every time the page is shown. */
data class LockScreenStatus(
    /** A PIN, pattern or password is set (`KeyguardManager.isDeviceSecure`). */
    val deviceSecure: Boolean = false,
    /** Luma is an active device admin — the only state in which Android lets it lock the screen. */
    val canLockNow: Boolean = false,
    /** This Android version can keep an activity over the keyguard (`setShowWhenLocked`, 8.1+). */
    val canShowOverLock: Boolean = false,
)

data class LockScreenUiState(
    val status: LockScreenStatus = LockScreenStatus(),
    /** The persisted "Ambient clock over the lock screen" choice (settings v8). */
    val showOverLock: Boolean = false,
    val notice: String? = null,
)

/**
 * State of the Lock screen page: what the device allows, and the one preference that
 * lives here. Everything about the device is read through [readStatus] on demand — never
 * cached across the page's lifetime, because the user can change all of it in system
 * Settings while this page is in the background.
 *
 * The settings document reaches the ViewModel as a flow and the write as a lambda, so
 * the ViewModel (and its tests) never hold a repository or a Context.
 */
class LockScreenViewModel(
    ambient: Flow<AmbientSettings>,
    private val writeShowOverLock: suspend (Boolean) -> Unit,
    private val readStatus: () -> LockScreenStatus,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {

    private val _state = MutableStateFlow(LockScreenUiState())
    val state: StateFlow<LockScreenUiState> = _state

    init {
        viewModelScope.launch {
            ambient.collect { settings -> _state.update { it.copy(showOverLock = settings.showOverLock) } }
        }
        refresh()
    }

    /** Re-reads the device; cheap binder calls, off the main thread. Call on show and after any system screen. */
    fun refresh() {
        viewModelScope.launch {
            val status = withContext(dispatchers.default) { readStatus() }
            _state.update { it.copy(status = status) }
        }
    }

    fun setShowOverLock(show: Boolean) {
        // Not `setShowOverLock(show)` inside the lambda: that resolves to this very function
        // (a member beats the invoke convention) and would launch itself forever.
        viewModelScope.launch { writeShowOverLock(show) }
    }

    fun notify(text: String) = _state.update { it.copy(notice = text) }

    fun consumeNotice() = _state.update { it.copy(notice = null) }

    companion object {
        fun factory(
            ambient: Flow<AmbientSettings>,
            writeShowOverLock: suspend (Boolean) -> Unit,
            readStatus: () -> LockScreenStatus,
            dispatchers: DispatcherProvider,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { LockScreenViewModel(ambient, writeShowOverLock, readStatus, dispatchers) }
        }
    }
}
