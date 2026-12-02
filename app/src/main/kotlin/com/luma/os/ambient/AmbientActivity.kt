package com.luma.os.ambient

import android.os.Bundle
import android.text.format.DateFormat
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luma.core.theme.LumaTheme
import com.luma.features.ambient.AmbientScreen
import com.luma.features.ambient.AmbientViewModel
import com.luma.core.preferences.AmbientBackground
import com.luma.integrations.android.BatteryStatus
import com.luma.os.LumaGraph

/**
 * Luma's ambient clock, opened from the settings hub or a Home gesture. Not exported:
 * only Luma's own surfaces start it. Back (or any system gesture) leaves it, which is
 * also what clears the keep-screen-on flag — Luma never holds the screen on from the
 * background.
 */
class AmbientActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val viewModel: AmbientViewModel = viewModel(
            factory = AmbientViewModel.factory(LumaGraph.settings, DateFormat.is24HourFormat(this)) { BatteryStatus.read(this) },
        )
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            LumaTheme(darkTheme = true, dynamicColor = false) {
                AmbientScreen(
                    state = state,
                    onToggleKeepScreenOn = { viewModel.setKeepScreenOn(!state.keepScreenOn) },
                    onCycleBackground = {
                        val next = if (state.background == AmbientBackground.PLAIN) AmbientBackground.DIM_GRADIENT else AmbientBackground.PLAIN
                        viewModel.setBackground(next)
                    },
                )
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
