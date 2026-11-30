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
 * Phase 1 has one activity by design; the launcher HOME activity (Phase 4) will be a
 * separate, exported activity in `:features:launcher`.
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
