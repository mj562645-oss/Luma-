package com.luma.os

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.setValue
import androidx.lifecycle.repeatOnLifecycle
import com.luma.core.actions.SettingsDestination
import com.luma.os.ui.ControlCenterHost
import com.luma.os.ui.NotificationsHost
import com.luma.os.ui.LumaRoot

/**
 * Luma OS's settings/customisation activity (the Glass Playground, App Glass, the
 * Phase 5 settings hub, Gestures, About).
 *
 * The window goes edge-to-edge so the glass backdrop extends behind the status and
 * navigation bars — the material is supposed to feel like it floats over the whole
 * screen, not inside a letterboxed content area.
 *
 * Luma's Home is a second activity ([com.luma.os.launcher.LauncherActivity], Phase 4):
 * the system starts it with no back stack when the user presses Home, which this
 * activity's onboarding-and-settings shell must never be part of. Other Luma surfaces
 * reach this one with [EXTRA_DESTINATION] (see [LumaInAppRouter]).
 */
class MainActivity : ComponentActivity() {

    /** A route another Luma surface asked for; `LumaRoot` opens it once it is set. */
    private val requestedRoute = mutableStateOf<SettingsDestination?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestedRoute.value = destinationFrom(intent)
        setContent {
            var controlCenterVisible by androidx.compose.runtime.remember { mutableStateOf(false) }
            var notificationsVisible by remember { mutableStateOf(false) }
            val lifecycleOwner = LocalLifecycleOwner.current
            // Only the surface actually in front answers a sheet request.
            LaunchedEffect(lifecycleOwner) {
                lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    LumaGraph.inAppRouter.sheetRequests.collect { destination ->
                        when (destination) {
                            SettingsDestination.CONTROL_CENTER -> controlCenterVisible = true
                            SettingsDestination.NOTIFICATIONS -> notificationsVisible = true
                            else -> Unit
                        }
                    }
                }
            }
            Box {
                LumaRoot(initialDestination = requestedRoute.value)
                ControlCenterHost(visible = controlCenterVisible, onDismiss = { controlCenterVisible = false })
            NotificationsHost(visible = notificationsVisible, onDismiss = { notificationsVisible = false })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        destinationFrom(intent)?.let { requestedRoute.value = it }
    }

    override fun onResume() {
        super.onResume()
        LumaGraph.inAppRouter.surface.value = InAppSurface.MAIN
        // The user may have granted "Alarms & reminders" while away; re-arm so the
        // scheduled profile switch becomes exact (or stays approximate, honestly).
        LumaGraph.refreshSchedules()
        // The assistant is bound only while a Luma screen is in front.
        LumaGraph.assistant.connect()
    }

    override fun onPause() {
        if (LumaGraph.inAppRouter.surface.value == InAppSurface.MAIN) {
            LumaGraph.inAppRouter.surface.value = InAppSurface.NONE
        }
        LumaGraph.assistant.disconnect()
        super.onPause()
    }

    private companion object {
        fun destinationFrom(intent: Intent?): SettingsDestination? {
            val name = intent?.getStringExtra(EXTRA_DESTINATION) ?: return null
            return SettingsDestination.entries.firstOrNull { it.name == name }
        }
    }

    companion object {
        const val EXTRA_DESTINATION = "com.luma.os.extra.DESTINATION"
    }
}
