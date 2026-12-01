package com.luma.os

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.luma.os.ui.LumaRoot

/**
 * Luma OS's single activity.
 *
 * The window goes edge-to-edge so the glass backdrop extends behind the status and
 * navigation bars — the material is supposed to feel like it floats over the whole
 * screen, not inside a letterboxed content area.
 *
 * Luma's Home is a second activity ([com.luma.os.launcher.LauncherActivity], Phase 4):
 * the system starts it with no back stack when the user presses Home, which this
 * activity's onboarding-and-settings shell must never be part of.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            LumaRoot()
        }
    }
}
