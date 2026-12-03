package com.luma.os.ambient

import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luma.core.theme.LumaTheme
import com.luma.features.ambient.AmbientScreen
import com.luma.features.ambient.AmbientViewModel
import com.luma.core.preferences.AmbientBackground
import com.luma.integrations.android.BatteryStatus
import com.luma.integrations.android.ScreenLock
import com.luma.os.LumaGraph

/**
 * Luma's ambient clock, opened from the settings hub or a Home gesture. Not exported:
 * only Luma's own surfaces start it. Back (or any system gesture) leaves it, which is
 * also what clears the keep-screen-on flag — Luma never holds the screen on from the
 * background.
 *
 * Phase 10: with "Over lock screen" on (Android 8.1+), the window asks to stay visible
 * on top of the keyguard (`setShowWhenLocked`) while this screen is open. That is the
 * system's own mechanism — the keyguard is never dismissed or bypassed: on a secure
 * lock, leaving this screen still goes through Android's unlock, and on an insecure one
 * the system's swipe still applies underneath.
 */
class AmbientActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val screenLock: ScreenLock = LumaGraph.screenLock
        // An Activity is not a composition: the plain ViewModelProvider, with the same factory.
        val viewModel: AmbientViewModel = ViewModelProvider(
            this,
            AmbientViewModel.factory(LumaGraph.settings, DateFormat.is24HourFormat(this)) { BatteryStatus.read(this) },
        )[AmbientViewModel::class.java]
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val canShowOverLock = screenLock.canShowOverLockScreen()
            LumaTheme(darkTheme = true, dynamicColor = false) {
                AmbientScreen(
                    state = state,
                    onToggleKeepScreenOn = { viewModel.setKeepScreenOn(!state.keepScreenOn) },
                    onCycleBackground = {
                        val next = if (state.background == AmbientBackground.PLAIN) AmbientBackground.DIM_GRADIENT else AmbientBackground.PLAIN
                        viewModel.setBackground(next)
                    },
                    onToggleShowOverLock = { viewModel.setShowOverLock(!state.showOverLock) },
                    canShowOverLock = canShowOverLock,
                )
            }
            // The keyguard flag follows the preference only while this screen is composed;
            // cleared on dispose so the next Luma screen never inherits it.
            DisposableEffect(state.showOverLock, canShowOverLock) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    setShowWhenLocked(state.showOverLock)
                }
                onDispose {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) setShowWhenLocked(false)
                }
            }
            // The flag follows the preference only while this screen is composed.
            DisposableEffect(state.keepScreenOn) {
                if (state.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }
        }
    }
}
