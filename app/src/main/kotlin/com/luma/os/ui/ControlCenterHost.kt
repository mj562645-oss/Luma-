package com.luma.os.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luma.core.permissions.PermissionId
import com.luma.core.permissions.PermissionKind
import com.luma.features.controlcenter.ControlCenterSheet
import com.luma.features.controlcenter.ControlCenterViewModel
import com.luma.features.controlcenter.model.TileDecision
import com.luma.integrations.android.ControlIntents
import com.luma.integrations.android.SystemIntents
import com.luma.os.LumaGraph

/**
 * The Control Center over whichever Luma surface is in front. Owns the two things a
 * feature module must not: asking Android for a runtime permission, and opening a system
 * screen. Both activities compose this.
 */
@Composable
fun ControlCenterHost(visible: Boolean, onDismiss: () -> Unit) {
    val viewModel: ControlCenterViewModel = viewModel(factory = LumaGraph.controlCenterViewModelFactory())
    val state by viewModel.state.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.refresh() else viewModel.notify("Nothing changed — the permission was declined")
    }
    // Special-access screens (and Phase 10's "Activate device admin") have no result code
    // worth reading, but coming back from one is exactly when the tiles must be re-read.
    val settingsScreenLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.refresh()
    }

    // Media sessions are observed only while the sheet is on screen.
    LaunchedEffect(visible) {
        if (visible) viewModel.show() else viewModel.hide()
    }

    fun actOn(decision: TileDecision?) {
        when (decision) {
            is TileDecision.RequestPermission -> requestPermission(decision.permission, permissionLauncher::launch, settingsScreenLauncher::launch, viewModel)
            is TileDecision.OpenSettings -> ControlIntents.launch(LumaGraph.appContext, decision.action).onFailure { viewModel.notify("That screen isn't available on this device") }
            else -> Unit
        }
    }

    ControlCenterSheet(
        visible = visible,
        state = state,
        onToggle = { kind -> actOn(viewModel.tap(kind)) },
        onBrightness = { value -> actOn(viewModel.setBrightness(value)) },
        onVolume = viewModel::setVolume,
        onExpanded = viewModel::setExpanded,
        onManaging = viewModel::setManaging,
        onTileEnabled = viewModel::setTileEnabled,
        onDismiss = onDismiss,
        media = state.nowPlaying,
        onMediaToggle = viewModel::mediaToggle,
        onMediaNext = viewModel::mediaNext,
        onMediaPrevious = viewModel::mediaPrevious,
    )

    NoticeHost(text = state.notice, onConsume = viewModel::consumeNotice)
}

/**
 * Asks Android for a permission: the runtime dialog, or the system screen that grants a
 * special access (launched for a result, so the caller re-reads the device on return).
 */
private fun requestPermission(
    permission: PermissionId,
    launchRuntime: (String) -> Unit,
    launchScreen: (android.content.Intent) -> Unit,
    viewModel: ControlCenterViewModel,
) {
    when (permission.kind) {
        PermissionKind.RUNTIME -> permission.androidPermission?.let(launchRuntime)
        else -> SystemIntents.permissionScreenIntent(LumaGraph.appContext, permission)
            .onSuccess(launchScreen)
            .onFailure { viewModel.notify("${permission.title} has to be granted in system Settings") }
    }
}

/** Shows a short glass notice; auto-dismisses. Shared by the Phase 5 hosts. */
@Composable
fun NoticeHost(text: String?, onConsume: () -> Unit) {
    if (text == null) return
    LaunchedEffect(text) {
        kotlinx.coroutines.delay(2_400)
        onConsume()
    }
    com.luma.core.glass.GlassNotification(
        title = "Luma",
        body = text,
        visible = true,
        onDismiss = onConsume,
        modifier = Modifier.statusBarsPadding(),
    )
}

